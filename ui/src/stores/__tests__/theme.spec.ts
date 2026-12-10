import { createPinia, setActivePinia } from "pinia";
import { beforeEach, describe, expect, it } from "vite-plus/test";
import { useThemeStore } from "../theme";

describe("useThemeStore", () => {
  beforeEach(() => {
    localStorage.clear();
    delete document.documentElement.dataset.theme;
    delete document.documentElement.dataset.themePreset;
    delete document.documentElement.dataset.themeSwitching;
    setActivePinia(createPinia());
  });

  it("defaults to light appearance and the default theme preset", () => {
    const themeStore = useThemeStore();

    expect(themeStore.appearance).toBe("light");
    expect(themeStore.isDark).toBe(false);
    expect(themeStore.themePreset).toBe("default");
    expect(document.documentElement.dataset.theme).toBe("light");
    expect(document.documentElement.dataset.themePreset).toBe("default");
  });

  it("restores a stored appearance and theme preset", () => {
    localStorage.setItem("halo:ui:appearance", "dark");
    localStorage.setItem("halo:ui:theme-preset", "catppuccin");

    const themeStore = useThemeStore();

    expect(themeStore.appearance).toBe("dark");
    expect(themeStore.isDark).toBe(true);
    expect(themeStore.themePreset).toBe("catppuccin");
    expect(document.documentElement.dataset.theme).toBe("dark");
    expect(document.documentElement.dataset.themePreset).toBe("catppuccin");
  });

  it("ignores an invalid stored appearance", () => {
    localStorage.setItem("halo:ui:appearance", "system");

    const themeStore = useThemeStore();

    expect(themeStore.appearance).toBe("light");
    expect(document.documentElement.dataset.theme).toBe("light");
  });

  it("ignores an invalid stored theme preset", () => {
    localStorage.setItem("halo:ui:theme-preset", "sepia");

    const themeStore = useThemeStore();

    expect(themeStore.themePreset).toBe("default");
    expect(document.documentElement.dataset.themePreset).toBe("default");
  });

  it("toggles and persists the appearance", () => {
    const themeStore = useThemeStore();

    themeStore.toggleAppearance();

    expect(themeStore.appearance).toBe("dark");
    expect(document.documentElement.dataset.theme).toBe("dark");
    expect(localStorage.getItem("halo:ui:appearance")).toBe("dark");

    themeStore.toggleAppearance();

    expect(themeStore.appearance).toBe("light");
    expect(document.documentElement.dataset.theme).toBe("light");
    expect(localStorage.getItem("halo:ui:appearance")).toBe("light");
  });

  it("sets and persists an explicit appearance", () => {
    const themeStore = useThemeStore();

    themeStore.setAppearance("dark");

    expect(themeStore.appearance).toBe("dark");
    expect(themeStore.isDark).toBe(true);
    expect(document.documentElement.dataset.theme).toBe("dark");
    expect(localStorage.getItem("halo:ui:appearance")).toBe("dark");

    themeStore.setAppearance("light");

    expect(themeStore.appearance).toBe("light");
    expect(document.documentElement.dataset.theme).toBe("light");
    expect(localStorage.getItem("halo:ui:appearance")).toBe("light");
  });

  it("switches and persists the theme preset", () => {
    const themeStore = useThemeStore();

    themeStore.setThemePreset("catppuccin");

    expect(themeStore.themePreset).toBe("catppuccin");
    expect(document.documentElement.dataset.themePreset).toBe("catppuccin");
    expect(localStorage.getItem("halo:ui:theme-preset")).toBe("catppuccin");

    themeStore.setThemePreset("default");

    expect(themeStore.themePreset).toBe("default");
    expect(document.documentElement.dataset.themePreset).toBe("default");
    expect(localStorage.getItem("halo:ui:theme-preset")).toBe("default");
  });

  it("keeps the theme preset when toggling the appearance", () => {
    const themeStore = useThemeStore();

    themeStore.setThemePreset("catppuccin");
    themeStore.toggleAppearance();

    expect(themeStore.appearance).toBe("dark");
    expect(themeStore.themePreset).toBe("catppuccin");
    expect(document.documentElement.dataset.theme).toBe("dark");
    expect(document.documentElement.dataset.themePreset).toBe("catppuccin");
    expect(localStorage.getItem("halo:ui:theme-preset")).toBe("catppuccin");
  });

  it("suppresses transitions until the theme change is painted", async () => {
    const themeStore = useThemeStore();

    themeStore.setAppearance("dark");

    expect(document.documentElement.dataset.themeSwitching).toBe("");

    await new Promise<void>((resolve) => {
      requestAnimationFrame(() => requestAnimationFrame(() => resolve()));
    });

    expect(document.documentElement.dataset.themeSwitching).toBeUndefined();
  });
});
