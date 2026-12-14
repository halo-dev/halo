import {
  ucApiClient,
  type Surface,
  type SurfacePreference,
  type UIThemeBootstrap,
  type UIThemeDescriptor,
  type UIThemePreference,
  type UIThemeSettings,
} from "@halo-dev/api-client";
import { Toast } from "@halo-dev/components";
import { defineStore } from "pinia";
import { computed, ref, shallowRef, toRaw } from "vue";
import { i18n } from "@/locales";
import {
  applyThemeTokens,
  DEFAULT_UI_THEME,
  findTheme,
  getSurfaceSettings,
  isSafeToken,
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

function cloneSettings(settings: UIThemePreference): UIThemePreference {
  return JSON.parse(JSON.stringify(toRaw(settings)));
}

function suppressThemeTransitions(root: HTMLElement) {
  root.dataset.themeSwitching = "";
  requestAnimationFrame(() => {
    requestAnimationFrame(() => {
      delete root.dataset.themeSwitching;
    });
  });
}

function normalizeSettings(value: unknown): UIThemePreference {
  if (!value || typeof value !== "object" || Array.isArray(value)) {
    return {};
  }
  return { ...(value as UIThemePreference) };
}

type SurfacePreferenceKey = keyof SurfacePreference;

const SURFACE_PREFERENCE_KEYS: SurfacePreferenceKey[] = [
  "appearance",
  "lightTheme",
  "darkTheme",
];

function surfacePreferenceDiff(
  previous: SurfacePreference | undefined,
  current: SurfacePreference | undefined
) {
  const set: Partial<SurfacePreference> = {};
  const remove: SurfacePreferenceKey[] = [];
  for (const key of SURFACE_PREFERENCE_KEYS) {
    const before = previous?.[key];
    const after = current?.[key];
    if (before === after) {
      continue;
    }
    if (after === undefined) {
      remove.push(key);
    } else {
      set[key] = after;
    }
  }
  return { set, remove };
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
    preference: {},
    tokens: { light: {}, dark: {} },
    themes: [],
  };
}

export const useThemeStore = defineStore("theme", () => {
  const bootstrap = shallowRef<UIThemeBootstrap>();
  const surface = ref<UISurface>("console");
  const preference = ref<UIThemePreference>({});
  const systemDark = ref(prefersDark());
  const resolvedAppearance = ref<Appearance>(prefersDark() ? "dark" : "light");
  const activeThemeName = ref(DEFAULT_UI_THEME);
  const initialized = ref(false);
  const isSaving = ref(false);
  const themes = ref<UIThemeDescriptor[]>([]);
  const themesLoaded = ref(false);
  const preview = ref<{
    tokens: Record<string, string>;
    appearance: Appearance;
    themeName?: string;
  }>();

  let mediaQuery: MediaQueryList | undefined;
  let saveQueue: Promise<unknown> = Promise.resolve();
  let pendingSaves = 0;
  let preferenceRevision = 0;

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
  const preferenceSurface = computed<SurfacePreference | undefined>(() =>
    getSurfaceSettings(preference.value, surface.value)
  );
  const allowUserAppearance = computed(() =>
    bootstrap.value ? bootstrap.value.allowUserAppearance !== false : false
  );
  const allowUserTheme = computed(() =>
    bootstrap.value ? bootstrap.value.allowUserTheme !== false : false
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
  const hasPreference = computed(() => {
    const values = preferenceSurface.value;
    if (!values) {
      return false;
    }
    if (allowUserAppearance.value && values.appearance) {
      return true;
    }
    return (
      allowUserTheme.value && Boolean(values.lightTheme || values.darkTheme)
    );
  });

  function resolveSurfaceTheme(kind: "lightTheme" | "darkTheme") {
    const appearance = kind === "darkTheme" ? "dark" : "light";
    if (themes.value.length === 0) {
      return (
        (kind === "darkTheme"
          ? bootstrap.value?.darkTheme
          : bootstrap.value?.lightTheme) || DEFAULT_UI_THEME
      );
    }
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
    initialized.value = true;
  }

  async function refresh() {
    const { data } = await ucApiClient.ui.theme.getUIThemeBootstrap({
      surface: surface.value,
    });
    applyBootstrap(data, surface.value);
  }

  async function loadThemes() {
    if (!allowUserTheme.value || themesLoaded.value) {
      return;
    }
    const { data } = await ucApiClient.ui.theme.getUIThemeBootstrap(
      {
        surface: surface.value,
        includeThemes: true,
      },
      {
        mute: true,
      }
    );
    themes.value = data.themes ?? [];
    themesLoaded.value = true;
  }

  function updateSurfacePreference(patch: Partial<SurfacePreference>) {
    const previous = cloneSettings(preference.value);
    const revision = ++preferenceRevision;
    preference.value = {
      ...preference.value,
      [surface.value]: {
        ...preferenceSurface.value,
        ...patch,
      },
    };
    resolveAndApply();
    void persist(previous, revision);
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
    if (
      !hasPreference.value ||
      (!allowUserAppearance.value && !allowUserTheme.value)
    ) {
      return;
    }
    clearPreview();
    const previous = cloneSettings(preference.value);
    const revision = ++preferenceRevision;
    const next = cloneSettings(preference.value);
    const nextSurface = { ...preferenceSurface.value };
    if (allowUserAppearance.value) {
      delete nextSurface.appearance;
    }
    if (allowUserTheme.value) {
      delete nextSurface.lightTheme;
      delete nextSurface.darkTheme;
    }
    if (Object.keys(nextSurface).length > 0) {
      next[surface.value] = nextSurface;
    } else {
      delete next[surface.value];
    }
    preference.value = next;
    resolveAndApply();
    void persist(previous, revision);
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
    return bootstrap.value?.tokens?.[appearance] ?? {};
  }

  function applyConfig(config: UIThemeSettings) {
    if (!bootstrap.value) {
      return;
    }
    const configSurface = getSurfaceSettings(config, surface.value) ?? {};
    bootstrap.value = {
      ...bootstrap.value,
      config,
      allowUserAppearance: configSurface.allowUserAppearance !== false,
      allowUserTheme: configSurface.allowUserTheme !== false,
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

  function persist(previous: UIThemePreference, revision: number) {
    const currentSurface = surface.value;
    const currentSurfaceSettings = cloneSettings(preference.value)[
      currentSurface
    ];
    const patch = surfacePreferenceDiff(
      getSurfaceSettings(previous, currentSurface),
      currentSurfaceSettings
    );
    pendingSaves += 1;
    isSaving.value = true;
    const task = saveQueue
      .catch(() => undefined)
      .then(async () => {
        try {
          const { data } = await ucApiClient.user.preference.getMyPreference({
            group: "ui",
          });
          const body = normalizeSettings(data);
          const nextSurface = {
            ...(body[currentSurface] ?? {}),
          };
          for (const key of patch.remove) {
            delete nextSurface[key];
          }
          Object.assign(nextSurface, patch.set);
          if (Object.keys(nextSurface).length > 0) {
            body[currentSurface] = nextSurface;
          } else {
            delete body[currentSurface];
          }
          await ucApiClient.user.preference.updateMyPreference({
            group: "ui",
            body,
          });
        } catch (error) {
          console.warn("Failed to save UI theme preference.", error);
          if (preferenceRevision === revision) {
            preference.value = previous;
            resolveAndApply();
          }
          Toast.error(i18n.global.t("core.common.toast.save_failed_and_retry"));
        }
      });
    saveQueue = task.finally(() => {
      pendingSaves -= 1;
      isSaving.value = pendingSaves > 0;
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
    themesLoaded,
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
