package run.halo.app.theme.service;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.file.Files.createTempDirectory;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static run.halo.app.infra.utils.FileUtils.deleteRecursivelyAndSilently;
import static run.halo.app.infra.utils.FileUtils.zip;

import com.github.zafarkhaja.semver.Version;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.stubbing.Answer;
import org.skyscreamer.jsonassert.JSONAssert;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.util.ResourceUtils;
import org.springframework.util.StreamUtils;
import org.springframework.web.server.ServerWebInputException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import reactor.test.StepVerifier;
import run.halo.app.core.extension.AnnotationSetting;
import run.halo.app.core.extension.Setting;
import run.halo.app.core.extension.Theme;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.extension.Unstructured;
import run.halo.app.extension.exception.ExtensionException;
import run.halo.app.infra.SystemConfigFetcher;
import run.halo.app.infra.SystemSetting;
import run.halo.app.infra.SystemVersionSupplier;
import run.halo.app.infra.ThemeRootGetter;
import run.halo.app.infra.exception.AccessDeniedException;
import run.halo.app.infra.exception.DuplicateNameException;
import run.halo.app.infra.exception.ThemeInstallationException;
import run.halo.app.infra.exception.UnsatisfiedAttributeValueException;
import run.halo.app.infra.properties.HaloProperties;
import run.halo.app.infra.utils.JsonUtils;

@ExtendWith(MockitoExtension.class)
class ThemeServiceImplTest {

    @Mock
    ReactiveExtensionClient client;

    @Mock
    ThemeRootGetter themeRoot;

    @Mock
    SystemVersionSupplier systemVersionSupplier;

    @Mock
    SystemConfigFetcher systemConfigFetcher;

    @Mock
    HaloProperties haloProperties;

    @InjectMocks
    ThemeServiceImpl themeService;

    Path tmpDir;

    @BeforeEach
    void setUp() throws IOException {
        tmpDir = createTempDirectory("halo-theme-service-test-");
        lenient().when(themeRoot.get()).thenReturn(tmpDir.resolve("themes"));
        // init the folder
        Files.createDirectory(themeRoot.get());

        lenient().when(systemVersionSupplier.get()).thenReturn(Version.parse("0.0.0"));
    }

    @AfterEach
    void cleanUp() {
        deleteRecursivelyAndSilently(tmpDir);
    }

    Path prepareTheme(String themeFilename) throws IOException, URISyntaxException {
        var defaultThemeUri =
                ResourceUtils.getURL("classpath:themes/" + themeFilename).toURI();
        var defaultThemeZipPath = tmpDir.resolve("default.zip");
        zip(Path.of(defaultThemeUri), defaultThemeZipPath);
        return defaultThemeZipPath;
    }

    Theme createTheme() {
        return createTheme(theme -> {});
    }

    Theme createTheme(Consumer<Theme> customizer) {
        var metadata = new Metadata();
        metadata.setName("default");

        var spec = new Theme.ThemeSpec();
        spec.setDisplayName("Default");

        var theme = new Theme();
        theme.setMetadata(metadata);
        theme.setSpec(spec);
        customizer.accept(theme);
        return theme;
    }

    Unstructured convert(Theme theme) {
        return Unstructured.OBJECT_MAPPER.convertValue(theme, Unstructured.class);
    }

    Flux<DataBuffer> content(Path path) {
        return DataBufferUtils.read(path, DefaultDataBufferFactory.sharedInstance, StreamUtils.BUFFER_SIZE);
    }

    Mono<String> joinToString(Flux<DataBuffer> content) {
        return DataBufferUtils.join(content).map(dataBuffer -> {
            var bytes = new byte[dataBuffer.readableByteCount()];
            dataBuffer.read(bytes);
            DataBufferUtils.release(dataBuffer);
            return new String(bytes, UTF_8);
        });
    }

    @Nested
    class UpgradeTest {

        @Test
        void shouldFailIfThemeNotInstalledBefore() throws IOException, URISyntaxException {
            var themeZipPath = prepareTheme("other");
            when(client.fetch(Theme.class, "default")).thenReturn(Mono.empty());
            StepVerifier.create(themeService.upgrade("default", content(themeZipPath)))
                    .verifyError(ServerWebInputException.class);

            verify(client).fetch(Theme.class, "default");
        }

