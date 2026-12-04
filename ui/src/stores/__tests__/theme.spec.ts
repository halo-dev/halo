import { createPinia, setActivePinia } from "pinia";
import { beforeEach, describe, expect, it } from "vite-plus/test";
import { useThemeStore } from "../theme";

describe("useThemeStore", () => {
  beforeEach(() => {
    localStorage.clear();
    delete document.documentElement.dataset.theme;
    setActivePinia(createPinia());
  });

  it("defaults to light mode", () => {
    const themeStore = useThemeStore();

    expect(themeStore.theme).toBe("light");
    expect(themeStore.isDark).toBe(false);
    expect(document.documentElement.dataset.theme).toBe("light");
  });

  it("restores a stored theme", () => {
    localStorage.setItem("halo:ui:theme", "dark");

    const themeStore = useThemeStore();

    expect(themeStore.theme).toBe("dark");
    expect(themeStore.isDark).toBe(true);
    expect(document.documentElement.dataset.theme).toBe("dark");
  });

  it("ignores an invalid stored theme", () => {
    localStorage.setItem("halo:ui:theme", "system");

    const themeStore = useThemeStore();

    expect(themeStore.theme).toBe("light");
    expect(document.documentElement.dataset.theme).toBe("light");
  });

  it("toggles and persists the theme", () => {
    const themeStore = useThemeStore();

    themeStore.toggleTheme();

    expect(themeStore.theme).toBe("dark");
    expect(document.documentElement.dataset.theme).toBe("dark");
    expect(localStorage.getItem("halo:ui:theme")).toBe("dark");

    themeStore.toggleTheme();

    expect(themeStore.theme).toBe("light");
    expect(document.documentElement.dataset.theme).toBe("light");
    expect(localStorage.getItem("halo:ui:theme")).toBe("light");
  });
});
