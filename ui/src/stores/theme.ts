import {
  ucApiClient,
  type Surface,
  type UIThemeBootstrap,
  type UIThemeDescriptor,
  type UIThemeSettings,
} from "@halo-dev/api-client";
import { defineStore } from "pinia";
import { computed, ref, shallowRef, toRaw } from "vue";
import {
  applyThemeTokens,
  DEFAULT_UI_THEME,
  findTheme,
  getSurfaceSettings,
  mergeThemeTokens,
  normalizeAppearanceMode,
  resolveThemeName,
  supportsAppearance,
  type Appearance,
  type AppearanceMode,
  type UISurface,
} from "@/utils/ui-theme";

declare global {
  interface Window {
    __HALO_UI_THEME__?: UIThemeBootstrap;
  }
}

function prefersDark() {
  return (
    typeof window !== "undefined" &&
    !!window.matchMedia?.("(prefers-color-scheme: dark)").matches
  );
}

function cloneSettings(settings: UIThemeSettings): UIThemeSettings {
  return JSON.parse(JSON.stringify(toRaw(settings)));
}

function normalizeSettings(value: unknown): UIThemeSettings {
  if (!value || typeof value !== "object" || Array.isArray(value)) {
    return {};
  }
  return { ...(value as UIThemeSettings) };
}

function fallbackBootstrap(surface: UISurface): UIThemeBootstrap {
  const fallbackSurface: Surface = {
    appearance: "auto",
    lightTheme: DEFAULT_UI_THEME,
    darkTheme: DEFAULT_UI_THEME,
    allowUserAppearance: false,
    allowUserTheme: false,
  };
  return {
    surface,
    allowUserAppearance: false,
    allowUserTheme: false,
    appearance: "auto",
    lightTheme: DEFAULT_UI_THEME,
    darkTheme: DEFAULT_UI_THEME,
    config: {
      console: { ...fallbackSurface },
      uc: { ...fallbackSurface },
    },
    tokens: { light: {}, dark: {} },
    themes: [],
  };
}