        @Test
        void shouldUpgradeSuccessfully() throws IOException, URISyntaxException {
            var themeZipPath = prepareTheme("other");

            var oldTheme = createTheme();
            when(client.fetch(Theme.class, "default"))
                    // for old theme check
                    .thenReturn(Mono.just(oldTheme))
                    // for theme deletion
                    .thenReturn(Mono.just(oldTheme))
                    // for theme deleted check
                    .thenReturn(Mono.empty());

            when(client.get(Theme.class, "default")).thenReturn(Mono.just(oldTheme));
            when(client.update(oldTheme)).thenReturn(Mono.just(createTheme(t -> {
                t.getSpec().setDisplayName("New fake theme");
            })));

            StepVerifier.create(themeService.upgrade("default", content(themeZipPath)))
                    .consumeNextWith(newTheme -> {
                        assertEquals("default", newTheme.getMetadata().getName());
                        assertEquals("New fake theme", newTheme.getSpec().getDisplayName());
                    })
                    .verifyComplete();

            verify(client).fetch(Theme.class, "default");
            verify(client, never()).delete(oldTheme);
        }
    }

    private Path prepareThemeArchive(String invalidPart) throws IOException {
        lenient().when(systemVersionSupplier.get()).thenReturn(Version.parse("2.28.0"));
        var themeDir = Files.createDirectory(tmpDir.resolve("preset"));
        var theme = createTheme(t -> {
            t.getSpec().setSettingName("preset-setting");
            t.getSpec().setConfigMapName("preset-config");
            if ("version".equals(invalidPart)) {
                t.getSpec().setRequires(">=999.0.0");
            }
        });
        Files.writeString(themeDir.resolve("theme.yaml"), Unstructured.OBJECT_MAPPER.writeValueAsString(theme));
        if ("settings".equals(invalidPart) || "config".equals(invalidPart)) {
            var resource = "settings".equals(invalidPart)
                    ? "{\"apiVersion\":\"v1alpha1\",\"kind\":\"Setting\",\"metadata\":{\"name\":\"preset-setting\"},\"spec\":{\"forms\":[]}}"
                    : "{\"apiVersion\":\"v1alpha1\",\"kind\":\"ConfigMap\",\"metadata\":{\"name\":\"preset-config\"},\"data\":{}}";
            Files.writeString(themeDir.resolve(invalidPart + ".yaml"), resource);
            Files.writeString(themeDir.resolve(invalidPart + ".yml"), resource);
        }
        if ("visual".equals(invalidPart)) {
            Files.writeString(themeDir.resolve("visual.yaml"), """
                    apiVersion: theme.halo.run/v1alpha1
                    kind: ThemeVisual
                    metadata:
                      name: other-theme
                    spec:
                      schemaVersion: 1
                      templates:
                        - name: index
                          label: Home
                          storage:
                            type: theme-visual
                            key: index
                    """);
        }
        var archive = tmpDir.resolve("preset.zip");
        zip(themeDir, archive);
        return archive;
    }

    private Path prepareValidVisualThemeArchive() throws IOException {
        lenient().when(systemVersionSupplier.get()).thenReturn(Version.parse("2.28.0"));
        var themeDir = Files.createDirectory(tmpDir.resolve("valid-visual-theme"));
        var theme = createTheme();
        Files.writeString(themeDir.resolve("theme.yaml"), Unstructured.OBJECT_MAPPER.writeValueAsString(theme));
        Files.writeString(themeDir.resolve("visual.yaml"), """
                apiVersion: theme.halo.run/v1alpha1
                kind: ThemeVisual
                metadata:
                  name: default
                spec:
                  schemaVersion: 1
                  templates:
                    - name: index
                      label: Home
                      storage:
                        type: theme-visual
                        key: index
                """);
        var archive = tmpDir.resolve("valid-visual-theme.zip");
        zip(themeDir, archive);
        return archive;
    }

    @Nested
    class InstallTest {

        @Test
        void shouldInstallSuccessfully() throws IOException, URISyntaxException {
            var defaultThemeZipPath = prepareTheme("default");
            when(client.create(isA(Theme.class))).thenReturn(Mono.just(createTheme()));
            StepVerifier.create(themeService.install(content(defaultThemeZipPath)))
                    .consumeNextWith(theme -> {
                        assertEquals("default", theme.getMetadata().getName());
                        assertEquals("Default", theme.getSpec().getDisplayName());
                    })
                    .verifyComplete();
        }

