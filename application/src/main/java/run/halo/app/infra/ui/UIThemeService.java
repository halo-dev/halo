package run.halo.app.infra.ui;

import static run.halo.app.extension.ExtensionUtil.notDeleting;
import static run.halo.app.plugin.PluginConst.PLUGIN_NAME_LABEL_NAME;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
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
import run.halo.app.extension.ListOptions;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.infra.SystemConfigFetcher;
import run.halo.app.infra.SystemSetting;
import tools.jackson.databind.json.JsonMapper;

/** Resolves site-level UI themes for the Console and User Center. */
@Slf4j
@Service
@RequiredArgsConstructor
public class UIThemeService {

    static final String STORAGE_KEY = "halo:ui-theme";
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
     */
    public Mono<UIThemeBootstrap> getBootstrap(String surface) {
        return getBootstrap(surface, false);
    }

    /**
     * Builds the bootstrap payload for a UI surface.
     *
     * @param surface the UI surface, {@code console} or {@code uc}
     * @param includeThemes whether to include the selectable theme descriptors
     */
    public Mono<UIThemeBootstrap> getBootstrap(String surface, boolean includeThemes) {
        return Mono.zip(getConfig(), listThemes(), listOverrides())
                .map(tuple -> buildBootstrap(surface, tuple.getT1(), tuple.getT2(), tuple.getT3(), includeThemes));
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
        return buildBootstrap(surface, settings, List.of(), Map.of(), false);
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

    private UIThemeBootstrap buildBootstrap(
            String surface,
            SystemSetting.UIThemeSettings config,
            List<UITheme> themes,
            Map<String, UIThemeOverride> overrides,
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
        var allowUserAppearance = configSurface.isAllowUserAppearance();
        var allowUserTheme = configSurface.isAllowUserTheme();

        var appearance = normalizeAppearance(configSurface.getAppearance());
        var lightTheme = resolveThemeName(configSurface.getLightTheme(), byName, DEFAULT_THEME, true);
        var darkTheme = resolveThemeName(configSurface.getDarkTheme(), byName, DEFAULT_THEME, false);

        var tokens = new LinkedHashMap<String, Map<String, String>>();
        tokens.put(LIGHT, mergeTokens(effectiveTokens.get(lightTheme), LIGHT));
        tokens.put(DARK, mergeTokens(effectiveTokens.get(darkTheme), DARK));

        var themeVersions = new LinkedHashMap<String, String>();
        for (var theme : byName.values()) {
            if (!isUserSelectable(theme)) {
                continue;
            }
            var name = themeName(theme);
            themeVersions.put(name, themeVersion(theme, effectiveTokens.get(name)));
        }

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
                themeVersions,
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

    private static String normalizeAppearance(String appearance) {
        if (LIGHT.equalsIgnoreCase(appearance)) {
            return LIGHT;
        }
        if (DARK.equalsIgnoreCase(appearance)) {
            return DARK;
        }
        return AUTO;
    }

    private static String resolveThemeName(
            String candidate, Map<String, UITheme> themes, String fallback, boolean light) {
        if (StringUtils.isNotBlank(candidate)) {
            var theme = themes.get(candidate);
            if (theme != null && supportsAppearance(theme, light)) {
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

    private static String themeVersion(UITheme theme, UITheme.Tokens effectiveTokens) {
        var appearance = theme.getSpec() == null || theme.getSpec().getAppearance() == null
                ? UITheme.Appearance.BOTH
                : theme.getSpec().getAppearance();
        var prefix = appearance.name().toLowerCase(Locale.ROOT);
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            updateDigest(digest, "appearance", prefix);
            if (effectiveTokens != null) {
                updateTokenDigest(digest, "shared", effectiveTokens.getShared());
                updateTokenDigest(digest, "light", effectiveTokens.getLight());
                updateTokenDigest(digest, "dark", effectiveTokens.getDark());
            }
            var hash = HexFormat.of().formatHex(digest.digest()).substring(0, 16);
            return prefix + ":" + hash;
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm is unavailable.", e);
        }
    }

    private static void updateTokenDigest(MessageDigest digest, String group, Map<String, String> tokens) {
        updateDigest(digest, "group", group);
        if (tokens == null || tokens.isEmpty()) {
            return;
        }
        tokens.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> updateDigest(digest, entry.getKey(), entry.getValue()));
    }

    private static void updateDigest(MessageDigest digest, String key, String value) {
        digest.update(key.getBytes(StandardCharsets.UTF_8));
        digest.update((byte) 0);
        digest.update(StringUtils.defaultString(value).getBytes(StandardCharsets.UTF_8));
        digest.update((byte) 0);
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
                  var stored = null;
                  try {
                    var raw = window.localStorage && window.localStorage.getItem("%s");
                    if (raw) {
                      var parsed = JSON.parse(raw);
                      if (parsed && typeof parsed === "object" && !Array.isArray(parsed)) {
                        stored = parsed;
                      }
                    }
                  } catch (e) {}
                  var appearanceMode = bootstrap.appearance;
                  if (
                    bootstrap.allowUserAppearance !== false &&
                    stored &&
                    (stored.appearance === "auto" || stored.appearance === "light" || stored.appearance === "dark")
                  ) {
                    appearanceMode = stored.appearance;
                  }
                  var media = window.matchMedia && window.matchMedia("(prefers-color-scheme: dark)");
                  var appearance = appearanceMode === "auto"
                    ? (media && media.matches ? "dark" : "light")
                    : (appearanceMode === "dark" ? "dark" : "light");
                  var defaultTheme = appearance === "dark" ? bootstrap.darkTheme : bootstrap.lightTheme;
                  var theme = defaultTheme;
                  var tokens = (bootstrap.tokens && bootstrap.tokens[appearance]) || {};
                  if (bootstrap.allowUserTheme !== false && stored) {
                    var preferredTheme = appearance === "dark" ? stored.darkTheme : stored.lightTheme;
                    var versions = bootstrap.themeVersions || {};
                    var version =
                      typeof preferredTheme === "string" &&
                      Object.prototype.hasOwnProperty.call(versions, preferredTheme) &&
                      typeof versions[preferredTheme] === "string"
                        ? versions[preferredTheme]
                        : "";
                    if (
                      version &&
                      (version.indexOf("both:") === 0 || version.indexOf(appearance + ":") === 0)
                    ) {
                      if (preferredTheme === defaultTheme) {
                        theme = defaultTheme;
                      } else {
                        var cached =
                          stored.cache &&
                          typeof stored.cache === "object" &&
                          Object.prototype.hasOwnProperty.call(stored.cache, appearance)
                            ? stored.cache[appearance]
                            : null;
                        if (
                          cached &&
                          cached.name === preferredTheme &&
                          cached.version === version &&
                          cached.tokens &&
                          typeof cached.tokens === "object" &&
                          !Array.isArray(cached.tokens)
                        ) {
                          theme = preferredTheme;
                          tokens = cached.tokens;
                        }
                      }
                    }
                  }
                  var root = document.documentElement;
                  root.dataset.theme = appearance;
                  root.dataset.themePreset = theme;
                  root.dataset.uiTheme = theme;
                  root.style.colorScheme = appearance;
                  var safeBg = "";
                  Object.keys(tokens).forEach(function (name) {
                    var value = tokens[name];
                    if (
                      typeof name !== "string" ||
                      typeof value !== "string" ||
                      !/^--ui-[a-zA-Z0-9-]+$/.test(name)
                    ) {
                      return;
                    }
                    var normalized = value.trim();
                    var lower = normalized.toLowerCase();
                    if (
                      normalized.length === 0 ||
                      normalized.length > 1024 ||
                      /[<>{}\\\\]|;|[\\x00-\\x1F\\x7F]/.test(normalized) ||
                      lower.indexOf("url(") !== -1 ||
                      lower.indexOf("image-set(") !== -1 ||
                      lower.indexOf("src(") !== -1 ||
                      lower.indexOf("expression(") !== -1 ||
                      lower.indexOf("@import") !== -1
                    ) {
                      return;
                    }
                    root.style.setProperty(name, normalized);
                    if (name === "--ui-color-background") {
                      safeBg = normalized;
                    }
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
                        resolved = safeBg && safeBg.indexOf("var(") === -1 ? safeBg : "";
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
                """.formatted(json, STORAGE_KEY);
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