export const useThemeStore = defineStore("theme", () => {
  const bootstrap = shallowRef<UIThemeBootstrap>();
  const surface = ref<UISurface>("console");
  const preference = ref<UIThemeSettings>({});
  const systemDark = ref(prefersDark());
  const resolvedAppearance = ref<Appearance>(prefersDark() ? "dark" : "light");
  const activeThemeName = ref(DEFAULT_UI_THEME);
  const initialized = ref(false);
  const isSaving = ref(false);
  const preview = ref<{
    tokens: Record<string, string>;
    appearance: Appearance;
    themeName?: string;
  }>();

  let mediaQuery: MediaQueryList | undefined;
  let persistTimer: ReturnType<typeof setTimeout> | undefined;
  let saveQueue: Promise<unknown> = Promise.resolve();

  const themes = computed<UIThemeDescriptor[]>(
    () => bootstrap.value?.themes ?? []
  );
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
  const preferenceSurface = computed<Surface | undefined>(() =>
    getSurfaceSettings(preference.value, surface.value)
  );
  const allowUserAppearance = computed(
    () => configSurface.value.allowUserAppearance !== false
  );
  const allowUserTheme = computed(
    () => configSurface.value.allowUserTheme !== false
  );
  const appearanceIsForced = computed(() => !allowUserAppearance.value);
  const appearanceMode = computed<AppearanceMode>(() => {
    if (allowUserAppearance.value && preferenceSurface.value?.appearance) {
      return normalizeAppearanceMode(preferenceSurface.value.appearance);
    }
    return normalizeAppearanceMode(configSurface.value.appearance);
  });
  const lightTheme = computed(() => resolveSurfaceTheme("lightTheme"));
  const darkTheme = computed(() => resolveSurfaceTheme("darkTheme"));
  const isDark = computed(() => resolvedAppearance.value === "dark");
  const activeTheme = computed(() => activeThemeName.value);
  const hasPreference = computed(
    () => Object.keys(preferenceSurface.value ?? {}).length > 0
  );

  function resolveSurfaceTheme(kind: "lightTheme" | "darkTheme") {
    const appearance = kind === "darkTheme" ? "dark" : "light";
    if (allowUserTheme.value) {
      const preferred = preferenceSurface.value?.[kind];
      if (preferred && findTheme(themes.value, preferred, true, appearance)) {
        return preferred;
      }
    }
    const configured = configSurface.value[kind];
    if (configured && findTheme(themes.value, configured, false, appearance)) {
      return configured;
    }
    return resolveThemeName(themes.value, [configured], appearance);
  }

  function setupMediaListener() {
    if (mediaQuery || !window.matchMedia) {
      return;
    }
    mediaQuery = window.matchMedia("(prefers-color-scheme: dark)");
    mediaQuery.addEventListener("change", (event) => {
      systemDark.value = event.matches;
      if (appearanceMode.value === "auto") {
        resolveAndApply();
      }
    });
  }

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
    const descriptor = findTheme(themes.value, themeName);
    const tokens =
      previewValue?.tokens ??
      (descriptor
        ? mergeThemeTokens(descriptor, appearance)
        : (bootstrap.value?.tokens?.[appearance] ?? {}));
    const root = document.documentElement;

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
    const themeColor =
      tokens["--ui-color-background"] ||
      getComputedStyle(root).getPropertyValue("--ui-color-background").trim();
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
    preference.value = cloneSettings(data.preference ?? {});
    resolveAndApply();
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
        const { data } = await ucApiClient.uiTheme.getUIThemeBootstrap({
          surface: platform,
        });
        applyBootstrap(data, platform);
      } catch (error) {
        console.warn("Failed to load UI theme bootstrap.", error);
        applyBootstrap(fallbackBootstrap(platform), platform);
      }
    }

    setupMediaListener();
    initialized.value = true;
  }

  async function refresh() {
    const { data } = await ucApiClient.uiTheme.getUIThemeBootstrap({
      surface: surface.value,
    });
    applyBootstrap(data, surface.value);
  }

  function updateSurfacePreference(patch: Partial<Surface>) {
    preference.value = {
      ...preference.value,
      [surface.value]: {
        ...preferenceSurface.value,
        ...patch,
      },
    };
    resolveAndApply();
    schedulePersist();
  }

  function setAppearance(value: AppearanceMode) {
    if (!allowUserAppearance.value) {
      return;
    }
    clearPreview();
    updateSurfacePreference({ appearance: value });
  }

  function setAppearanceTheme(kind: "lightTheme" | "darkTheme", value: string) {
    const appearance = kind === "darkTheme" ? "dark" : "light";
    if (
      !allowUserTheme.value ||
      !findTheme(themes.value, value, true, appearance)
    ) {
      return;
    }
    clearPreview();
    updateSurfacePreference({ [kind]: value });
  }

  function resetPreference() {
    if (!hasPreference.value) {
      return;
    }
    clearPreview();
    const next = cloneSettings(preference.value);
    delete next[surface.value];
    preference.value = next;
    resolveAndApply();
    schedulePersist();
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

  function clearPreview() {
    if (!preview.value) {
      return;
    }
    preview.value = undefined;
    resolveAndApply();
  }

  function schedulePersist() {
    if (persistTimer) {
      clearTimeout(persistTimer);
    }
    persistTimer = setTimeout(() => {
      persistTimer = undefined;
      void persist();
    }, 250);
  }

  function persist() {
    const currentSurface = surface.value;
    const currentSurfaceSettings = cloneSettings(preference.value)[
      currentSurface
    ];
    saveQueue = saveQueue
      .catch(() => undefined)
      .then(async () => {
        isSaving.value = true;
        try {
          const { data } = await ucApiClient.user.preference.getMyPreference({
            group: "ui",
          });
          const body = normalizeSettings(data);
          if (
            currentSurfaceSettings &&
            Object.keys(currentSurfaceSettings).length > 0
          ) {
            body[currentSurface] = currentSurfaceSettings;
          } else {
            delete body[currentSurface];
          }
          await ucApiClient.user.preference.updateMyPreference({
            group: "ui",
            body,
          });
        } catch (error) {
          console.warn("Failed to save UI theme preference.", error);
        } finally {
          isSaving.value = false;
        }
      });
    return saveQueue;
  }

  return {
    initialized,
    isSaving,
    surface,
    appearance: resolvedAppearance,
    appearanceMode,
    appearanceIsForced,
    isDark,
    themes,
    selectableThemes,
    selectableThemesFor,
    allowUserAppearance,
    allowUserTheme,
    config,
    configSurface,
    preference,
    preferenceSurface,
    hasPreference,
    lightTheme,
    darkTheme,
    activeTheme,
    initialize,
    refresh,
    setAppearance,
    setAppearanceTheme,
    resetPreference,
    previewTheme,
    clearPreview,
  };
});
