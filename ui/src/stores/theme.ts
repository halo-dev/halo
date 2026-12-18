import {
  ucApiClient,
  type Surface,
  type UIThemeBootstrap,
  type UIThemeDescriptor,
  type UIThemeSettings,
} from "@halo-dev/api-client";
import { defineStore } from "pinia";
import { computed, onScopeDispose, ref, shallowRef } from "vue";
import {
  applyThemeTokens,
  DEFAULT_UI_THEME,
  findTheme,
  getSurfaceSettings,
  getThemeVersion,
  isSafeToken,
  mergeThemeTokens,
  normalizeAppearanceMode,
  resolveThemeName,
  sanitizeThemeTokens,
  supportsAppearance,
  themeVersionSupportsAppearance,
  UI_THEME_STORAGE_KEY,
  type Appearance,
  type AppearanceMode,
  type UISurface,
  type UIThemePreference,
  type UIThemeTokenCache,
  type UIThemeTokenCacheEntry,
} from "@/utils/ui-theme";

declare global {
  interface Window {
    __HALO_UI_THEME__?: UIThemeBootstrap;
  }
}

interface StoredThemeState {
  appearance?: AppearanceMode;
  lightTheme?: string;
  darkTheme?: string;
  cache?: UIThemeTokenCache;
}

function prefersDark() {
  return (
    typeof window !== "undefined" &&
    !!window.matchMedia?.("(prefers-color-scheme: dark)").matches
  );
}

function suppressThemeTransitions(root: HTMLElement) {
  root.dataset.themeSwitching = "";
  requestAnimationFrame(() => {
    requestAnimationFrame(() => {
      delete root.dataset.themeSwitching;
    });
  });
}

function parseAppearanceMode(value: unknown): AppearanceMode | undefined {
  if (value === "auto" || value === "light" || value === "dark") {
    return value;
  }
  return undefined;
}

function parseThemeName(value: unknown): string | undefined {
  if (typeof value !== "string") {
    return undefined;
  }
  const trimmed = value.trim();
  return trimmed.length > 0 ? trimmed : undefined;
}

function parseCacheEntry(value: unknown): UIThemeTokenCacheEntry | undefined {
  if (!value || typeof value !== "object" || Array.isArray(value)) {
    return undefined;
  }
  const candidate = value as Record<string, unknown>;
  const name = parseThemeName(candidate.name);
  if (!name) {
    return undefined;
  }
  const version =
    typeof candidate.version === "string" && candidate.version.trim().length > 0
      ? candidate.version.trim()
      : undefined;
  return {
    name,
    version,
    tokens: sanitizeThemeTokens(candidate.tokens),
  };
}

function readStoredThemeState(): {
  preference: UIThemePreference;
  cache: UIThemeTokenCache;
} {
  if (typeof window === "undefined") {
    return { preference: {}, cache: {} };
  }
  try {
    const raw = window.localStorage.getItem(UI_THEME_STORAGE_KEY);
    if (!raw) {
      return { preference: {}, cache: {} };
    }
    const parsed = JSON.parse(raw) as unknown;
    if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) {
      return { preference: {}, cache: {} };
    }
    const record = parsed as Record<string, unknown>;
    const preference: UIThemePreference = {};
    const appearance = parseAppearanceMode(record.appearance);
    const lightTheme = parseThemeName(record.lightTheme);
    const darkTheme = parseThemeName(record.darkTheme);
    if (appearance) {
      preference.appearance = appearance;
    }
    if (lightTheme) {
      preference.lightTheme = lightTheme;
    }
    if (darkTheme) {
      preference.darkTheme = darkTheme;
    }

    const cache: UIThemeTokenCache = {};
    if (
      record.cache &&
      typeof record.cache === "object" &&
      !Array.isArray(record.cache)
    ) {
      const rawCache = record.cache as Record<string, unknown>;
      const lightEntry = parseCacheEntry(rawCache.light);
      const darkEntry = parseCacheEntry(rawCache.dark);
      if (lightEntry && lightEntry.name === preference.lightTheme) {
        cache.light = lightEntry;
      }
      if (darkEntry && darkEntry.name === preference.darkTheme) {
        cache.dark = darkEntry;
      }
    }

    return { preference, cache };
  } catch {
    return { preference: {}, cache: {} };
  }
}

