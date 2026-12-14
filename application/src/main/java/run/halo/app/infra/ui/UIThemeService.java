package run.halo.app.infra.ui;

import static run.halo.app.extension.ExtensionUtil.notDeleting;
import static run.halo.app.plugin.PluginConst.PLUGIN_NAME_LABEL_NAME;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.UITheme;
import run.halo.app.core.extension.UIThemeOverride;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.ListOptions;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.infra.SystemConfigFetcher;
import run.halo.app.infra.SystemSetting;
import tools.jackson.databind.json.JsonMapper;

/** Resolves UI themes for the Console and User Center. */
@Slf4j
@Service
@RequiredArgsConstructor
public class UIThemeService {

    static final String PREFERENCE_GROUP = "ui";
    static final String PREFERENCE_PREFIX = "user-preferences-";
    static final String DEFAULT_THEME = "default";
    static final String AUTO = "auto";
    static final String LIGHT = "light";
    static final String DARK = "dark";

    private static final Comparator<UITheme> THEME_ORDER = Comparator.comparing(
                    (UITheme theme) -> !DEFAULT_THEME.equals(themeName(theme)))
            .thenComparing(theme -> !isBuiltin(theme))
            .thenComparing(UIThemeService::isPluginTheme)
            .thenComparing(UIThemeService::themeDisplayName, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(UIThemeService::themeName);

    private final ReactiveExtensionClient client;
    private final SystemConfigFetcher systemConfigFetcher;
    private final JsonMapper mapper;

    /**
     * Builds the bootstrap payload for a UI surface.
     *
     * @param surface the UI surface, {@code console} or {@code uc}
     * @param username the current username, or {@code null} for anonymous users
     */
    public Mono<UIThemeBootstrap> getBootstrap(String surface, String username) {
        return getBootstrap(surface, username, false);
    }

    /**
     * Builds the bootstrap payload for a UI surface.
     *
     * @param surface the UI surface, {@code console} or {@code uc}
     * @param username the current username, or {@code null} for anonymous users
     * @param includeThemes whether to include the selectable theme descriptors
     */
    public Mono<UIThemeBootstrap> getBootstrap(String surface, String username, boolean includeThemes) {
        return Mono.zip(getConfig(), listThemes(), listOverrides(), loadPreference(username))
                .map(tuple -> buildBootstrap(
                        surface,
                        tuple.getT1(),
                        tuple.getT2(),
                        tuple.getT3(),
                        tuple.getT4().orElse(null),
                        includeThemes));
    }

    /** Injects the theme bootstrap and an early appearance selection into the UI HTML template. */
    public String renderIndexHtml(String template, UIThemeBootstrap bootstrap) {
        var script = "<script>" + bootstrapScript(bootstrap) + "</script>";
        var marker = "<!-- halo-ui-theme -->";
        if (template.contains(marker)) {
            return template.replace(marker, script);
        }
        if (template.contains("</head>")) {
            return template.replace("</head>", script + "</head>");
        }
        return template;
    }

    /**
     * Builds a bootstrap payload without any persisted data. Used as a last resort so a page render never fails because
     * of theme configuration.
     */
    public UIThemeBootstrap emptyBootstrap(String surface) {
        var settings = new SystemSetting.UIThemeSettings();
        settings.setConsole(defaultSurface());
        settings.setUc(defaultSurface());
        return buildBootstrap(surface, settings, List.of(), Map.of(), null, false);
    }

    private Mono<SystemSetting.UIThemeSettings> getConfig() {
        return systemConfigFetcher
                .fetch(SystemSetting.UIThemeSettings.GROUP, SystemSetting.UIThemeSettings.class)
                .map(this::normalizeConfig)
                .defaultIfEmpty(normalizeConfig(null))
                .onErrorResume(error -> {
                    log.warn("Failed to read UI theme system config, falling back to defaults.", error);
                    return Mono.just(normalizeConfig(null));
                });
    }

    private Mono<List<UITheme>> listThemes() {
        var options = ListOptions.builder().andQuery(notDeleting()).build();
        return client.listAll(UITheme.class, options, Sort.unsorted())
                .collectList()
                .map(themes -> themes.stream().sorted(THEME_ORDER).toList())
                .onErrorResume(error -> {
                    log.warn("Failed to list UI themes, falling back to an empty list.", error);
                    return Mono.just(List.of());
                });
    }

    private Mono<Map<String, UIThemeOverride>> listOverrides() {
        var options = ListOptions.builder().andQuery(notDeleting()).build();
        return client.listAll(UIThemeOverride.class, options, Sort.unsorted())
                .collectList()
                .map(overrides -> {
                    var byName = new LinkedHashMap<String, UIThemeOverride>();
                    for (var override : overrides) {
                        if (override.getMetadata() == null
                                || StringUtils.isBlank(override.getMetadata().getName())) {
                            continue;
                        }
                        if (override.getSpec() == null || override.getSpec().getTokens() == null) {
                            continue;
                        }
                        byName.put(override.getMetadata().getName(), override);
                    }
                    return Map.copyOf(byName);
                })
                .onErrorResume(error -> {
                    log.warn("Failed to list UI theme overrides, falling back to an empty map.", error);
                    return Mono.just(Map.of());
                });
    }

    private Mono<Optional<UIThemeBootstrap.UIThemePreference>> loadPreference(String username) {
        if (StringUtils.isBlank(username)) {
            return Mono.just(Optional.empty());
        }
        return client.fetch(ConfigMap.class, PREFERENCE_PREFIX + username)
                .mapNotNull(ConfigMap::getData)
                .mapNotNull(data -> data.get(PREFERENCE_GROUP))
                .flatMap(json -> Mono.fromCallable(
                        () -> Optional.ofNullable(mapper.readValue(json, UIThemeBootstrap.UIThemePreference.class))))
                .defaultIfEmpty(Optional.empty())
                .onErrorResume(error -> {
                    log.warn("Failed to read UI theme preference for {}.", username, error);
                    return Mono.just(Optional.empty());
                });
    }

    private UIThemeBootstrap buildBootstrap(
            String surface,
            SystemSetting.UIThemeSettings config,
            List<UITheme> themes,
            Map<String, UIThemeOverride> overrides,
            UIThemeBootstrap.UIThemePreference preference,
            boolean includeThemes) {
        var byName = new LinkedHashMap<String, UITheme>();
        var effectiveTokens = new LinkedHashMap<String, UITheme.Tokens>();
        for (var theme : themes) {
            if (theme.getMetadata() == null
                    || StringUtils.isBlank(theme.getMetadata().getName())) {
                continue;
            }
            var name = theme.getMetadata().getName();
            byName.put(name, theme);
            effectiveTokens.put(
                    name,
                    mergeOverrideTokens(
                            theme.getSpec() == null ? null : theme.getSpec().getTokens(), overrides.get(name)));
        }

        var configSurface = surface(config, surface);
        var prefSurface = preference == null ? null : preferenceSurface(preference, surface);
        var allowUserAppearance = configSurface.isAllowUserAppearance();
        var allowUserTheme = configSurface.isAllowUserTheme();

        var appearance = resolveAppearance(configSurface, prefSurface, allowUserAppearance);
        var lightTheme = resolveAppearanceTheme(configSurface, prefSurface, allowUserTheme, true, byName);
        var darkTheme = resolveAppearanceTheme(configSurface, prefSurface, allowUserTheme, false, byName);

        var tokens = new LinkedHashMap<String, Map<String, String>>();
        tokens.put(LIGHT, mergeTokens(effectiveTokens.get(lightTheme), LIGHT));
        tokens.put(DARK, mergeTokens(effectiveTokens.get(darkTheme), DARK));

        var descriptors = includeThemes
                ? byName.values().stream()
                        .filter(UIThemeService::isUserSelectable)
                        .map(theme -> toDescriptor(
                                theme, overrides.containsKey(themeName(theme)), effectiveTokens.get(themeName(theme))))
                        .toList()
                : List.<UIThemeBootstrap.UIThemeDescriptor>of();

        return new UIThemeBootstrap(
                surface,
                allowUserAppearance,
                allowUserTheme,
                appearance,
                lightTheme,
                darkTheme,
                tokens,
                config,
                preference,
                descriptors);
    }

    private SystemSetting.UIThemeSettings normalizeConfig(SystemSetting.UIThemeSettings config) {
        var normalized = config == null ? new SystemSetting.UIThemeSettings() : config;
        if (normalized.getConsole() == null) {
            normalized.setConsole(defaultSurface());
        }
        if (normalized.getUc() == null) {
            normalized.setUc(defaultSurface());
        }
        normalizeSurface(normalized.getConsole());
        normalizeSurface(normalized.getUc());
        return normalized;
    }

    private static SystemSetting.UIThemeSettings.Surface defaultSurface() {
        var surface = new SystemSetting.UIThemeSettings.Surface();
        surface.setAppearance(LIGHT);
        surface.setLightTheme(DEFAULT_THEME);
        surface.setDarkTheme(DEFAULT_THEME);
        surface.setAllowUserAppearance(true);
        surface.setAllowUserTheme(true);
        return surface;
    }

    private static void normalizeSurface(SystemSetting.UIThemeSettings.Surface surface) {
        if (StringUtils.isBlank(surface.getAppearance())) {
            surface.setAppearance(LIGHT);
        }
        if (StringUtils.isBlank(surface.getLightTheme())) {
            surface.setLightTheme(DEFAULT_THEME);
        }
        if (StringUtils.isBlank(surface.getDarkTheme())) {
            surface.setDarkTheme(DEFAULT_THEME);
        }
    }

    private static SystemSetting.UIThemeSettings.Surface surface(
            SystemSetting.UIThemeSettings settings, String surface) {
        return "uc".equals(surface) ? settings.getUc() : settings.getConsole();
    }

    private static UIThemeBootstrap.SurfacePreference preferenceSurface(
            UIThemeBootstrap.UIThemePreference preference, String surface) {
        return "uc".equals(surface) ? preference.uc() : preference.console();
    }

    private static String normalizeAppearance(String appearance) {
        if (LIGHT.equalsIgnoreCase(appearance)) {
            return LIGHT;
        }
        if (DARK.equalsIgnoreCase(appearance)) {
            return DARK;
        }
        return AUTO;
    }

    private static String resolveAppearance(
            SystemSetting.UIThemeSettings.Surface config,
            UIThemeBootstrap.SurfacePreference preference,
            boolean allowUserAppearance) {
        if (allowUserAppearance && preference != null && StringUtils.isNotBlank(preference.appearance())) {
            return normalizeAppearance(preference.appearance());
        }
        return normalizeAppearance(config.getAppearance());
    }

    private static String resolveAppearanceTheme(
            SystemSetting.UIThemeSettings.Surface config,
            UIThemeBootstrap.SurfacePreference preference,
            boolean allowUserTheme,
            boolean light,
            Map<String, UITheme> themes) {
        if (allowUserTheme && preference != null) {
            var preferred = light ? preference.lightTheme() : preference.darkTheme();
            if (StringUtils.isNotBlank(preferred)) {
                var theme = themes.get(preferred);
                if (theme != null && isUserSelectable(theme) && supportsAppearance(theme, light)) {
                    return preferred;
                }
            }
        }
        var configured = light ? config.getLightTheme() : config.getDarkTheme();
        return resolveThemeName(configured, false, themes, DEFAULT_THEME, light);
    }

    private static String resolveThemeName(
            String candidate,
            boolean requireUserSelectable,
            Map<String, UITheme> themes,
            String fallback,
            boolean light) {
        if (StringUtils.isNotBlank(candidate)) {
            var theme = themes.get(candidate);
            if (theme != null
                    && (!requireUserSelectable || isUserSelectable(theme))
                    && supportsAppearance(theme, light)) {
                return candidate;
            }
        }
        var fallbackTheme = themes.get(fallback);
        if (fallbackTheme != null && supportsAppearance(fallbackTheme, light)) {
            return fallback;
        }
        return themes.values().stream()
                .filter(theme -> supportsAppearance(theme, light))
                .map(UIThemeService::themeName)
                .findFirst()
                .orElse(fallback);
    }

    private UIThemeBootstrap.UIThemeDescriptor toDescriptor(UITheme theme, boolean overridden, UITheme.Tokens tokens) {
        var spec = theme.getSpec();
        var labels = Optional.ofNullable(theme.getMetadata().getLabels()).orElseGet(Map::of);
        var sanitizedTokens = new LinkedHashMap<String, Map<String, String>>();
        sanitizedTokens.put("shared", sanitizeTokens(tokens == null ? null : tokens.getShared()));
        sanitizedTokens.put("light", sanitizeTokens(tokens == null ? null : tokens.getLight()));
        sanitizedTokens.put("dark", sanitizeTokens(tokens == null ? null : tokens.getDark()));
        return new UIThemeBootstrap.UIThemeDescriptor(
                themeName(theme),
                themeDisplayName(theme),
                Boolean.parseBoolean(labels.get(UITheme.BUILTIN_LABEL)),
                spec == null || !Boolean.FALSE.equals(spec.getUserSelectable()),
                spec == null || spec.getAppearance() == null ? UITheme.Appearance.BOTH : spec.getAppearance(),
                labels.get(PLUGIN_NAME_LABEL_NAME),
                overridden,
                sanitizedTokens);
    }

    private static boolean supportsAppearance(UITheme theme, boolean light) {
        var appearance = theme.getSpec() == null ? null : theme.getSpec().getAppearance();
        if (appearance == null || appearance == UITheme.Appearance.BOTH) {
            return true;
        }
        return light ? appearance == UITheme.Appearance.LIGHT : appearance == UITheme.Appearance.DARK;
    }

    private static boolean isUserSelectable(UITheme theme) {
        return theme.getSpec() == null || !Boolean.FALSE.equals(theme.getSpec().getUserSelectable());
    }

    private static boolean isBuiltin(UITheme theme) {
        if (theme.getMetadata() == null || theme.getMetadata().getLabels() == null) {
            return false;
        }
        return Boolean.parseBoolean(theme.getMetadata().getLabels().get(UITheme.BUILTIN_LABEL));
    }

    private static boolean isPluginTheme(UITheme theme) {
        if (theme.getMetadata() == null || theme.getMetadata().getLabels() == null) {
            return false;
        }
        return StringUtils.isNotBlank(theme.getMetadata().getLabels().get(PLUGIN_NAME_LABEL_NAME));
    }

    private static String themeName(UITheme theme) {
        return theme.getMetadata() == null
                ? ""
                : StringUtils.defaultString(theme.getMetadata().getName());
    }

    private static String themeDisplayName(UITheme theme) {
        if (theme.getSpec() == null) {
            return themeName(theme);
        }
        return StringUtils.defaultIfBlank(theme.getSpec().getDisplayName(), themeName(theme));
    }

    private static UITheme.Tokens mergeOverrideTokens(UITheme.Tokens base, UIThemeOverride override) {
        var overrideTokens = override == null || override.getSpec() == null
                ? null
                : override.getSpec().getTokens();
        var safeBase = sanitizeTokenGroups(base);
        var safeOverride = sanitizeTokenGroups(overrideTokens);
        var merged = new UITheme.Tokens();
        merged.setShared(mergeMaps(safeBase.getShared(), safeOverride.getShared()));
        merged.setLight(mergeMaps(safeBase.getLight(), safeOverride.getLight()));
        merged.setDark(mergeMaps(safeBase.getDark(), safeOverride.getDark()));
        return merged;
    }

    private static UITheme.Tokens sanitizeTokenGroups(UITheme.Tokens tokens) {
        var sanitized = new UITheme.Tokens();
        if (tokens == null) {
            return sanitized;
        }
        sanitized.setShared(sanitizeTokens(tokens.getShared()));
        sanitized.setLight(sanitizeTokens(tokens.getLight()));
        sanitized.setDark(sanitizeTokens(tokens.getDark()));
        return sanitized;
    }

    private static Map<String, String> mergeMaps(Map<String, String> base, Map<String, String> override) {
        var merged = new LinkedHashMap<String, String>();
        if (base != null) {
            merged.putAll(base);
        }
        if (override != null) {
            merged.putAll(override);
        }
        return merged;
    }

    private static Map<String, String> mergeTokens(UITheme.Tokens tokens, String appearance) {
        var merged = new LinkedHashMap<String, String>();
        if (tokens == null) {
            return merged;
        }
        merged.putAll(sanitizeTokens(tokens.getShared()));
        merged.putAll(sanitizeTokens(DARK.equals(appearance) ? tokens.getDark() : tokens.getLight()));
        return merged;
    }

    static Map<String, String> sanitizeTokens(Map<String, String> tokens) {
        var result = new LinkedHashMap<String, String>();
        if (tokens == null) {
            return result;
        }
        for (var entry : new ArrayList<>(tokens.entrySet())) {
            var name = entry.getKey();
            var value = entry.getValue();
            if (StringUtils.isBlank(name) || value == null) {
                continue;
            }
            name = name.trim();
            value = value.trim();
            if (!UIThemeTokenRules.isSafeToken(name, value)) {
                continue;
            }
            result.put(name, value);
        }
        return result;
    }

    private String bootstrapScript(UIThemeBootstrap bootstrap) {
        var json = toScriptJson(bootstrap);
        return """
                (function () {
                  var bootstrap = window.__HALO_UI_THEME__ = %s;
                  var media = window.matchMedia && window.matchMedia("(prefers-color-scheme: dark)");
                  var appearance = bootstrap.appearance === "auto"
                    ? (media && media.matches ? "dark" : "light")
                    : bootstrap.appearance;
                  var theme = appearance === "dark" ? bootstrap.darkTheme : bootstrap.lightTheme;
                  var tokens = (bootstrap.tokens && bootstrap.tokens[appearance]) || {};
                  var root = document.documentElement;
                  root.dataset.theme = appearance;
                  root.dataset.themePreset = theme;
                  root.dataset.uiTheme = theme;
                  root.style.colorScheme = appearance;
                  Object.keys(tokens).forEach(function (name) {
                    root.style.setProperty(name, tokens[name]);
                  });
                  var colorScheme = document.querySelector('meta[name="color-scheme"]');
                  if (colorScheme) {
                    colorScheme.setAttribute("content", appearance);
                  }
                  var themeColor = document.querySelector('meta[name="theme-color"]');
                  if (themeColor) {
                    var applyThemeColor = function () {
                      var resolved = document.body ? getComputedStyle(document.body).backgroundColor : "";
                      if (!resolved || resolved === "rgba(0, 0, 0, 0)") {
                        var token = tokens["--ui-color-background"] || "";
                        resolved = token.indexOf("var(") === -1 ? token : "";
                      }
                      if (resolved) {
                        themeColor.setAttribute("content", resolved);
                      }
                    };
                    if (document.body) {
                      applyThemeColor();
                    } else {
                      document.addEventListener("DOMContentLoaded", applyThemeColor, { once: true });
                    }
                  }
                })();
                """.formatted(json);
    }

    private String toScriptJson(UIThemeBootstrap bootstrap) {
        try {
            var json = Objects.requireNonNull(mapper.writeValueAsString(bootstrap));
            return json.replace("&", "\\u0026")
                    .replace("<", "\\u003c")
                    .replace(">", "\\u003e")
                    .replace("\u2028", "\\u2028")
                    .replace("\u2029", "\\u2029");
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize UI theme bootstrap.", e);
        }
    }
}
