import { defineStore } from "pinia";
import { computed, ref } from "vue";

export type Appearance = "light" | "dark";

export const themePresets = ["default", "catppuccin"] as const;
export type ThemePreset = (typeof themePresets)[number];

const APPEARANCE_STORAGE_KEY = "halo:ui:appearance";
const THEME_PRESET_STORAGE_KEY = "halo:ui:theme-preset";
const DEFAULT_APPEARANCE: Appearance = "light";
const DEFAULT_THEME_PRESET: ThemePreset = "default";

function isAppearance(value: string | null): value is Appearance {
  return value === "light" || value === "dark";
}

function isThemePreset(value: string | null): value is ThemePreset {
  return value !== null && (themePresets as readonly string[]).includes(value);
}

function readStoredAppearance(): Appearance | null {
  try {
    const value = localStorage.getItem(APPEARANCE_STORAGE_KEY);
    return isAppearance(value) ? value : null;
  } catch {
    return null;
  }
}

function readInitialAppearance(): Appearance {
  const queryTheme = new URLSearchParams(window.location.search).get("theme");
  if (isAppearance(queryTheme)) {
    return queryTheme;
  }

  const storedAppearance = readStoredAppearance();
  if (storedAppearance) {
    return storedAppearance;
  }

  const documentTheme = document.documentElement.dataset.theme;
  if (documentTheme === "light" || documentTheme === "dark") {
    return documentTheme;
  }

  return DEFAULT_APPEARANCE;
}

function readStoredThemePreset(): ThemePreset {
  try {
    const value = localStorage.getItem(THEME_PRESET_STORAGE_KEY);
    return isThemePreset(value) ? value : DEFAULT_THEME_PRESET;
  } catch {
    return DEFAULT_THEME_PRESET;
  }
}

function applyTheme(appearance: Appearance, themePreset: ThemePreset) {
  document.documentElement.dataset.theme = appearance;
  document.documentElement.dataset.themePreset = themePreset;
}

function persistAppearance(appearance: Appearance) {
  try {
    localStorage.setItem(APPEARANCE_STORAGE_KEY, appearance);
  } catch {
    // Storage can be unavailable when access is blocked by the browser.
  }
}

function persistThemePreset(themePreset: ThemePreset) {
  try {
    localStorage.setItem(THEME_PRESET_STORAGE_KEY, themePreset);
  } catch {
    // Storage can be unavailable when access is blocked by the browser.
  }
}

export const useThemeStore = defineStore("theme", () => {
  const appearance = ref<Appearance>(readInitialAppearance());
  const themePreset = ref<ThemePreset>(readStoredThemePreset());
  const isDark = computed(() => appearance.value === "dark");

  applyTheme(appearance.value, themePreset.value);

  function setAppearance(value: Appearance) {
    appearance.value = value;
    applyTheme(appearance.value, themePreset.value);
    persistAppearance(value);
  }

  function toggleAppearance() {
    setAppearance(isDark.value ? "light" : "dark");
  }

  function setThemePreset(value: ThemePreset) {
    themePreset.value = value;
    applyTheme(appearance.value, themePreset.value);
    persistThemePreset(value);
  }

  return {
    appearance,
    isDark,
    themePreset,
    setAppearance,
    toggleAppearance,
    setThemePreset,
  };
});