function writeStoredThemeState(
  preference: UIThemePreference,
  cache: UIThemeTokenCache
) {
  if (typeof window === "undefined") {
    return;
  }
  const payload: StoredThemeState = {};
  if (preference.appearance) {
    payload.appearance = preference.appearance;
  }
  if (preference.lightTheme) {
    payload.lightTheme = preference.lightTheme;
  }
  if (preference.darkTheme) {
    payload.darkTheme = preference.darkTheme;
  }

  const nextCache: UIThemeTokenCache = {};
  if (preference.lightTheme && cache.light?.name === preference.lightTheme) {
    nextCache.light = cache.light;
  }
  if (preference.darkTheme && cache.dark?.name === preference.darkTheme) {
    nextCache.dark = cache.dark;
  }
  if (Object.keys(nextCache).length > 0) {
    payload.cache = nextCache;
  }

  try {
    if (
      !payload.appearance &&
      !payload.lightTheme &&
      !payload.darkTheme &&
      !payload.cache
    ) {
      window.localStorage.removeItem(UI_THEME_STORAGE_KEY);
    } else {
      window.localStorage.setItem(
        UI_THEME_STORAGE_KEY,
        JSON.stringify(payload)
      );
    }
  } catch (error) {
    console.warn("Failed to persist UI theme preference locally.", error);
  }
}

function cacheEntriesEqual(
  left: UIThemeTokenCacheEntry | undefined,
  right: UIThemeTokenCacheEntry | undefined
) {
  if (left === right) {
    return true;
  }
  if (!left || !right) {
    return false;
  }
  if (left.name !== right.name || left.version !== right.version) {
    return false;
  }
  const leftKeys = Object.keys(left.tokens);
  const rightKeys = Object.keys(right.tokens);
  if (leftKeys.length !== rightKeys.length) {
    return false;
  }
  return leftKeys.every((key) => left.tokens[key] === right.tokens[key]);
}

function fallbackBootstrap(surface: UISurface): UIThemeBootstrap {
  const fallbackSurface: Surface = {
    appearance: "light",
    lightTheme: DEFAULT_UI_THEME,
    darkTheme: DEFAULT_UI_THEME,
    allowUserAppearance: false,
    allowUserTheme: false,
  };
  return {
    surface,
    allowUserAppearance: false,
    allowUserTheme: false,
    appearance: "light",
    lightTheme: DEFAULT_UI_THEME,
    darkTheme: DEFAULT_UI_THEME,
    config: {
      console: { ...fallbackSurface },
      uc: { ...fallbackSurface },
    },
    themeVersions: {},
    tokens: { light: {}, dark: {} },
    themes: [],
  };
}

