package run.halo.app.core.attachment.endpoint;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.*;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.http.MediaType;
import org.springframework.util.ResourceUtils;
import org.springframework.web.server.ServerWebInputException;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;
import run.halo.app.core.attachment.AttachmentRootGetter;
import run.halo.app.core.attachment.thumbnail.LocalThumbnailService;
import run.halo.app.core.extension.attachment.Attachment;
import run.halo.app.core.extension.attachment.Constant;
import run.halo.app.core.extension.attachment.Policy;
import run.halo.app.core.extension.attachment.endpoint.AttachmentHandler;
import run.halo.app.core.extension.attachment.endpoint.UploadOption;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.Metadata;
import run.halo.app.infra.ExternalUrlSupplier;
import run.halo.app.infra.properties.AttachmentProperties;
import run.halo.app.infra.properties.HaloProperties;

@ExtendWith(MockitoExtension.class)
class LocalAttachmentUploadHandlerTest {

    @InjectMocks
    LocalAttachmentUploadHandler uploadHandler;

    @Mock
    AttachmentRootGetter attachmentRootGetter;

    @Mock
    ExternalUrlSupplier externalUrlSupplier;

    @Mock
    LocalThumbnailService localThumbnailService;

    @Mock
    HaloProperties haloProperties;

    @TempDir
    Path attachmentRoot;

    AttachmentProperties attachmentProperties;

    static Clock clock = Clock.fixed(Instant.now(), ZoneId.systemDefault());

    @BeforeEach
    void setUp() {
        uploadHandler.setClock(clock);
        lenient().when(externalUrlSupplier.get()).thenReturn(URI.create("/"));
        attachmentProperties = new AttachmentProperties();
        lenient().when(haloProperties.getAttachment()).thenReturn(attachmentProperties);
    }

