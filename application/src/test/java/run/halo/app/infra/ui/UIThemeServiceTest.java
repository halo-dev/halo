package run.halo.app.infra.ui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.UITheme;
import run.halo.app.core.extension.UIThemeOverride;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.ListOptions;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.infra.SystemConfigFetcher;
import run.halo.app.infra.SystemSetting;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class UIThemeServiceTest {

    @Mock
    ReactiveExtensionClient client;

    @Mock
    SystemConfigFetcher systemConfigFetcher;

    UIThemeService service;

    @BeforeEach
    void setUp() {
        service = new UIThemeService(client, systemConfigFetcher, JsonMapper.shared());
        lenient()
                .when(client.listAll(eq(UIThemeOverride.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.empty());
    }

    @Test
    void usesLightAppearanceWhenConfigIsMissing() {
        var defaultTheme = theme("default", "Default", true, true);
        when(systemConfigFetcher.fetch("uiTheme", SystemSetting.UIThemeSettings.class))
                .thenReturn(Mono.empty());
        when(client.listAll(eq(UITheme.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.just(defaultTheme));

        var bootstrap = service.getBootstrap("console", null).block();

        assertThat(bootstrap).isNotNull();
        assertThat(bootstrap.appearance()).isEqualTo("light");
        assertThat(bootstrap.config().getConsole().getAppearance()).isEqualTo("light");
        assertThat(bootstrap.config().getUc().getAppearance()).isEqualTo("light");
    }

    @Test
    void usesLightAppearanceWhenConfigAppearanceIsBlank() {
        var config = settings(
                surface(" ", "default", "default", true, true), surface(null, "default", "default", true, true));
        var defaultTheme = theme("default", "Default", true, true);
        when(systemConfigFetcher.fetch("uiTheme", SystemSetting.UIThemeSettings.class))
                .thenReturn(Mono.just(config));
        when(client.listAll(eq(UITheme.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.just(defaultTheme));

        var bootstrap = service.getBootstrap("console", null).block();

        assertThat(bootstrap).isNotNull();
        assertThat(bootstrap.appearance()).isEqualTo("light");
    }

    @Test
    void resolvesAnonymousUserWithConfiguredLightAndDarkThemes() {
        var config = settings(
                surface("auto", "default", "catppuccin", true, true),
                surface("auto", "default", "default", true, true));
        var defaultTheme = withTokens(
                theme("default", "Default", true, true),
                shared("--ui-radius", "6px"),
                light("--ui-color-background", "light-bg"),
                dark("--ui-color-background", "dark-bg"));
        var catppuccin = withTokens(
                theme("catppuccin", "Catppuccin", true, true),
                shared("--ui-radius", "8px"),
                light("--ui-color-background", "latte"),
                dark("--ui-color-background", "mocha"));
        when(systemConfigFetcher.fetch("uiTheme", SystemSetting.UIThemeSettings.class))
                .thenReturn(Mono.just(config));
        when(client.listAll(eq(UITheme.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.just(catppuccin, defaultTheme));

        var bootstrap = service.getBootstrap("console", null, true).block();

        assertThat(bootstrap).isNotNull();
        assertThat(bootstrap.appearance()).isEqualTo("auto");
        assertThat(bootstrap.lightTheme()).isEqualTo("default");
        assertThat(bootstrap.darkTheme()).isEqualTo("catppuccin");
        assertThat(bootstrap.allowUserAppearance()).isTrue();
        assertThat(bootstrap.allowUserTheme()).isTrue();
        assertThat(bootstrap.tokens().get("light"))
                .containsEntry("--ui-radius", "6px")
                .containsEntry("--ui-color-background", "light-bg");
        assertThat(bootstrap.tokens().get("dark"))
                .containsEntry("--ui-radius", "8px")
                .containsEntry("--ui-color-background", "mocha");
        assertThat(bootstrap.themes())
                .extracting(UIThemeBootstrap.UIThemeDescriptor::name)
                .containsExactly("default", "catppuccin");
        verify(client, never()).fetch(eq(ConfigMap.class), anyString());
    }

    @Test
    void appliesUserAppearanceAndThemePreferences() {
        var config = settings(
                surface("auto", "default", "default", true, true), surface("auto", "default", "default", true, true));
        var preference = settings(
                surface("light", "catppuccin", "nebula", true, true),
                surface("auto", "default", "default", true, true));
        var defaultTheme = theme("default", "Default", true, true);
        var catppuccin = withTokens(
                theme("catppuccin", "Catppuccin", true, true),
                shared(),
                light("--ui-color-background", "latte"),
                dark("--ui-color-background", "mocha"));
        var nebula = withTokens(
                theme("nebula", "Nebula", false, true),
                shared(),
                light("--ui-color-background", "nebula-light"),
                dark("--ui-color-background", "nebula-dark"));
        when(systemConfigFetcher.fetch("uiTheme", SystemSetting.UIThemeSettings.class))
                .thenReturn(Mono.just(config));
        when(client.listAll(eq(UITheme.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.just(defaultTheme, catppuccin, nebula));
        when(client.fetch(ConfigMap.class, "user-preferences-alice")).thenReturn(Mono.just(preference(preference)));

        var bootstrap = service.getBootstrap("console", "alice").block();

        assertThat(bootstrap).isNotNull();
        assertThat(bootstrap.appearance()).isEqualTo("light");
        assertThat(bootstrap.lightTheme()).isEqualTo("catppuccin");
        assertThat(bootstrap.darkTheme()).isEqualTo("nebula");
        assertThat(bootstrap.tokens().get("light")).containsEntry("--ui-color-background", "latte");
        assertThat(bootstrap.tokens().get("dark")).containsEntry("--ui-color-background", "nebula-dark");
    }

    @Test
    void ignoresUserAppearanceButStillAppliesUserThemeWhenOnlyThemeIsAllowed() {
        var config = settings(
                surface("dark", "default", "default", false, true), surface("auto", "default", "default", true, true));
        var preference = settings(
                surface("light", "catppuccin", "nebula", true, true),
                surface("auto", "default", "default", true, true));
        var defaultTheme = theme("default", "Default", true, true);
        var catppuccin = theme("catppuccin", "Catppuccin", true, true);
        var nebula = theme("nebula", "Nebula", false, true);
        when(systemConfigFetcher.fetch("uiTheme", SystemSetting.UIThemeSettings.class))
                .thenReturn(Mono.just(config));
        when(client.listAll(eq(UITheme.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.just(defaultTheme, catppuccin, nebula));
        when(client.fetch(ConfigMap.class, "user-preferences-alice")).thenReturn(Mono.just(preference(preference)));

        var bootstrap = service.getBootstrap("console", "alice").block();

        assertThat(bootstrap).isNotNull();
        assertThat(bootstrap.appearance()).isEqualTo("dark");
        assertThat(bootstrap.lightTheme()).isEqualTo("catppuccin");
        assertThat(bootstrap.darkTheme()).isEqualTo("nebula");
    }

    @Test
    void ignoresUserThemeWhenThemeSwitchingIsDisabled() {
        var config = settings(
                surface("auto", "default", "catppuccin", true, false),
                surface("auto", "default", "default", true, true));
        var preference = settings(
                surface("light", "nebula", "nebula", true, true), surface("auto", "default", "default", true, true));
        var defaultTheme = theme("default", "Default", true, true);
        var catppuccin = theme("catppuccin", "Catppuccin", true, true);
        var nebula = theme("nebula", "Nebula", false, true);
        when(systemConfigFetcher.fetch("uiTheme", SystemSetting.UIThemeSettings.class))
                .thenReturn(Mono.just(config));
        when(client.listAll(eq(UITheme.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.just(defaultTheme, catppuccin, nebula));
        when(client.fetch(ConfigMap.class, "user-preferences-alice")).thenReturn(Mono.just(preference(preference)));

        var bootstrap = service.getBootstrap("console", "alice").block();

        assertThat(bootstrap).isNotNull();
        assertThat(bootstrap.appearance()).isEqualTo("light");
        assertThat(bootstrap.lightTheme()).isEqualTo("default");
        assertThat(bootstrap.darkTheme()).isEqualTo("catppuccin");
    }

    @Test
    void stripsAdministratorFieldsFromStoredPreference() {
        var config = settings(
                surface("auto", "default", "default", true, true), surface("auto", "default", "default", true, true));
        var defaultTheme = theme("default", "Default", true, true);
        var preference = """
                {"console":{"appearance":"light","lightTheme":"default","darkTheme":"default",\
                "allowUserAppearance":false,"allowUserTheme":false}}
                """;
        when(systemConfigFetcher.fetch("uiTheme", SystemSetting.UIThemeSettings.class))
                .thenReturn(Mono.just(config));
        when(client.listAll(eq(UITheme.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.just(defaultTheme));
        when(client.fetch(ConfigMap.class, "user-preferences-alice")).thenReturn(Mono.just(rawPreference(preference)));

        var bootstrap = service.getBootstrap("console", "alice").block();
        var serialized = JsonMapper.shared().writeValueAsString(bootstrap.preference());

        assertThat(serialized)
                .contains("\"appearance\":\"light\"")
                .doesNotContain("allowUserAppearance")
                .doesNotContain("allowUserTheme");
    }

    @Test
    void fallsBackWhenAUserPreferredThemeIsNotSelectable() {
        var config = settings(
                surface("auto", "default", "default", true, true), surface("auto", "default", "default", true, true));
        var preference = settings(
                surface("auto", "private", "private", true, true), surface("auto", "default", "default", true, true));
        var defaultTheme = theme("default", "Default", true, true);
        var privateTheme = theme("private", "Private", false, false);
        when(systemConfigFetcher.fetch("uiTheme", SystemSetting.UIThemeSettings.class))
                .thenReturn(Mono.just(config));
        when(client.listAll(eq(UITheme.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.just(defaultTheme, privateTheme));
        when(client.fetch(ConfigMap.class, "user-preferences-alice")).thenReturn(Mono.just(preference(preference)));

        var bootstrap = service.getBootstrap("console", "alice", true).block();

        assertThat(bootstrap).isNotNull();
        assertThat(bootstrap.lightTheme()).isEqualTo("default");
        assertThat(bootstrap.darkTheme()).isEqualTo("default");
        assertThat(bootstrap.themes())
                .extracting(UIThemeBootstrap.UIThemeDescriptor::name)
                .containsExactly("default");
    }

    @Test
    void excludesThemesFromInitialBootstrap() {
        var defaultTheme = theme("default", "Default", true, true);
        when(systemConfigFetcher.fetch("uiTheme", SystemSetting.UIThemeSettings.class))
                .thenReturn(Mono.just(settings(
                        surface("auto", "default", "default", true, true),
                        surface("auto", "default", "default", true, true))));
        when(client.listAll(eq(UITheme.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.just(defaultTheme));

        var bootstrap = service.getBootstrap("console", null).block();

        assertThat(bootstrap).isNotNull();
        assertThat(bootstrap.themes()).isEmpty();
        assertThat(bootstrap.lightTheme()).isEqualTo("default");
    }

    @Test
    void mergesThemeOverrideTokensIntoTheDescriptorAndResolvedTheme() {
        var config = settings(
                surface("auto", "default", "default", true, true), surface("auto", "default", "default", true, true));
        var defaultTheme = withTokens(
                theme("default", "Default", true, true),
                shared("--ui-radius", "6px"),
                light("--ui-color-background", "light-bg", "--ui-color-primary", "green"),
                dark("--ui-color-background", "dark-bg"));
        var override =
                override("default", shared("--ui-font-sans", "Inter"), light("--ui-color-primary", "violet"), dark());
        when(systemConfigFetcher.fetch("uiTheme", SystemSetting.UIThemeSettings.class))
                .thenReturn(Mono.just(config));
        when(client.listAll(eq(UITheme.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.just(defaultTheme));
        when(client.listAll(eq(UIThemeOverride.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.just(override));

        var bootstrap = service.getBootstrap("console", null, true).block();

        assertThat(bootstrap).isNotNull();
        assertThat(bootstrap.themes()).singleElement().satisfies(theme -> {
            assertThat(theme.overridden()).isTrue();
            assertThat(theme.tokens().get("shared")).containsEntry("--ui-font-sans", "Inter");
            assertThat(theme.tokens().get("light")).containsEntry("--ui-color-primary", "violet");
        });
        assertThat(bootstrap.tokens().get("light"))
                .containsEntry("--ui-font-sans", "Inter")
                .containsEntry("--ui-color-primary", "violet")
                .containsEntry("--ui-color-background", "light-bg");
    }

    @Test
    void exposesBuiltinAndPluginThemeMetadata() {
        var config = settings(
                surface("auto", "default", "default", true, true), surface("auto", "default", "default", true, true));
        var defaultTheme = theme("default", "Default", true, true);
        var pluginTheme = withLabel(
                theme("plugin-theme", "Plugin theme", false, true), "plugin.halo.run/plugin-name", "demo-plugin");
        when(systemConfigFetcher.fetch("uiTheme", SystemSetting.UIThemeSettings.class))
                .thenReturn(Mono.just(config));
        when(client.listAll(eq(UITheme.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.just(defaultTheme, pluginTheme));

        var bootstrap = service.getBootstrap("console", null, true).block();

        assertThat(bootstrap).isNotNull();
        assertThat(bootstrap.themes())
                .filteredOn(theme -> "plugin-theme".equals(theme.name()))
                .singleElement()
                .satisfies(theme -> {
                    assertThat(theme.builtin()).isFalse();
                    assertThat(theme.userSelectable()).isTrue();
                    assertThat(theme.pluginName()).isEqualTo("demo-plugin");
                    assertThat(theme.overridden()).isFalse();
                });
    }

    @Test
    void resolvesThemesThatMatchTheRequestedAppearance() {
        var config = settings(
                surface("auto", "light-only", "dark-only", true, true),
                surface("auto", "default", "default", true, true));
        var defaultTheme = theme("default", "Default", true, true);
        var lightOnly = withAppearance(theme("light-only", "Light only", false, true), UITheme.Appearance.LIGHT);
        var darkOnly = withAppearance(theme("dark-only", "Dark only", false, true), UITheme.Appearance.DARK);
        when(systemConfigFetcher.fetch("uiTheme", SystemSetting.UIThemeSettings.class))
                .thenReturn(Mono.just(config));
        when(client.listAll(eq(UITheme.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.just(darkOnly, defaultTheme, lightOnly));

        var bootstrap = service.getBootstrap("console", null, true).block();

        assertThat(bootstrap).isNotNull();
        assertThat(bootstrap.lightTheme()).isEqualTo("light-only");
        assertThat(bootstrap.darkTheme()).isEqualTo("dark-only");
        assertThat(bootstrap.themes())
                .extracting(UIThemeBootstrap.UIThemeDescriptor::name, UIThemeBootstrap.UIThemeDescriptor::appearance)
                .containsExactlyInAnyOrder(
                        tuple("default", UITheme.Appearance.BOTH),
                        tuple("dark-only", UITheme.Appearance.DARK),
                        tuple("light-only", UITheme.Appearance.LIGHT));
    }

    @Test
    void fallsBackToTheThemeNameWhenDisplayNameIsBlank() {
        var config = settings(
                surface("auto", "default", "default", true, true), surface("auto", "default", "default", true, true));
        var defaultTheme = withDisplayName(theme("default", "Default", true, true), "  ");
        when(systemConfigFetcher.fetch("uiTheme", SystemSetting.UIThemeSettings.class))
                .thenReturn(Mono.just(config));
        when(client.listAll(eq(UITheme.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.just(defaultTheme));

        var bootstrap = service.getBootstrap("console", null, true).block();

        assertThat(bootstrap).isNotNull();
        assertThat(bootstrap.themes())
                .singleElement()
                .extracting(UIThemeBootstrap.UIThemeDescriptor::displayName)
                .isEqualTo("default");
    }

    @Test
    void fallsBackWhenConfiguredOrPreferredThemesDoNotMatchTheAppearance() {
        var config = settings(
                surface("light", "dark-only", "light-only", true, true),
                surface("auto", "default", "default", true, true));
        var preference = settings(
                surface("light", "dark-only", "light-only", true, true),
                surface("auto", "default", "default", true, true));
        var defaultTheme = theme("default", "Default", true, true);
        var lightOnly = withAppearance(theme("light-only", "Light only", false, true), UITheme.Appearance.LIGHT);
        var darkOnly = withAppearance(theme("dark-only", "Dark only", false, true), UITheme.Appearance.DARK);
        when(systemConfigFetcher.fetch("uiTheme", SystemSetting.UIThemeSettings.class))
                .thenReturn(Mono.just(config));
        when(client.listAll(eq(UITheme.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.just(defaultTheme, lightOnly, darkOnly));
        when(client.fetch(ConfigMap.class, "user-preferences-alice")).thenReturn(Mono.just(preference(preference)));

        var bootstrap = service.getBootstrap("console", "alice").block();

        assertThat(bootstrap).isNotNull();
        assertThat(bootstrap.lightTheme()).isEqualTo("default");
        assertThat(bootstrap.darkTheme()).isEqualTo("default");
    }

    @Test
    void filtersUnsafeTokens() {
        var tokens = new LinkedHashMap<String, String>();
        tokens.put("--ui-color-primary", " red ");
        tokens.put("--ui-color-empty", "   ");
        tokens.put("--ui-color-border", "url(https://example.com/a.png)");
        tokens.put("--ui-color-image", "image-set(\"https://example.com/a.png\" 1x)");
        tokens.put("--ui-color-src", "src(\"https://example.com/a.png\")");
        tokens.put("--ui-color-danger", "red; background: url(x)");
        tokens.put("--ui-color-warning", "</script>");
        tokens.put("color-primary", "blue");
        tokens.put("--ui-color-long", "a".repeat(1025));
        tokens.put(null, "value");
        tokens.put("--ui-color-null", null);

        assertThat(UIThemeService.sanitizeTokens(tokens)).hasSize(1).containsEntry("--ui-color-primary", "red");
    }

    @Test
    void keepsBaseTokenWhenOverrideValueIsUnsafe() {
        var config = settings(
                surface("auto", "default", "default", true, true), surface("auto", "default", "default", true, true));
        var defaultTheme = withTokens(
                theme("default", "Default", true, true), shared(), light("--ui-color-background", "#0f172a"), dark());
        var override = override(
                "default", shared(), light("--ui-color-background", "url(https://example.com/bg.png)"), dark());
        when(systemConfigFetcher.fetch("uiTheme", SystemSetting.UIThemeSettings.class))
                .thenReturn(Mono.just(config));
        when(client.listAll(eq(UITheme.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.just(defaultTheme));
        when(client.listAll(eq(UIThemeOverride.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.just(override));

        var bootstrap = service.getBootstrap("console", null, true).block();

        assertThat(bootstrap).isNotNull();
        assertThat(bootstrap.tokens().get("light")).containsEntry("--ui-color-background", "#0f172a");
        assertThat(bootstrap.themes())
                .singleElement()
                .satisfies(theme ->
                        assertThat(theme.tokens().get("light")).containsEntry("--ui-color-background", "#0f172a"));
    }

    @Test
    void escapesThemeDataBeforeEmbeddingItInHtml() {
        var config = settings(
                surface("auto", "default", "default", true, true), surface("auto", "default", "default", true, true));
        var defaultTheme =
                withDisplayName(theme("default", "Default", true, true), "</script><script>alert('x')</script>");
        when(systemConfigFetcher.fetch("uiTheme", SystemSetting.UIThemeSettings.class))
                .thenReturn(Mono.just(config));
        when(client.listAll(eq(UITheme.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.just(defaultTheme));

        var bootstrap = service.getBootstrap("console", null, true).block();
        var html = service.renderIndexHtml("<html><head><!-- halo-ui-theme --></head><body></body></html>", bootstrap);

        assertThat(html)
                .contains("window.__HALO_UI_THEME__")
                .contains("\\u003c/script\\u003e")
                .doesNotContain("</script><script>alert('x')</script>");
    }

    private static SystemSetting.UIThemeSettings settings(
            SystemSetting.UIThemeSettings.Surface console, SystemSetting.UIThemeSettings.Surface uc) {
        var settings = new SystemSetting.UIThemeSettings();
        settings.setConsole(console);
        settings.setUc(uc);
        return settings;
    }

    private static SystemSetting.UIThemeSettings.Surface surface(
            String appearance,
            String lightTheme,
            String darkTheme,
            boolean allowUserAppearance,
            boolean allowUserTheme) {
        var surface = new SystemSetting.UIThemeSettings.Surface();
        surface.setAppearance(appearance);
        surface.setLightTheme(lightTheme);
        surface.setDarkTheme(darkTheme);
        surface.setAllowUserAppearance(allowUserAppearance);
        surface.setAllowUserTheme(allowUserTheme);
        return surface;
    }

    private static UITheme theme(String name, String displayName, boolean builtin, boolean userSelectable) {
        var metadata = new Metadata();
        metadata.setName(name);
        metadata.setLabels(new LinkedHashMap<>());
        if (builtin) {
            metadata.getLabels().put(UITheme.BUILTIN_LABEL, "true");
        }
        var spec = new UITheme.UIThemeSpec();
        spec.setDisplayName(displayName);
        spec.setUserSelectable(userSelectable);
        spec.setTokens(new UITheme.Tokens());
        var theme = new UITheme();
        theme.setMetadata(metadata);
        theme.setSpec(spec);
        return theme;
    }

    private static UIThemeOverride override(
            String name, Map<String, String> shared, Map<String, String> light, Map<String, String> dark) {
        var tokens = new UITheme.Tokens();
        tokens.setShared(shared);
        tokens.setLight(light);
        tokens.setDark(dark);
        var spec = new UIThemeOverride.UIThemeOverrideSpec();
        spec.setTokens(tokens);
        var metadata = new Metadata();
        metadata.setName(name);
        var override = new UIThemeOverride();
        override.setMetadata(metadata);
        override.setSpec(spec);
        return override;
    }

    private static UITheme withTokens(
            UITheme theme, Map<String, String> shared, Map<String, String> light, Map<String, String> dark) {
        theme.getSpec().getTokens().setShared(shared);
        theme.getSpec().getTokens().setLight(light);
        theme.getSpec().getTokens().setDark(dark);
        return theme;
    }

    private static UITheme withDisplayName(UITheme theme, String displayName) {
        theme.getSpec().setDisplayName(displayName);
        return theme;
    }

    private static UITheme withAppearance(UITheme theme, UITheme.Appearance appearance) {
        theme.getSpec().setAppearance(appearance);
        return theme;
    }

    private static UITheme withLabel(UITheme theme, String key, String value) {
        theme.getMetadata().getLabels().put(key, value);
        return theme;
    }

    private static ConfigMap preference(SystemSetting.UIThemeSettings settings) {
        return rawPreference(JsonMapper.shared()
                .writeValueAsString(new UIThemeBootstrap.UIThemePreference(
                        toSurfacePreference(settings.getConsole()), toSurfacePreference(settings.getUc()))));
    }

    private static UIThemeBootstrap.SurfacePreference toSurfacePreference(
            SystemSetting.UIThemeSettings.Surface surface) {
        return new UIThemeBootstrap.SurfacePreference(
                surface.getAppearance(), surface.getLightTheme(), surface.getDarkTheme());
    }

    private static ConfigMap rawPreference(String json) {
        var configMap = new ConfigMap();
        configMap.setMetadata(new Metadata());
        configMap.getMetadata().setName("user-preferences-alice");
        configMap.setData(new HashMap<>(Map.of("ui", json)));
        return configMap;
    }

    private static Map<String, String> shared(String... values) {
        return pairs(values);
    }

    private static Map<String, String> light(String... values) {
        return pairs(values);
    }

    private static Map<String, String> dark(String... values) {
        return pairs(values);
    }

    private static Map<String, String> pairs(String... values) {
        var result = new LinkedHashMap<String, String>();
        for (int index = 0; index < values.length; index += 2) {
            result.put(values[index], values[index + 1]);
        }
        return result;
    }
}