export const useThemeStore = defineStore("theme", () => {
  const bootstrap = shallowRef<UIThemeBootstrap>();
  const surface = ref<UISurface>("console");
  const preference = ref<UIThemePreference>({});
  const tokenCache = ref<UIThemeTokenCache>({});
  const systemDark = ref(prefersDark());
  const resolvedAppearance = ref<Appearance>(prefersDark() ? "dark" : "light");
  const activeThemeName = ref(DEFAULT_UI_THEME);
  const initialized = ref(false);
  const themes = ref<UIThemeDescriptor[]>([]);
  const themesLoaded = ref(false);
  const preview = ref<{
    tokens: Record<string, string>;
    appearance: Appearance;
    themeName?: string;
  }>();

  let mediaQuery: MediaQueryList | undefined;
  let mediaListener: ((event: MediaQueryListEvent) => void) | undefined;
  let storageListener: ((event: StorageEvent) => void) | undefined;
  let themesLoadPromise: Promise<void> | undefined;

  const selectableThemes = computed(() =>
    themes.value.filter((theme) => theme.userSelectable !== false)
  );
  function selectableThemesFor(appearance: Appearance) {
    return selectableThemes.value.filter((theme) =>
      supportsAppearance(theme, appearance)
    );
  }
  const config = computed<UIThemeSettings>(() => bootstrap.value?.config ?? {});
  const configSurface = computed<Surface>(
    () => getSurfaceSettings(config.value, surface.value) ?? {}
  );
  const allowUserAppearance = computed(() =>
    bootstrap.value ? bootstrap.value.allowUserAppearance !== false : false
  );
  const allowUserTheme = computed(() =>
    bootstrap.value ? bootstrap.value.allowUserTheme !== false : false
  );
  const appearanceIsForced = computed(() => !allowUserAppearance.value);
  const appearanceMode = computed<AppearanceMode>(() => {
    if (allowUserAppearance.value && preference.value.appearance) {
      return normalizeAppearanceMode(preference.value.appearance);
    }
    return normalizeAppearanceMode(configSurface.value.appearance);
  });
  const lightTheme = computed(() => resolveSurfaceTheme("lightTheme"));
  const darkTheme = computed(() => resolveSurfaceTheme("darkTheme"));
  const isDark = computed(() => resolvedAppearance.value === "dark");
  const activeTheme = computed(() => activeThemeName.value);
  const hasPreference = computed(() => {
    if (allowUserAppearance.value && preference.value.appearance) {
      return true;
    }
    return (
      allowUserTheme.value &&
      Boolean(preference.value.lightTheme || preference.value.darkTheme)
    );
  });

  function isPreferredThemeValid(appearance: Appearance, name: string) {
    if (themes.value.length > 0) {
      return Boolean(findTheme(themes.value, name, true, appearance));
    }
    const version = getThemeVersion(bootstrap.value?.themeVersions, name);
    if (!themeVersionSupportsAppearance(version, appearance)) {
      return false;
    }
    const defaultThemeName =
      appearance === "dark"
        ? bootstrap.value?.darkTheme
        : bootstrap.value?.lightTheme;
    if (name === defaultThemeName) {
      return true;
    }
    const cached = tokenCache.value[appearance];
    return Boolean(
      cached &&
      cached.name === name &&
      cached.version &&
      cached.version === version
    );
  }

  function resolveSurfaceTheme(kind: "lightTheme" | "darkTheme") {
    const appearance: Appearance = kind === "darkTheme" ? "dark" : "light";
    if (allowUserTheme.value) {
      const preferred = preference.value[kind];
      if (preferred && isPreferredThemeValid(appearance, preferred)) {
        return preferred;
      }
    }
    if (themes.value.length === 0) {
      return (
        (kind === "darkTheme"
          ? bootstrap.value?.darkTheme
          : bootstrap.value?.lightTheme) || DEFAULT_UI_THEME
      );
    }
    const configured = configSurface.value[kind];
    if (configured && findTheme(themes.value, configured, false, appearance)) {
      return configured;
    }
    return resolveThemeName(themes.value, [configured], appearance);
  }

  function resolveTokensFor(themeName: string, appearance: Appearance) {
    const cached = tokenCache.value[appearance];
    const descriptor = findTheme(themes.value, themeName);
    if (descriptor) {
      return mergeThemeTokens(descriptor, appearance);
    }
    const defaultThemeName =
      appearance === "dark"
        ? bootstrap.value?.darkTheme
        : bootstrap.value?.lightTheme;
    if (themeName === defaultThemeName) {
      return bootstrap.value?.tokens?.[appearance] ?? {};
    }
    const serverVersion = getThemeVersion(
      bootstrap.value?.themeVersions,
      themeName
    );
    if (
      cached?.name === themeName &&
      cached.version &&
      serverVersion &&
      cached.version === serverVersion &&
      themeVersionSupportsAppearance(serverVersion, appearance)
    ) {
      return cached.tokens;
    }
    return bootstrap.value?.tokens?.[appearance] ?? {};
  }

  function refreshTokenCacheFromThemes(options: { persist?: boolean } = {}) {
    const { persist = true } = options;
    if (themes.value.length === 0) {
      return;
    }
    let changed = false;
    const nextCache: UIThemeTokenCache = { ...tokenCache.value };
    for (const [kind, appearance] of [
      ["lightTheme", "light"],
      ["darkTheme", "dark"],
    ] as const) {
      const preferred = preference.value[kind];
      if (!preferred) {
        if (nextCache[appearance]) {
          delete nextCache[appearance];
          changed = true;
        }
        continue;
      }
      const descriptor = findTheme(themes.value, preferred, true, appearance);
      if (!descriptor) {
        if (nextCache[appearance]) {
          delete nextCache[appearance];
          changed = true;
        }
        continue;
      }
      const entry: UIThemeTokenCacheEntry = {
        name: preferred,
        version: getThemeVersion(bootstrap.value?.themeVersions, preferred),
        tokens: mergeThemeTokens(descriptor, appearance),
      };
      if (!cacheEntriesEqual(nextCache[appearance], entry)) {
        nextCache[appearance] = entry;
        changed = true;
      }
    }
    if (changed) {
      tokenCache.value = nextCache;
      if (persist) {
        writeStoredThemeState(preference.value, tokenCache.value);
      }
    }
  }

  function needsThemeCacheSync() {
    if (!allowUserTheme.value) {
      return false;
    }
    for (const [kind, appearance] of [
      ["lightTheme", "light"],
      ["darkTheme", "dark"],
    ] as const) {
      const preferred = preference.value[kind];
      if (!preferred) {
        continue;
      }
      const serverVersion = getThemeVersion(
        bootstrap.value?.themeVersions,
        preferred
      );
      if (!themeVersionSupportsAppearance(serverVersion, appearance)) {
        continue;
      }
      const defaultThemeName =
        appearance === "dark"
          ? bootstrap.value?.darkTheme
          : bootstrap.value?.lightTheme;
      if (preferred === defaultThemeName) {
        continue;
      }
      const cached = tokenCache.value[appearance];
      if (
        !cached ||
        cached.name !== preferred ||
        cached.version !== serverVersion
      ) {
        return true;
      }
    }
    return false;
  }

  async function syncStaleThemeCache(options: { persist?: boolean } = {}) {
    if (!needsThemeCacheSync()) {
      return;
    }
    try {
      await loadThemes(true, options);
    } catch (error) {
      console.warn("Failed to sync cached UI theme tokens.", error);
    }
  }

  function setupMediaListener() {
    if (mediaQuery || !window.matchMedia) {
      return;
    }
    mediaQuery = window.matchMedia("(prefers-color-scheme: dark)");
    mediaListener = (event) => {
      systemDark.value = event.matches;
      if (appearanceMode.value === "auto") {
        resolveAndApply();
      }
    };
    mediaQuery.addEventListener("change", mediaListener);
  }

  function setupStorageListener() {
    if (storageListener || typeof window === "undefined") {
      return;
    }
    storageListener = (event) => {
      if (event.key !== null && event.key !== UI_THEME_STORAGE_KEY) {
        return;
      }
      const stored = readStoredThemeState();
      preference.value = stored.preference;
      tokenCache.value = stored.cache;
      resolveAndApply();
      void syncStaleThemeCache({ persist: false });
    };
    window.addEventListener("storage", storageListener);
  }

  onScopeDispose(() => {
    if (mediaQuery && mediaListener) {
      mediaQuery.removeEventListener("change", mediaListener);
    }
    if (storageListener && typeof window !== "undefined") {
      window.removeEventListener("storage", storageListener);
    }
    mediaQuery = undefined;
    mediaListener = undefined;
    storageListener = undefined;
  });

  function resolveAndApply() {
    const previewValue = preview.value;
    const appearance: Appearance =
      previewValue?.appearance ??
      (appearanceMode.value === "auto"
        ? systemDark.value
          ? "dark"
          : "light"
        : appearanceMode.value);
    const themeName = previewValue
      ? (previewValue.themeName ?? "")
      : appearance === "dark"
        ? darkTheme.value
        : lightTheme.value;
    const tokens =
      previewValue?.tokens ?? resolveTokensFor(themeName, appearance);
    const root = document.documentElement;

    suppressThemeTransitions(root);
    applyThemeTokens(root, tokens);
    root.dataset.theme = appearance;
    if (themeName) {
      root.dataset.themePreset = themeName;
    } else {
      delete root.dataset.themePreset;
    }
    const activeName = previewValue
      ? (previewValue.themeName ?? activeThemeName.value)
      : themeName;
    root.dataset.uiTheme = activeName;
    root.style.colorScheme = appearance;

    document
      .querySelector('meta[name="color-scheme"]')
      ?.setAttribute("content", appearance);
    const computedBackground = document.body
      ? getComputedStyle(document.body).backgroundColor
      : "";
    const themeColor =
      computedBackground && computedBackground !== "rgba(0, 0, 0, 0)" // design-token-allow
        ? computedBackground
        : tokens["--ui-color-background"] &&
            isSafeToken(
              "--ui-color-background",
              tokens["--ui-color-background"]
            ) &&
            !tokens["--ui-color-background"].includes("var(")
          ? tokens["--ui-color-background"]
          : "";
    if (themeColor) {
      document
        .querySelector('meta[name="theme-color"]')
        ?.setAttribute("content", themeColor);
    }

    resolvedAppearance.value = appearance;
    activeThemeName.value = activeName;
  }

  function applyBootstrap(data: UIThemeBootstrap, requestedSurface: UISurface) {
    preview.value = undefined;
    surface.value =
      requestedSurface ??
      (data.surface === "uc" || data.surface === "console"
        ? data.surface
        : "console");
    bootstrap.value = data;
    themes.value = data.themes ?? [];
    themesLoaded.value = themes.value.length > 0;
    const stored = readStoredThemeState();
    preference.value = stored.preference;
    tokenCache.value = stored.cache;
    refreshTokenCacheFromThemes();
    resolveAndApply();
    void syncStaleThemeCache();
  }

  async function initialize(platform: UISurface) {
    if (initialized.value) {
      return;
    }
    surface.value = platform;

    const injected = window.__HALO_UI_THEME__;
    if (injected) {
      applyBootstrap(injected, platform);
    } else {
      try {
        const { data } = await ucApiClient.ui.theme.getUIThemeBootstrap(
          {
            surface: platform,
          },
          {
            mute: true,
          }
        );
        applyBootstrap(data, platform);
      } catch (error) {
        console.warn("Failed to load UI theme bootstrap.", error);
        applyBootstrap(fallbackBootstrap(platform), platform);
      }
    }

    setupMediaListener();
    setupStorageListener();
    initialized.value = true;
  }

  async function refresh() {
    const includeThemes =
      themesLoaded.value ||
      Boolean(preference.value.lightTheme || preference.value.darkTheme);
    const { data } = await ucApiClient.ui.theme.getUIThemeBootstrap({
      surface: surface.value,
      ...(includeThemes ? { includeThemes: true } : {}),
    });
    applyBootstrap(data, surface.value);
  }

  async function loadThemes(
    force = false,
    options: { persist?: boolean } = {}
  ) {
    if (!allowUserTheme.value || (themesLoaded.value && !force)) {
      return;
    }
    if (themesLoadPromise) {
      return themesLoadPromise;
    }
    themesLoadPromise = (async () => {
      const { data } = await ucApiClient.ui.theme.getUIThemeBootstrap(
        {
          surface: surface.value,
          includeThemes: true,
        },
        {
          mute: true,
        }
      );
      if (bootstrap.value) {
        bootstrap.value = {
          ...bootstrap.value,
          themeVersions: data.themeVersions ?? bootstrap.value.themeVersions,
          tokens: data.tokens ?? bootstrap.value.tokens,
          themes: data.themes ?? [],
        };
      }
      themes.value = data.themes ?? [];
      themesLoaded.value = true;
      refreshTokenCacheFromThemes(options);
      resolveAndApply();
    })().finally(() => {
      themesLoadPromise = undefined;
    });
    return themesLoadPromise;
  }

  function setAppearance(value: AppearanceMode) {
    if (!allowUserAppearance.value) {
      return;
    }
    clearPreview();
    preference.value = {
      ...preference.value,
      appearance: value,
    };
    writeStoredThemeState(preference.value, tokenCache.value);
    resolveAndApply();
  }

  function setAppearanceTheme(kind: "lightTheme" | "darkTheme", value: string) {
    const appearance: Appearance = kind === "darkTheme" ? "dark" : "light";
    const descriptor = findTheme(themes.value, value, true, appearance);
    if (!allowUserTheme.value || !descriptor) {
      return;
    }
    clearPreview();
    preference.value = {
      ...preference.value,
      [kind]: value,
    };
    tokenCache.value = {
      ...tokenCache.value,
      [appearance]: {
        name: value,
        version: getThemeVersion(bootstrap.value?.themeVersions, value),
        tokens: mergeThemeTokens(descriptor, appearance),
      },
    };
    writeStoredThemeState(preference.value, tokenCache.value);
    resolveAndApply();
  }

  function resetPreference() {
    if (
      !hasPreference.value ||
      (!allowUserAppearance.value && !allowUserTheme.value)
    ) {
      return;
    }
    clearPreview();
    const nextPreference: UIThemePreference = { ...preference.value };
    const nextCache: UIThemeTokenCache = { ...tokenCache.value };
    if (allowUserAppearance.value) {
      delete nextPreference.appearance;
    }
    if (allowUserTheme.value) {
      delete nextPreference.lightTheme;
      delete nextPreference.darkTheme;
      delete nextCache.light;
      delete nextCache.dark;
    }
    preference.value = nextPreference;
    tokenCache.value = nextCache;
    writeStoredThemeState(preference.value, tokenCache.value);
    resolveAndApply();
  }

  function previewTheme(options: {
    tokens: Record<string, string>;
    appearance: Appearance;
    themeName?: string;
  }) {
    preview.value = {
      ...options,
      tokens: { ...options.tokens },
    };
    resolveAndApply();
  }

  function appearanceTokens(appearance: Appearance) {
    const name = appearance === "dark" ? darkTheme.value : lightTheme.value;
    return resolveTokensFor(name, appearance);
  }

  async function applyConfig(nextConfig: UIThemeSettings) {
    if (!bootstrap.value) {
      return;
    }
    const previousLight = bootstrap.value.lightTheme;
    const previousDark = bootstrap.value.darkTheme;
    const nextSurface = getSurfaceSettings(nextConfig, surface.value) ?? {};
    const nextLight = nextSurface.lightTheme || previousLight;
    const nextDark = nextSurface.darkTheme || previousDark;
    const defaultThemeChanged =
      nextLight !== previousLight || nextDark !== previousDark;

    if (themes.value.length === 0 && defaultThemeChanged) {
      try {
        await refresh();
      } catch (error) {
        console.warn(
          "Failed to refresh UI theme tokens after config update.",
          error
        );
      }
      return;
    }

    bootstrap.value = {
      ...bootstrap.value,
      config: nextConfig,
      appearance: normalizeAppearanceMode(nextSurface.appearance),
      lightTheme: nextLight,
      darkTheme: nextDark,
      allowUserAppearance: nextSurface.allowUserAppearance !== false,
      allowUserTheme: nextSurface.allowUserTheme !== false,
    };
    resolveAndApply();
  }

  function clearPreview() {
    if (!preview.value) {
      return;
    }
    preview.value = undefined;
    resolveAndApply();
  }

  return {
    initialized,
    surface,
    appearance: resolvedAppearance,
    appearanceMode,
    appearanceIsForced,
    isDark,
    themes,
    themesLoaded,
    selectableThemes,
    selectableThemesFor,
    allowUserAppearance,
    allowUserTheme,
    config,
    configSurface,
    preference,
    hasPreference,
    lightTheme,
    darkTheme,
    activeTheme,
    applyConfig,
    initialize,
    refresh,
    loadThemes,
    setAppearance,
    setAppearanceTheme,
    resetPreference,
    preview,
    previewTheme,
    appearanceTokens,
    clearPreview,
  };
});
