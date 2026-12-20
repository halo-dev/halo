package run.halo.app.theme.visual;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import run.halo.app.core.extension.Theme;
import run.halo.app.core.extension.ThemeVisual;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.infra.utils.JacksonUtils;
import tools.jackson.databind.node.ObjectNode;

@ExtendWith(MockitoExtension.class)
class ThemeVisualServiceTest {

    @Mock
    ReactiveExtensionClient client;

    ThemeVisualService service;

    @BeforeEach
    void setUp() {
        service = new ThemeVisualService(client);
        when(client.fetch(Theme.class, "test-theme")).thenReturn(Mono.just(theme()));
        when(client.fetch(ThemeVisual.class, "test-theme")).thenReturn(Mono.just(manifest()));
    }

    @Test
    void shouldFetchManifestAndTemplates() {
        StepVerifier.create(service.getDetail("test-theme"))
                .assertNext(detail -> {
                    assertThat(detail.manifest().getMetadata().getName()).isEqualTo("test-theme");
                    assertThat(detail.templates()).hasSize(1);
                    assertThat(detail.templates().getFirst().getName()).isEqualTo("index");
                })
                .verifyComplete();
    }

    @Test
    void shouldStartFromDefaultSectionsWhenDocumentDoesNotExist() {
        var configMap = configMap("""
                {}
                """);
        when(client.fetch(ConfigMap.class, "theme-visual-test-theme")).thenReturn(Mono.just(configMap));

        StepVerifier.create(service.getDocument("test-theme", "index"))
                .assertNext(view -> {
                    assertThat(view.revision()).isEqualTo("7");
                    assertThat(view.document().get("template").asString()).isEqualTo("index");
                    assertThat(view.document().get("sections").size()).isEqualTo(1);
                    assertThat(view.document().at("/sections/0/type").asString())
                            .isEqualTo("hero");
                })
                .verifyComplete();
    }

    @Test
    void shouldSaveOnlyTheTargetKeyAndPreserveUnknownDocumentData() throws Exception {
        var configMap = configMap("""
                {"other": "{\\"kept\\":true}", "index": "{\\"old\\":true}"}
                """);
        when(client.fetch(ConfigMap.class, "theme-visual-test-theme")).thenReturn(Mono.just(configMap));
        when(client.update(any(ConfigMap.class))).thenAnswer(invocation -> {
            var updated = invocation.getArgument(0, ConfigMap.class);
            updated.getMetadata().setVersion(8L);
            return Mono.just(updated);
        });
        var document = (ObjectNode) JacksonUtils.MAPPER.readTree("""
                {
                  "schemaVersion": 1,
                  "template": "index",
                  "futureTopLevel": {"keep": "me"},
                  "sections": [
                    {
                      "id": "hero-1",
                      "type": "hero",
                      "settings": {"title": "Hello", "unknown": "kept"}
                    }
                  ]
                }
                """);

        StepVerifier.create(
                        service.saveDocument("test-theme", "index", new SaveThemeVisualDocumentRequest(document, "7")))
                .assertNext(view -> {
                    assertThat(view.revision()).isEqualTo("8");
                    assertThat(view.document().at("/futureTopLevel/keep").asString())
                            .isEqualTo("me");
                    assertThat(view.document()
                                    .at("/sections/0/settings/unknown")
                                    .asString())
                            .isEqualTo("kept");
                })
                .verifyComplete();

        verify(client).update(org.mockito.ArgumentMatchers.argThat(updated -> {
            var updatedConfigMap = (ConfigMap) updated;
            assertThat(updatedConfigMap.getData()).containsEntry("other", "{\"kept\":true}");
            assertThat(updatedConfigMap.getData().get("index")).contains("\"futureTopLevel\"");
            assertThat(updatedConfigMap.getData().get("index")).contains("\"unknown\":\"kept\"");
            return true;
        }));
    }

    @Test
    void shouldRejectStaleRevisionWithoutUpdating() {
        var configMap = configMap("{}");
        when(client.fetch(ConfigMap.class, "theme-visual-test-theme")).thenReturn(Mono.just(configMap));
        var document = defaultDocument();

        StepVerifier.create(
                        service.saveDocument("test-theme", "index", new SaveThemeVisualDocumentRequest(document, "6")))
                .expectErrorSatisfies(error -> {
                    assertThat(error).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
                    assertThat(((org.springframework.web.server.ResponseStatusException) error)
                                    .getStatusCode()
                                    .value())
                            .isEqualTo(409);
                })
                .verify();

        verify(client, never()).update(any());
    }

    @Test
    void shouldRejectInvalidDocumentBeforeUpdating() {
        var document = defaultDocument();
        ((ObjectNode) document.at("/sections/0/settings")).remove("title");

        StepVerifier.create(
                        service.saveDocument("test-theme", "index", new SaveThemeVisualDocumentRequest(document, "7")))
                .expectErrorSatisfies(error -> {
                    assertThat(error).isInstanceOf(ThemeVisualDocumentValidationException.class);
                    assertThat(((ThemeVisualDocumentValidationException) error).getPath())
                            .isEqualTo("sections[0].settings.title");
                })
                .verify();

        verify(client, never()).update(any());
    }

    private static ObjectNode defaultDocument() {
        return (ObjectNode) JacksonUtils.MAPPER.readTree("""
                {
                  "schemaVersion": 1,
                  "template": "index",
                  "sections": [
                    {"id": "hero-1", "type": "hero", "settings": {"title": "Hello"}}
                  ]
                }
                """);
    }

    private static ConfigMap configMap(String dataJson) {
        var configMap = new ConfigMap();
        var metadata = new Metadata();
        metadata.setName("theme-visual-test-theme");
        metadata.setVersion(7L);
        configMap.setMetadata(metadata);
        var data = new LinkedHashMap<String, String>();
        try {
            var node = JacksonUtils.MAPPER.readTree(dataJson);
            node.properties()
                    .forEach(entry -> data.put(entry.getKey(), entry.getValue().asString()));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        configMap.setData(data);
        return configMap;
    }

    private static Theme theme() {
        var theme = new Theme();
        var metadata = new Metadata();
        metadata.setName("test-theme");
        theme.setMetadata(metadata);
        theme.setSpec(new Theme.ThemeSpec());
        return theme;
    }

    private static ThemeVisual manifest() {
        var section = new ThemeVisual.Section();
        section.setType("hero");
        section.setLabel("Hero");
        section.setFields(List.of(Map.of(
                "$formkit", "text",
                "name", "title",
                "label", "Title",
                "validation", "required")));

        var template = new ThemeVisual.Template();
        template.setName("index");
        template.setLabel("Home");
        var storage = new ThemeVisual.Storage();
        storage.setType(ThemeVisual.STORAGE_TYPE_THEME_VISUAL);
        storage.setKey("index");
        template.setStorage(storage);
        template.setSections(List.of("hero"));
        var defaultSection = new ThemeVisual.SectionInstance();
        defaultSection.setType("hero");
        defaultSection.setSettings(Map.of("title", "Hello"));
        template.setDefaultSections(List.of(defaultSection));

        var spec = new ThemeVisual.ThemeVisualSpec();
        spec.setSchemaVersion(ThemeVisual.CURRENT_SCHEMA_VERSION);
        spec.setSections(List.of(section));
        spec.setTemplates(List.of(template));
        var manifest = new ThemeVisual();
        var metadata = new Metadata();
        metadata.setName("test-theme");
        manifest.setMetadata(metadata);
        manifest.setSpec(spec);
        return manifest;
    }
}
