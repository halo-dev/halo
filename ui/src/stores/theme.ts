import { defineStore } from "pinia";
import { computed, ref } from "vue";

export type Theme = "light" | "dark";

const STORAGE_KEY = "halo:ui:theme";
const DEFAULT_THEME: Theme = "light";

function isTheme(value: string | null): value is Theme {
  return value === "light" || value === "dark";
}

function readStoredTheme(): Theme | null {
  try {
    const value = localStorage.getItem(STORAGE_KEY);
    return isTheme(value) ? value : null;
  } catch {
    return null;
  }
}

function readInitialTheme(): Theme {
  const queryTheme = new URLSearchParams(window.location.search).get("theme");
  if (isTheme(queryTheme)) {
    return queryTheme;
  }

  const storedTheme = readStoredTheme();
  if (storedTheme) {
    return storedTheme;
  }

  const documentTheme = document.documentElement.dataset.theme;
  if (documentTheme === "light" || documentTheme === "dark") {
    return documentTheme;
  }

  return DEFAULT_THEME;
}

function applyTheme(theme: Theme) {
  document.documentElement.dataset.theme = theme;
}

function persistTheme(theme: Theme) {
  try {
    localStorage.setItem(STORAGE_KEY, theme);
  } catch {
    // Storage can be unavailable when access is blocked by the browser.
  }
}

export const useThemeStore = defineStore("theme", () => {
  const theme = ref<Theme>(readInitialTheme());
  const isDark = computed(() => theme.value === "dark");

  applyTheme(theme.value);

  function toggleTheme() {
    theme.value = isDark.value ? "light" : "dark";
    applyTheme(theme.value);
    persistTheme(theme.value);
  }

  return { theme, isDark, toggleTheme };
});