    public static Stream<Arguments> testUploadWithRenameStrategy() {
        return Stream.of(
                arguments("Random file name with length 10", """
                    {
                      "alwaysRenameFilename": true,
                      "renameStrategy": {
                        "method": "RANDOM",
                        "randomLength": 10
                      }
                    }
                    """, (Consumer<Attachment>) attachment -> {
                    var displayName = attachment.getSpec().getDisplayName();
                    assertTrue(displayName.startsWith("halo-"));
                    assertTrue(displayName.endsWith(".png"));
                    // halo-xxxxxx.png
                    assertEquals(4 + 10 + 5, displayName.length());
                    // fake-content
                    assertEquals(12L, attachment.getSpec().getSize());
                }),
                arguments("Random file name with length 10 but without original filename", """
                    {
                      "alwaysRenameFilename": true,
                      "renameStrategy": {
                        "method": "RANDOM",
                        "randomLength": 10,
                        "excludeOriginalFilename": true
                      }
                    }
                    """, (Consumer<Attachment>)
                        attachment -> {
                            var displayName = attachment.getSpec().getDisplayName();
                            assertFalse(displayName.startsWith("halo-"));
                            assertTrue(displayName.endsWith(".png"));
                            // halo-xxxxxx.png
                            assertEquals(10 + 4, displayName.length());
                            // fake-content
                            assertEquals(12L, attachment.getSpec().getSize());
                        }),
                arguments("Rename filename with UUID but exclude original filename", """
                    {
                      "alwaysRenameFilename": true,
                      "renameStrategy": {
                        "method": "UUID",
                        "excludeOriginalFilename": true
                      }
                    }
                    """, (Consumer<Attachment>)
                        attachment -> {
                            var displayName = attachment.getSpec().getDisplayName();
                            assertFalse(displayName.startsWith("halo-"));
                            assertTrue(displayName.endsWith(".png"));
                            // xxxxxx.png
                            assertEquals(36 + 4, displayName.length());
                            // fake-content
                            assertEquals(12L, attachment.getSpec().getSize());
                        }),
                arguments("Rename filename with UUID", """
                    {
                      "alwaysRenameFilename": true,
                      "renameStrategy": {
                        "method": "UUID",
                        "excludeOriginalFilename": false
                      }
                    }
                    """, (Consumer<Attachment>) attachment -> {
                    var displayName = attachment.getSpec().getDisplayName();
                    assertTrue(displayName.startsWith("halo-"));
                    assertTrue(displayName.endsWith(".png"));
                    // xxxxxx.png
                    assertEquals(5 + 36 + 4, displayName.length());
                    // fake-content
                    assertEquals(12L, attachment.getSpec().getSize());
                }),
                arguments("Rename filename with timestamp but without original filename", """
                    {
                        "alwaysRenameFilename": true,
                        "renameStrategy": {
                            "method": "TIMESTAMP",
                            "excludeOriginalFilename": true
                        }
                    }
                    """, (Consumer<Attachment>)
                        attachment -> {
                            var expect = clock.instant().toEpochMilli() + ".png";
                            assertEquals(expect, attachment.getSpec().getDisplayName());
                        }),
                arguments("Rename filename with timestamp", """
                    {
                        "alwaysRenameFilename": true,
                        "renameStrategy": {
                            "method": "TIMESTAMP"
                        }
                    }
                    """, (Consumer<Attachment>) attachment -> {
                    var expect = "halo-" + clock.instant().toEpochMilli() + ".png";
                    assertEquals(expect, attachment.getSpec().getDisplayName());
                }));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void testUploadWithRenameStrategy(String name, String config, Consumer<Attachment> assertion) {
        assertNotNull(uploadHandler);
        var dataBufferFactory = new DefaultDataBufferFactory();
        var dataBuffer = dataBufferFactory.allocateBuffer(1024);
        dataBuffer.write("fake content".getBytes(StandardCharsets.UTF_8));
        var content = Flux.<DataBuffer>just(dataBuffer);

        var policy = new Policy();
        var policySpec = new Policy.PolicySpec();
        policy.setSpec(policySpec);
        policySpec.setTemplateName("local");

        var configMap = new ConfigMap();
        configMap.setData(Map.of("default", config));

        var uploadOption = UploadOption.from("halo.png", content, MediaType.IMAGE_PNG, policy, configMap);

        when(attachmentRootGetter.get()).thenReturn(attachmentRoot);
        uploadHandler
                .upload(uploadOption)
                .as(StepVerifier::create)
                .assertNext(attachment -> {
                    assertion.accept(attachment);
                    assertNotNull(attachment.getStatus().getPermalink());
                    assertNotNull(attachment.getStatus().getThumbnails());
                })
                .verifyComplete();
    }

    @Test
    void shouldWriteFullContentAfterFileTypeValidation() throws IOException {
        attachmentProperties.getThumbnail().setDisabled(true);
        var file = ResourceUtils.getFile("classpath:file-type-detect/test.png");
        var bytes = Files.readAllBytes(file.toPath());
        var dataBuffer = new DefaultDataBufferFactory().wrap(bytes);

        var policy = createPolicy("local");
        var configMap = new ConfigMap();
        configMap.setData(Map.of("default", """
            {
              "allowedFileTypes": ["IMAGE"]
            }
            """));
        var uploadOption = UploadOption.from("halo.png", Flux.just(dataBuffer), MediaType.IMAGE_PNG, policy, configMap);

        when(attachmentRootGetter.get()).thenReturn(attachmentRoot);
        var attachment = uploadHandler.upload(uploadOption).block();

        assertNotNull(attachment);
        assertEquals((long) bytes.length, attachment.getSpec().getSize());
        var relativePath = attachment.getMetadata().getAnnotations().get(Constant.LOCAL_REL_PATH_ANNO_KEY);
        assertArrayEquals(bytes, Files.readAllBytes(attachmentRoot.resolve(relativePath)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", ".", "..", "../halo.png", "nested/halo.png", "nested\\halo.png"})
    void shouldRejectInvalidFilename(String filename) {
        var uploadOption = UploadOption.from(filename, Flux.empty(), MediaType.IMAGE_PNG, createPolicy("local"), null);

        when(attachmentRootGetter.get()).thenReturn(attachmentRoot);
        uploadHandler
                .upload(uploadOption)
                .as(StepVerifier::create)
                .expectError(ServerWebInputException.class)
                .verify();
    }

    @Test
    void shouldRejectRenamedFilenameExceeding255Utf8Bytes() {
        var configMap = new ConfigMap();
        configMap.setData(Map.of("default", """
            {
              "alwaysRenameFilename": true,
              "renameStrategy": {
                "method": "RANDOM",
                "randomLength": 64
              }
            }
            """));
        var filename = "你".repeat(63) + ".png";
        var uploadOption =
                UploadOption.from(filename, Flux.empty(), MediaType.IMAGE_PNG, createPolicy("local"), configMap);

        when(attachmentRootGetter.get()).thenReturn(attachmentRoot);
        uploadHandler
                .upload(uploadOption)
                .as(StepVerifier::create)
                .expectError(ServerWebInputException.class)
                .verify();
    }

    @Test
    void shouldNotSetThumbnailsIfThumbnailIsDisabled() {
        attachmentProperties.getThumbnail().setDisabled(true);

        var dataBufferFactory = new DefaultDataBufferFactory();
        var dataBuffer = dataBufferFactory.allocateBuffer(1024);
        dataBuffer.write("fake content".getBytes(StandardCharsets.UTF_8));
        var content = Flux.<DataBuffer>just(dataBuffer);

        var policy = new Policy();
        var policySpec = new Policy.PolicySpec();
        policy.setSpec(policySpec);
        policySpec.setTemplateName("local");

        var uploadOption = UploadOption.from("halo.png", content, MediaType.IMAGE_PNG, policy, null);

        when(attachmentRootGetter.get()).thenReturn(attachmentRoot);
        uploadHandler
                .upload(uploadOption)
                .as(StepVerifier::create)
                .assertNext(attachment -> {
                    assertNotNull(attachment.getStatus().getPermalink());
                    assertNull(attachment.getStatus().getThumbnails());
                })
                .verifyComplete();
    }

    @Test
    void shouldGetPermalinkWhenUriContainsIllegalChars() {
        var attachment = new Attachment();
        attachment.setMetadata(new Metadata());
        attachment.getMetadata().setAnnotations(Map.of(Constant.URI_ANNO_KEY, "/path/with space.png"));
        var permalink = uploadHandler.doGetPermalink(attachment);
        assertTrue(permalink.isPresent());
        assertEquals("/path/with%20space.png", permalink.get().toASCIIString());
    }

    @Test
    void shouldDeleteWithThumbnails() {
        var deleteContext = Mockito.mock(AttachmentHandler.DeleteContext.class);
        when(deleteContext.policy()).thenReturn(createPolicy("local"));
        var attachment = createAttachment(Map.of(Constant.LOCAL_REL_PATH_ANNO_KEY, "path/to/file.png"));
        when(deleteContext.attachment()).thenReturn(attachment);
        when(attachmentRootGetter.get()).thenReturn(attachmentRoot);
        uploadHandler
                .delete(deleteContext)
                .as(StepVerifier::create)
                .expectNext(attachment)
                .verifyComplete();

        verify(this.localThumbnailService)
                .delete(attachmentRoot.resolve("path").resolve("to").resolve("file.png"));
    }

    Attachment createAttachment(Map<String, String> annotations) {
        var attachment = new Attachment();
        attachment.setMetadata(new Metadata());
        attachment.getMetadata().setName("fake-attachment");
        attachment.getMetadata().setAnnotations(annotations);
        return attachment;
    }

    Policy createPolicy(String templateName) {
        var policy = new Policy();
        policy.setMetadata(new Metadata());
        policy.getMetadata().setName("fake-policy");
        policy.setSpec(new Policy.PolicySpec());
        policy.getSpec().setTemplateName(templateName);
        return policy;
    }
}
