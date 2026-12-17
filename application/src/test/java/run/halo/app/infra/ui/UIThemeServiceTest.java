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

        var bootstrap = service.getBootstrap("console").block();

        assertThat(bootstrap).isNotNull();
        assertThat(bootstrap.appearance()).isEqualTo("light");
        assertThat(bootstrap.config().getConsole().getAppearance()).isEqualTo("light");
        assertThat(bootstrap.config().getUc().getAppearance()).isEqualTo("light");
        verify(client, never()).fetch(eq(ConfigMap.class), anyString());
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

        var bootstrap = service.getBootstrap("console").block();

        assertThat(bootstrap).isNotNull();
        assertThat(bootstrap.appearance()).isEqualTo("light");
    }

    @Test
    void resolvesSiteConfiguredLightAndDarkThemesPerSurface() {
        var config = settings(
                surface("auto", "default", "catppuccin", true, true),
                surface("dark", "catppuccin", "default", false, false));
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

        var consoleBootstrap = service.getBootstrap("console", true).block();
        var ucBootstrap = service.getBootstrap("uc", false).block();

        assertThat(consoleBootstrap).isNotNull();
        assertThat(consoleBootstrap.appearance()).isEqualTo("auto");
        assertThat(consoleBootstrap.lightTheme()).isEqualTo("default");
        assertThat(consoleBootstrap.darkTheme()).isEqualTo("catppuccin");
        assertThat(consoleBootstrap.allowUserAppearance()).isTrue();
        assertThat(consoleBootstrap.allowUserTheme()).isTrue();
        assertThat(consoleBootstrap.tokens().get("light"))
                .containsEntry("--ui-radius", "6px")
                .containsEntry("--ui-color-background", "light-bg");
        assertThat(consoleBootstrap.tokens().get("dark"))
                .containsEntry("--ui-radius", "8px")
                .containsEntry("--ui-color-background", "mocha");
        assertThat(consoleBootstrap.themes())
                .extracting(UIThemeBootstrap.UIThemeDescriptor::name)
                .containsExactly("default", "catppuccin");
        assertThat(consoleBootstrap.themeVersions()).containsOnlyKeys("default", "catppuccin");

        assertThat(ucBootstrap).isNotNull();
        assertThat(ucBootstrap.surface()).isEqualTo("uc");
        assertThat(ucBootstrap.appearance()).isEqualTo("dark");
        assertThat(ucBootstrap.lightTheme()).isEqualTo("catppuccin");
        assertThat(ucBootstrap.darkTheme()).isEqualTo("default");
        assertThat(ucBootstrap.allowUserAppearance()).isFalse();
        assertThat(ucBootstrap.allowUserTheme()).isFalse();
        verify(client, never()).fetch(eq(ConfigMap.class), anyString());
    }

    @Test
    void exposesThemeVersionsOnlyForUserSelectableThemesWithAppearancePrefix() {
        var config = settings(
                surface("auto", "default", "default", true, true), surface("auto", "default", "default", true, true));
        var defaultTheme = theme("default", "Default", true, true);
        var lightOnly = withAppearance(theme("light-only", "Light only", false, true), UITheme.Appearance.LIGHT);
        var darkOnly = withAppearance(theme("dark-only", "Dark only", false, true), UITheme.Appearance.DARK);
        var privateTheme = theme("private", "Private", false, false);
        when(systemConfigFetcher.fetch("uiTheme", SystemSetting.UIThemeSettings.class))
                .thenReturn(Mono.just(config));
        when(client.listAll(eq(UITheme.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.just(defaultTheme, lightOnly, darkOnly, privateTheme));

        var bootstrap = service.getBootstrap("console", true).block();

        assertThat(bootstrap).isNotNull();
        assertThat(bootstrap.themeVersions()).containsOnlyKeys("default", "light-only", "dark-only");
        assertThat(bootstrap.themeVersions().get("default")).matches("^both:[0-9a-f]{16}$");
        assertThat(bootstrap.themeVersions().get("light-only")).matches("^light:[0-9a-f]{16}$");
        assertThat(bootstrap.themeVersions().get("dark-only")).matches("^dark:[0-9a-f]{16}$");
        assertThat(bootstrap.themes())
                .extracting(UIThemeBootstrap.UIThemeDescriptor::name)
                .containsExactlyInAnyOrder("default", "light-only", "dark-only");
    }

    @Test
    void changesThemeVersionWhenOverrideTokensChange() {
        var config = settings(
                surface("auto", "default", "default", true, true), surface("auto", "default", "default", true, true));
        var defaultTheme = withTokens(
                theme("default", "Default", true, true),
                shared("--ui-radius", "6px"),
                light("--ui-color-primary", "green"),
                dark("--ui-color-primary", "mint"));
        when(systemConfigFetcher.fetch("uiTheme", SystemSetting.UIThemeSettings.class))
                .thenReturn(Mono.just(config));
        when(client.listAll(eq(UITheme.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.just(defaultTheme));

        var baseBootstrap = service.getBootstrap("console").block();

        var override = override("default", shared(), light("--ui-color-primary", "violet"), dark());
        when(client.listAll(eq(UIThemeOverride.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.just(override));

        var overriddenBootstrap = service.getBootstrap("console").block();

        assertThat(baseBootstrap).isNotNull();
        assertThat(overriddenBootstrap).isNotNull();
        assertThat(overriddenBootstrap.themeVersions().get("default"))
                .isNotEqualTo(baseBootstrap.themeVersions().get("default"));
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

        var bootstrap = service.getBootstrap("console").block();

        assertThat(bootstrap).isNotNull();
        assertThat(bootstrap.themes()).isEmpty();
        assertThat(bootstrap.themeVersions()).containsOnlyKeys("default");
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

        var bootstrap = service.getBootstrap("console", true).block();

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

        var bootstrap = service.getBootstrap("console", true).block();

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

        var bootstrap = service.getBootstrap("console", true).block();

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

        var bootstrap = service.getBootstrap("console", true).block();

        assertThat(bootstrap).isNotNull();
        assertThat(bootstrap.themes())
                .singleElement()
                .extracting(UIThemeBootstrap.UIThemeDescriptor::displayName)
                .isEqualTo("default");
    }

    @Test
    void fallsBackWhenConfiguredThemesDoNotMatchTheAppearance() {
        var config = settings(
                surface("light", "dark-only", "light-only", true, true),
                surface("auto", "default", "default", true, true));
        var defaultTheme = theme("default", "Default", true, true);
        var lightOnly = withAppearance(theme("light-only", "Light only", false, true), UITheme.Appearance.LIGHT);
        var darkOnly = withAppearance(theme("dark-only", "Dark only", false, true), UITheme.Appearance.DARK);
        when(systemConfigFetcher.fetch("uiTheme", SystemSetting.UIThemeSettings.class))
                .thenReturn(Mono.just(config));
        when(client.listAll(eq(UITheme.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.just(defaultTheme, lightOnly, darkOnly));

        var bootstrap = service.getBootstrap("console").block();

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

        var bootstrap = service.getBootstrap("console", true).block();

        assertThat(bootstrap).isNotNull();
        assertThat(bootstrap.tokens().get("light")).containsEntry("--ui-color-background", "#0f172a");
        assertThat(bootstrap.themes())
                .singleElement()
                .satisfies(theme ->
                        assertThat(theme.tokens().get("light")).containsEntry("--ui-color-background", "#0f172a"));
    }

    @Test
    void escapesThemeDataAndReadsLocalPreferenceInBootstrapHtml() {
        var config = settings(
                surface("auto", "default", "default", true, true), surface("auto", "default", "default", true, true));
        var defaultTheme =
                withDisplayName(theme("default", "Default", true, true), "</script><script>alert('x')</script>");
        when(systemConfigFetcher.fetch("uiTheme", SystemSetting.UIThemeSettings.class))
                .thenReturn(Mono.just(config));
        when(client.listAll(eq(UITheme.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.just(defaultTheme));

        var bootstrap = service.getBootstrap("console", true).block();
        var html = service.renderIndexHtml("<html><head><!-- halo-ui-theme --></head><body></body></html>", bootstrap);

        assertThat(html)
                .contains("window.__HALO_UI_THEME__")
                .contains("window.localStorage.getItem(\"halo:ui-theme\")")
                .contains("bootstrap.themeVersions")
                .contains("Object.prototype.hasOwnProperty.call(versions, preferredTheme)")
                .contains("typeof versions[preferredTheme] === \"string\"")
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