        @Test
        void shouldFailWhenPersistentError() throws IOException, URISyntaxException {
            var defaultThemeZipPath = prepareTheme("default");
            when(client.create(isA(Theme.class)))
                    .thenReturn(Mono.error(() -> new ExtensionException("Failed to create the extension")));
            StepVerifier.create(themeService.install(content(defaultThemeZipPath)))
                    .verifyError(ExtensionException.class);
        }

        @Test
        void shouldRejectDuplicateThemeForOrdinaryInstallation() throws IOException, URISyntaxException {
            var themeZipPath = prepareTheme("default");
            when(client.create(isA(Theme.class))).thenReturn(Mono.error(new DuplicateNameException()));

            StepVerifier.create(themeService.install(content(themeZipPath))).verifyError(DuplicateNameException.class);

            verify(client, never()).get(eq(Theme.class), any());
        }

        @ParameterizedTest
        @ValueSource(strings = {"version", "settings", "config"})
        void shouldPreserveThemeRecordWhenOrdinaryInstallationValidationFails(String invalidPart) throws IOException {
            var archive = prepareThemeArchive(invalidPart);
            var persisted = new AtomicReference<Theme>();
            when(client.create(isA(Theme.class))).thenAnswer(invocation -> {
                var theme = invocation.getArgument(0, Theme.class);
                return Mono.fromSupplier(() -> {
                    persisted.set(theme);
                    return theme;
                });
            });

            StepVerifier.create(themeService.install(content(archive))).verifyErrorSatisfies(error -> {
                if (invalidPart.equals("version")) {
                    assertThat(error).isInstanceOf(UnsatisfiedAttributeValueException.class);
                } else {
                    assertThat(error).isInstanceOf(IllegalStateException.class).hasMessageContaining("only have one");
                }
                // Ordinary installation keeps the existing record so the user can uninstall or upgrade it.
                assertThat(persisted.get()).isNotNull();
                assertThat(persisted.get().getMetadata().getName()).isEqualTo("default");
            });
        }

        @Test
        void shouldFailWhenThemeManifestIsInvalid() throws IOException, URISyntaxException {
            var defaultThemeZipPath = prepareTheme("invalid-missing-manifest");
            StepVerifier.create(themeService.install(content(defaultThemeZipPath)))
                    .verifyError(ThemeInstallationException.class);
        }

        @Test
        void shouldRejectInvalidVisualManifestBeforeCreatingTheme() throws IOException {
            var archive = prepareThemeArchive("visual");

            StepVerifier.create(themeService.install(content(archive))).verifyError(ThemeInstallationException.class);

            verify(client, never()).create(isA(Theme.class));
        }

        @Test
        void shouldRejectUnmanagedVisualConfigMapBeforeCreatingTheme() throws IOException {
            var archive = prepareValidVisualThemeArchive();
            var unmanaged = new ConfigMap();
            var metadata = new Metadata();
            metadata.setName("theme-visual-default");
            unmanaged.setMetadata(metadata);
            unmanaged.setData(Map.of("index", "{}"));
            when(client.fetch(ConfigMap.class, "theme-visual-default")).thenReturn(Mono.just(unmanaged));

            StepVerifier.create(themeService.install(content(archive))).verifyError(ThemeInstallationException.class);

            verify(client, never()).create(isA(Theme.class));
        }

        @Test
        void shouldRejectThemeNameWithDirectoryTraversal() throws IOException, URISyntaxException {
            var themeZipPath = prepareTheme("traversal-poc");
            StepVerifier.create(themeService.install(content(themeZipPath))).verifyError(AccessDeniedException.class);
            verify(client, never()).create(isA(Theme.class));
            assertThat(tmpDir.resolve("static/traversal-poc")).doesNotExist();
        }
    }

    @Nested
    class InstallPresetThemeTest {

        @Test
        void shouldRecoverThemeDirectoryLeftByInterruptedSetup() throws IOException {
            when(haloProperties.getTheme()).thenReturn(new HaloProperties().getTheme());
            when(systemVersionSupplier.get()).thenReturn(Version.parse("2.28.0"));
            when(client.create(isA(Theme.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

            // Simulate a theme directory left behind by an interrupted setup.
            var leftoverThemeDir = themeRoot.get().resolve("theme-earth");
            Files.createDirectories(leftoverThemeDir);
            Files.writeString(leftoverThemeDir.resolve("leftover.txt"), "leftover");

            StepVerifier.create(themeService.installPresetTheme()).verifyComplete();

            // The Theme extension must be created even if the directory already exists.
            verify(client).create(isA(Theme.class));
            assertThat(leftoverThemeDir.resolve("theme.yaml")).exists();
        }

        @Test
        void shouldFailWhenPresetThemeArchiveHasNoManifest() throws IOException {
            var corruptThemeArchive = tmpDir.resolve("corrupt-theme.zip");
            Files.writeString(corruptThemeArchive, "not a zip file");
            var themeProperties = new HaloProperties().getTheme();
            themeProperties
                    .getInitializer()
                    .setLocation(corruptThemeArchive.toUri().toString());
            when(haloProperties.getTheme()).thenReturn(themeProperties);

            StepVerifier.create(themeService.installPresetTheme()).verifyError(ThemeInstallationException.class);
        }

        @Test
        void shouldFailWhenPresetThemeCannotBeCopied() throws IOException {
            // A leftover file at the theme root path forces an IOException while copying the
            // preset theme, which must fail the setup instead of being silently ignored.
            var blockedThemeRoot = tmpDir.resolve("blocked-themes");
            Files.writeString(blockedThemeRoot, "not a directory");
            when(themeRoot.get()).thenReturn(blockedThemeRoot);
            when(haloProperties.getTheme()).thenReturn(new HaloProperties().getTheme());

            StepVerifier.create(themeService.installPresetTheme()).verifyError(ServerWebInputException.class);
        }

        @Test
        void shouldIgnoreExistingPresetThemeExtension() throws IOException {
            preparePresetTheme(null);
            var existing = createTheme();
            when(client.create(isA(Theme.class))).thenReturn(Mono.error(new DuplicateNameException("Duplicate name")));
            when(client.get(Theme.class, "default"))
                    .thenReturn(Mono.just(existing).publishOn(Schedulers.parallel()));
            when(systemVersionSupplier.get()).thenAnswer(invocation -> {
                assertThat(Schedulers.isInNonBlockingThread()).isFalse();
                return Version.parse("2.28.0");
            });

            StepVerifier.create(themeService.installPresetTheme()).verifyComplete();

            verify(client).create(isA(Theme.class));
            verify(client).get(Theme.class, "default");
            verify(client, never()).update(isA(Theme.class));
        }

        @ParameterizedTest
        @ValueSource(strings = {"version", "settings", "config"})
        void shouldKeepRejectingInvalidPresetBeforeCreatingTheme(String invalidPart) throws IOException {
            preparePresetTheme(invalidPart);
            // Model the resource left by the old create-before-validation implementation.
            lenient()
                    .when(client.create(isA(Theme.class)))
                    .thenAnswer(invocation -> Mono.just(invocation.getArgument(0, Theme.class)))
                    .thenReturn(Mono.error(new DuplicateNameException()));

            for (int attempt = 0; attempt < 2; attempt++) {
                StepVerifier.create(themeService.installPresetTheme()).verifyErrorSatisfies(error -> {
                    if (invalidPart.equals("version")) {
                        assertThat(error).isInstanceOf(UnsatisfiedAttributeValueException.class);
                    } else {
                        assertThat(error)
                                .isInstanceOf(IllegalStateException.class)
                                .hasMessageContaining("only have one");
                    }
                });
            }

            verify(client, never()).create(isA(Theme.class));
        }

        @Test
        void shouldRejectIncompatibleExistingPresetTheme() throws IOException {
            preparePresetTheme(null);
            var existing = createTheme(theme -> theme.getSpec().setRequires(">=999.0.0"));
            when(client.create(isA(Theme.class))).thenReturn(Mono.error(new DuplicateNameException()));
            when(client.get(Theme.class, "default")).thenReturn(Mono.just(existing));

            for (int attempt = 0; attempt < 2; attempt++) {
                StepVerifier.create(themeService.installPresetTheme())
                        .verifyError(UnsatisfiedAttributeValueException.class);
            }

            verify(client, times(2)).get(Theme.class, "default");
            verify(client, never()).update(isA(Theme.class));
        }

        private void preparePresetTheme(String invalidPart) throws IOException {
            var archive = prepareThemeArchive(invalidPart);
            var themeProperties = new HaloProperties().getTheme();
            themeProperties.getInitializer().setLocation(archive.toUri().toString());
            when(haloProperties.getTheme()).thenReturn(themeProperties);
        }
    }

    @Test
    void reloadThemeWhenSettingNameSetBeforeThenDeleteSetting() throws IOException {
        Theme theme = new Theme();
        theme.setMetadata(new Metadata());
        theme.getMetadata().setName("fake-theme");
        theme.setSpec(new Theme.ThemeSpec());
        theme.getSpec().setDisplayName("Hello");
        theme.getSpec().setSettingName("fake-setting");
        when(client.fetch(Theme.class, "fake-theme")).thenReturn(Mono.just(theme));
        when(client.delete(any(Setting.class))).thenReturn(Mono.empty());
        Setting setting = new Setting();
        setting.setMetadata(new Metadata());
        setting.setSpec(new Setting.SettingSpec());
        setting.getSpec().setForms(List.of());
        when(client.fetch(Setting.class, "fake-setting")).thenReturn(Mono.just(setting));

        Path themeWorkDir = themeRoot.get().resolve(theme.getMetadata().getName());
        if (!Files.exists(themeWorkDir)) {
            Files.createDirectories(themeWorkDir);
        }
        Files.writeString(themeWorkDir.resolve("settings.yaml"), """
            apiVersion: v1alpha1
            kind: Setting
            metadata:
              name: fake-setting
            spec:
              forms:
                - group: sns
                  label: 社交资料
                  formSchema:
                    - $el: h1
                      children: Register
            """);

        Files.writeString(themeWorkDir.resolve("theme.yaml"), """
            apiVersion: v1alpha1
            kind: Theme
            metadata:
              name: fake-theme
            spec:
              displayName: Fake Theme
            """);
        when(client.update(any(Theme.class))).thenAnswer((Answer<Mono<Theme>>) invocation -> {
            Theme argument = invocation.getArgument(0);
            return Mono.just(argument);
        });

        when(client.listAll(eq(AnnotationSetting.class), any(), any())).thenReturn(Flux.empty());

        themeService
                .reloadTheme("fake-theme")
                .as(StepVerifier::create)
                .assertNext(themeUpdated -> {
                    assertTrue(
                            themeUpdated.getMetadata().getAnnotations().containsKey(Theme.REQUEST_RELOAD_ANNOTATION));
                    assertNull(themeUpdated.getSpec().getSettingName());
                })
                .verifyComplete();
        // delete fake-setting
        verify(client, times(1)).delete(any(Setting.class));
        // Will not be created
        verify(client, times(0)).create(any(Setting.class));
    }

    @Test
    void reloadThemeWhenSettingNameNotSetBefore() throws IOException {
        Theme theme = new Theme();
        theme.setMetadata(new Metadata());
        theme.getMetadata().setName("fake-theme");
        theme.setSpec(new Theme.ThemeSpec());
        theme.getSpec().setDisplayName("Hello");
        when(client.fetch(Theme.class, "fake-theme")).thenReturn(Mono.just(theme));
        Setting setting = new Setting();
        setting.setMetadata(new Metadata());
        setting.setSpec(new Setting.SettingSpec());
        setting.getSpec().setForms(List.of());

        when(client.fetch(eq(Setting.class), eq(null))).thenReturn(Mono.empty());

        Path themeWorkDir = themeRoot.get().resolve(theme.getMetadata().getName());
        if (!Files.exists(themeWorkDir)) {
            Files.createDirectories(themeWorkDir);
        }
        Files.writeString(themeWorkDir.resolve("settings.yaml"), """
            apiVersion: v1alpha1
            kind: Setting
            metadata:
              name: fake-setting
            spec:
              forms:
                - group: sns
                  label: 社交资料
                  formSchema:
                    - $el: h1
                      children: Register
            """);

        Files.writeString(themeWorkDir.resolve("theme.yaml"), """
            apiVersion: v1alpha1
            kind: Theme
            metadata:
              name: fake-theme
            spec:
              displayName: Fake Theme
              settingName: fake-setting
            """);
        when(client.update(any(Theme.class))).thenAnswer((Answer<Mono<Theme>>) invocation -> {
            Theme argument = invocation.getArgument(0);
            return Mono.just(argument);
        });

        when(client.listAll(eq(AnnotationSetting.class), any(), any())).thenReturn(Flux.empty());

        themeService
                .reloadTheme("fake-theme")
                .as(StepVerifier::create)
                .assertNext(themeUpdated -> {
                    assertTrue(
                            themeUpdated.getMetadata().getAnnotations().containsKey(Theme.REQUEST_RELOAD_ANNOTATION));
                    assertEquals("fake-setting", themeUpdated.getSpec().getSettingName());
                })
                .verifyComplete();
    }

    @Test
    void resetSettingConfig() {
        Theme theme = new Theme();
        theme.setMetadata(new Metadata());
        theme.getMetadata().setName("fake-theme");
        theme.setSpec(new Theme.ThemeSpec());
        theme.getSpec().setSettingName("fake-setting");
        theme.getSpec().setConfigMapName("fake-config");
        theme.getSpec().setDisplayName("Hello");
        when(client.fetch(Theme.class, "fake-theme")).thenReturn(Mono.just(theme));

        Setting setting = new Setting();
        setting.setMetadata(new Metadata());
        setting.getMetadata().setName("fake-setting");
        setting.setSpec(new Setting.SettingSpec());
        var formSchemaItem = Map.of("name", "email", "value", "example@exmple.com");
        Setting.SettingForm settingForm = new Setting.SettingForm();
        settingForm.setGroup("basic");
        settingForm.setFormSchema(List.of(formSchemaItem));
        setting.getSpec().setForms(List.of(settingForm));
        when(client.fetch(eq(Setting.class), eq("fake-setting"))).thenReturn(Mono.just(setting));

        ConfigMap configMap = new ConfigMap();
        configMap.setMetadata(new Metadata());
        configMap.getMetadata().setName("fake-config");
        when(client.fetch(eq(ConfigMap.class), eq("fake-config"))).thenReturn(Mono.just(configMap));

        when(client.update(any(ConfigMap.class))).thenAnswer((Answer<Mono<ConfigMap>>) invocation -> {
            ConfigMap argument = invocation.getArgument(0);
            JSONAssert.assertEquals("""
                        {
                            "data": {
                                "basic": "{\\"email\\":\\"example@exmple.com\\"}"
                            },
                            "apiVersion": "v1alpha1",
                            "kind": "ConfigMap",
                            "metadata": {
                                "name": "fake-config"
                            }
                        }
                        """, JsonUtils.objectToJson(argument), true);
            return Mono.just(invocation.getArgument(0));
        });

        themeService
                .resetSettingConfig("fake-theme")
                .as(StepVerifier::create)
                .consumeNextWith(next -> {
                    assertThat(next).isNotNull();
                })
                .verifyComplete();

        verify(client, times(1))
                .fetch(eq(Setting.class), eq(setting.getMetadata().getName()));

        verify(client, times(1)).fetch(eq(ConfigMap.class), eq("fake-config"));

        verify(client, times(1)).update(any(ConfigMap.class));

        verify(client, times(0)).fetch(eq(ConfigMap.class), eq("theme-visual-fake-theme"));

        verify(client, never()).delete(any(ConfigMap.class));
    }

    @Test
    void shouldFetchSystemSetting() {
        var themeSetting = new SystemSetting.Theme();
        themeSetting.setActive("fake-theme");
        when(systemConfigFetcher.fetch(SystemSetting.Theme.GROUP, SystemSetting.Theme.class))
                .thenReturn(Mono.just(themeSetting));

        StepVerifier.create(themeService.fetchSystemSetting())
                .expectNext(themeSetting)
                .verifyComplete();
    }

    @Test
    void shouldFetchActivatedTheme() {
        var themeSetting = new SystemSetting.Theme();
        themeSetting.setActive("fake-theme");
        when(systemConfigFetcher.fetch(SystemSetting.Theme.GROUP, SystemSetting.Theme.class))
                .thenReturn(Mono.just(themeSetting));

        var theme = createTheme();
        when(client.fetch(Theme.class, "fake-theme")).thenReturn(Mono.just(theme));

        StepVerifier.create(themeService.fetchActivatedTheme())
                .expectNext(theme)
                .verifyComplete();
    }

    @Test
    void shouldFetchActivatedThemeName() {
        var themeSetting = new SystemSetting.Theme();
        themeSetting.setActive("fake-theme");
        when(systemConfigFetcher.fetch(SystemSetting.Theme.GROUP, SystemSetting.Theme.class))
                .thenReturn(Mono.just(themeSetting));

        StepVerifier.create(themeService.fetchActivatedThemeName())
                .expectNext("fake-theme")
                .verifyComplete();
    }
}
