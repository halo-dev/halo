import type {
  Surface,
  UIThemeBootstrap,
  UIThemeDescriptor,
} from "@halo-dev/api-client";
import { flushPromises } from "@vue/test-utils";
import { createPinia, setActivePinia } from "pinia";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
import { UI_THEME_STORAGE_KEY } from "@/utils/ui-theme";
import { useThemeStore } from "../theme";

const apiMocks = vi.hoisted(() => ({
  getUIThemeBootstrap: vi.fn(),
}));

vi.mock("@halo-dev/api-client", () => ({
  ucApiClient: {
    ui: {
      theme: {
        getUIThemeBootstrap: apiMocks.getUIThemeBootstrap,
      },
    },
  },
}));

const mediaQuery = {
  matches: false,
  addEventListener: vi.fn(),
  removeEventListener: vi.fn(),
};

function surface(overrides: Partial<Surface> = {}): Surface {
  return {
    appearance: "auto",
    lightTheme: "default",
    darkTheme: "catppuccin",
    allowUserAppearance: true,
    allowUserTheme: true,
    ...overrides,
  };
}

function descriptor(
  name: string,
  overrides: Partial<UIThemeDescriptor> = {}
): UIThemeDescriptor {
  return {
    name,
    displayName: name,
    builtin: false,
    userSelectable: true,
    appearance: "both",
    tokens: {
      shared: { "--ui-radius": "6px" },
      light: { "--ui-color-background": `${name}-light` },
      dark: { "--ui-color-background": `${name}-dark` },
    },
    ...overrides,
  };
}

function defaultThemeVersions(
  themes: UIThemeDescriptor[]
): Record<string, string> {
  const versions: Record<string, string> = {};
  for (const theme of themes) {
    if (theme.name && theme.userSelectable !== false) {
      const appearance = theme.appearance ?? "both";
      versions[theme.name] = `${appearance}:${theme.name}-v1`;
    }
  }
  return versions;
}

function bootstrap(
  overrides: Partial<UIThemeBootstrap> = {}
): UIThemeBootstrap {
  const defaultThemes = [
    descriptor("default", { builtin: true }),
    descriptor("catppuccin", { builtin: true }),
  ];
  const themes = overrides.themes ?? defaultThemes;
  return {
    surface: "console",
    allowUserAppearance: true,
    allowUserTheme: true,
    appearance: "auto",
    lightTheme: "default",
    darkTheme: "catppuccin",
    tokens: {
      light: { "--ui-color-background": "default-light" },
      dark: { "--ui-color-background": "catppuccin-dark" },
    },
    config: {
      console: surface(),
      uc: surface(),
    },
    themeVersions:
      overrides.themeVersions ??
      defaultThemeVersions(themes.length > 0 ? themes : defaultThemes),
    themes,
    ...overrides,
  };
}

function writeStoredPreference(value: Record<string, unknown>) {
  window.localStorage.setItem(UI_THEME_STORAGE_KEY, JSON.stringify(value));
}

function readStoredPreference() {
  const raw = window.localStorage.getItem(UI_THEME_STORAGE_KEY);
  return raw ? JSON.parse(raw) : null;
}

async function initialize(
  data = bootstrap(),
  platform: "console" | "uc" = "console"
) {
  window.__HALO_UI_THEME__ = data;
  const store = useThemeStore();
  await store.initialize(platform);
  return store;
}

function resetPinia() {
  if (activePinia) {
    useThemeStore(activePinia).$dispose();
  }
  activePinia = createPinia();
  setActivePinia(activePinia);
}

let activePinia: ReturnType<typeof createPinia> | undefined;

beforeEach(() => {
  mediaQuery.matches = false;
  mediaQuery.addEventListener.mockClear();
  mediaQuery.removeEventListener.mockClear();
  Object.defineProperty(window, "matchMedia", {
    configurable: true,
    writable: true,
    value: vi.fn(() => mediaQuery),
  });

  window.localStorage.clear();
  document.documentElement.removeAttribute("style");
  delete document.documentElement.dataset.theme;
  delete document.documentElement.dataset.themePreset;
  delete document.documentElement.dataset.themeSwitching;
  delete document.documentElement.dataset.uiTheme;
  delete window.__HALO_UI_THEME__;

  apiMocks.getUIThemeBootstrap.mockReset();
  activePinia = createPinia();
  setActivePinia(activePinia);
});

afterEach(() => {
  if (activePinia) {
    useThemeStore(activePinia).$dispose();
    activePinia = undefined;
  }
  window.localStorage.clear();
  vi.useRealTimers();
  delete window.__HALO_UI_THEME__;
});

describe("useThemeStore", () => {
  it("uses the server-injected bootstrap without another request", async () => {
    const store = await initialize();

    expect(apiMocks.getUIThemeBootstrap).not.toHaveBeenCalled();
    expect(store.appearanceMode).toBe("auto");
    expect(store.lightTheme).toBe("default");
    expect(store.darkTheme).toBe("catppuccin");
    expect(document.documentElement.dataset.theme).toBe("light");
    expect(document.documentElement.dataset.themePreset).toBe("default");
    expect(
      document.documentElement.style.getPropertyValue("--ui-color-background")
    ).toBe("default-light");
  });

  it("loads the bootstrap from the API when the page was not injected", async () => {
    const data = bootstrap({ surface: "uc" });
    apiMocks.getUIThemeBootstrap.mockResolvedValue({ data });

    const store = useThemeStore();
    await store.initialize("uc");

    expect(apiMocks.getUIThemeBootstrap).toHaveBeenCalledWith(
      {
        surface: "uc",
      },
      {
        mute: true,
      }
    );
    expect(store.surface).toBe("uc");
    expect(document.documentElement.dataset.themePreset).toBe("default");
  });

  it("falls back to the light appearance when the bootstrap request fails", async () => {
    mediaQuery.matches = true;
    apiMocks.getUIThemeBootstrap.mockRejectedValueOnce(
      new Error("unavailable")
    );
    const warn = vi.spyOn(console, "warn").mockImplementation(() => {});

    const store = useThemeStore();
    await store.initialize("console");

    expect(store.appearanceMode).toBe("light");
    expect(document.documentElement.dataset.theme).toBe("light");
    warn.mockRestore();
  });

  it("loads the selectable themes on demand", async () => {
    const store = await initialize(bootstrap({ themes: [] }));
    const themes = [
      descriptor("default", { builtin: true }),
      descriptor("catppuccin", { builtin: true }),
      descriptor("private", { userSelectable: false }),
    ];
    apiMocks.getUIThemeBootstrap.mockResolvedValue({
      data: bootstrap({ themes }),
    });

    expect(store.lightTheme).toBe("default");
    expect(store.themes).toHaveLength(0);

    await store.loadThemes();

    expect(apiMocks.getUIThemeBootstrap).toHaveBeenCalledWith(
      {
        surface: "console",
        includeThemes: true,
      },
      {
        mute: true,
      }
    );
    expect(store.themes).toHaveLength(3);
    expect(store.selectableThemes.map((theme) => theme.name)).toEqual([
      "default",
      "catppuccin",
    ]);
  });

  it("resolves the light and dark theme from the system appearance", async () => {
    mediaQuery.matches = true;
    const store = await initialize();

    expect(store.appearance).toBe("dark");
    expect(store.activeTheme).toBe("catppuccin");
    expect(document.documentElement.dataset.theme).toBe("dark");
    expect(document.documentElement.dataset.themePreset).toBe("catppuccin");
    expect(
      document.documentElement.style.getPropertyValue("--ui-color-background")
    ).toBe("catppuccin-dark");

    const listener = mediaQuery.addEventListener.mock.calls[0]?.[1] as (
      event: MediaQueryListEvent
    ) => void;
    mediaQuery.matches = false;
    listener({ matches: false } as MediaQueryListEvent);
    await flushPromises();

    expect(store.appearance).toBe("light");
    expect(store.activeTheme).toBe("default");
    expect(document.documentElement.dataset.theme).toBe("light");
    expect(
      document.documentElement.style.getPropertyValue("--ui-color-background")
    ).toBe("default-light");
  });

  it("keeps a fixed appearance while still allowing user themes", async () => {
    writeStoredPreference({
      appearance: "light",
      lightTheme: "default",
      darkTheme: "catppuccin",
    });
    const store = await initialize(
      bootstrap({
        allowUserAppearance: false,
        appearance: "dark",
        config: {
          console: surface({
            appearance: "dark",
            allowUserAppearance: false,
          }),
          uc: surface(),
        },
      })
    );

    expect(store.appearanceIsForced).toBe(true);
    expect(store.appearanceMode).toBe("dark");
    expect(store.appearance).toBe("dark");
    expect(store.darkTheme).toBe("catppuccin");
    expect(store.activeTheme).toBe("catppuccin");
    expect(document.documentElement.dataset.theme).toBe("dark");

    store.setAppearance("light");
    expect(store.appearanceMode).toBe("dark");
  });

  it("ignores a user theme preference when theme switching is disabled", async () => {
    writeStoredPreference({
      appearance: "dark",
      lightTheme: "catppuccin",
      darkTheme: "catppuccin",
    });
    const store = await initialize(
      bootstrap({
        allowUserTheme: false,
        config: {
          console: surface({
            allowUserTheme: false,
            lightTheme: "default",
            darkTheme: "default",
          }),
          uc: surface(),
        },
      })
    );

    expect(store.allowUserTheme).toBe(false);
    expect(store.appearanceMode).toBe("dark");
    expect(store.lightTheme).toBe("default");
    expect(store.darkTheme).toBe("default");
    expect(store.activeTheme).toBe("default");

    store.setAppearanceTheme("darkTheme", "catppuccin");
    expect(store.darkTheme).toBe("default");
  });

  it("honors the effective permissions returned by the server", async () => {
    const store = await initialize(
      bootstrap({
        allowUserAppearance: false,
        allowUserTheme: false,
        config: {
          console: surface(),
          uc: surface(),
        },
      })
    );

    expect(store.allowUserAppearance).toBe(false);
    expect(store.allowUserTheme).toBe(false);
    expect(store.appearanceIsForced).toBe(true);
  });

  it("ignores a preferred theme that users cannot select", async () => {
    writeStoredPreference({ lightTheme: "private" });
    const store = await initialize(
      bootstrap({
        config: {
          console: surface({ lightTheme: "default" }),
          uc: surface(),
        },
        themes: [
          descriptor("default", { builtin: true }),
          descriptor("private", { userSelectable: false }),
        ],
      })
    );

    expect(store.lightTheme).toBe("default");
    expect(store.activeTheme).toBe("default");
  });

  it("only offers themes that support the requested appearance", async () => {
    const store = await initialize(
      bootstrap({
        config: {
          console: surface({ lightTheme: "default", darkTheme: "default" }),
          uc: surface(),
        },
        themes: [
          descriptor("default", { builtin: true }),
          descriptor("light-only", { appearance: "light" }),
          descriptor("dark-only", { appearance: "dark" }),
        ],
      })
    );

    expect(
      store.selectableThemesFor("light").map((theme) => theme.name)
    ).toEqual(["default", "light-only"]);
    expect(
      store.selectableThemesFor("dark").map((theme) => theme.name)
    ).toEqual(["default", "dark-only"]);

    store.setAppearanceTheme("lightTheme", "dark-only");
    expect(store.lightTheme).toBe("default");

    store.setAppearanceTheme("lightTheme", "light-only");
    expect(store.lightTheme).toBe("light-only");
  });

  it("falls back when a preferred theme does not support the appearance", async () => {
    writeStoredPreference({ lightTheme: "dark-only" });
    const store = await initialize(
      bootstrap({
        config: {
          console: surface({ lightTheme: "default", darkTheme: "default" }),
          uc: surface(),
        },
        themes: [
          descriptor("default", { builtin: true }),
          descriptor("dark-only", { appearance: "dark" }),
        ],
      })
    );

    expect(store.lightTheme).toBe("default");
  });

  it("previews a theme and restores the applied tokens afterwards", async () => {
    const store = await initialize();

    store.previewTheme({
      appearance: "light",
      themeName: "catppuccin",
      tokens: {
        "--ui-color-background": "preview-light",
        "--ui-custom-token": "preview-value",
      },
    });

    expect(store.appearance).toBe("light");
    expect(store.activeTheme).toBe("catppuccin");
    expect(document.documentElement.dataset.themePreset).toBe("catppuccin");
    expect(
      document.documentElement.style.getPropertyValue("--ui-color-background")
    ).toBe("preview-light");
    expect(
      document.documentElement.style.getPropertyValue("--ui-custom-token")
    ).toBe("preview-value");

    store.clearPreview();

    expect(store.activeTheme).toBe("default");
    expect(document.documentElement.dataset.themePreset).toBe("default");
    expect(
      document.documentElement.style.getPropertyValue("--ui-color-background")
    ).toBe("default-light");
    expect(
      document.documentElement.style.getPropertyValue("--ui-custom-token")
    ).toBe("");
  });

  it("persists appearance and theme preferences locally with token cache", async () => {
    const store = await initialize();

    store.setAppearance("dark");
    store.setAppearanceTheme("lightTheme", "catppuccin");

    expect(store.appearanceMode).toBe("dark");
    expect(store.lightTheme).toBe("catppuccin");
    expect(readStoredPreference()).toEqual({
      appearance: "dark",
      lightTheme: "catppuccin",
      cache: {
        light: {
          name: "catppuccin",
          version: "both:catppuccin-v1",
          tokens: {
            "--ui-radius": "6px",
            "--ui-color-background": "catppuccin-light",
          },
        },
      },
    });
  });

  it("shares the unified local preference across console and uc while respecting surface policies", async () => {
    const consoleStore = await initialize(
      bootstrap({
        surface: "console",
        config: {
          console: surface({ appearance: "light", lightTheme: "default" }),
          uc: surface({
            appearance: "light",
            lightTheme: "default",
            allowUserAppearance: true,
            allowUserTheme: false,
          }),
        },
      }),
      "console"
    );

    consoleStore.setAppearance("dark");
    consoleStore.setAppearanceTheme("darkTheme", "default");

    // Simulate navigating to /uc in a fresh Pinia store
    resetPinia();

    const ucStore = await initialize(
      bootstrap({
        surface: "uc",
        allowUserAppearance: true,
        allowUserTheme: false,
        appearance: "light",
        lightTheme: "default",
        darkTheme: "catppuccin",
        config: {
          console: surface({ appearance: "light", lightTheme: "default" }),
          uc: surface({
            appearance: "light",
            lightTheme: "default",
            darkTheme: "catppuccin",
            allowUserAppearance: true,
            allowUserTheme: false,
          }),
        },
      }),
      "uc"
    );

    // Appearance carries over from console -> uc
    expect(ucStore.appearanceMode).toBe("dark");
    expect(ucStore.appearance).toBe("dark");
    // Theme respects uc's allowUserTheme = false policy
    expect(ucStore.darkTheme).toBe("catppuccin");
  });

  it("uses cached tokens without extra fetch when version matches and refreshes when stale", async () => {
    writeStoredPreference({
      appearance: "light",
      lightTheme: "catppuccin",
      cache: {
        light: {
          name: "catppuccin",
          version: "both:catppuccin-v1",
          tokens: {
            "--ui-color-background": "catppuccin-cached-light",
          },
        },
      },
    });

    const store = await initialize(
      bootstrap({
        themes: [],
        themeVersions: {
          default: "both:default-v1",
          catppuccin: "both:catppuccin-v1",
        },
      })
    );

    expect(apiMocks.getUIThemeBootstrap).not.toHaveBeenCalled();
    expect(store.lightTheme).toBe("catppuccin");
    expect(
      document.documentElement.style.getPropertyValue("--ui-color-background")
    ).toBe("catppuccin-cached-light");

    // Now simulate server theme version change on next load
    resetPinia();

    const updatedCatppuccin = descriptor("catppuccin", {
      builtin: true,
      tokens: {
        shared: {},
        light: { "--ui-color-background": "catppuccin-v2-light" },
        dark: { "--ui-color-background": "catppuccin-v2-dark" },
      },
    });
    apiMocks.getUIThemeBootstrap.mockResolvedValueOnce({
      data: bootstrap({
        themes: [descriptor("default", { builtin: true }), updatedCatppuccin],
        themeVersions: {
          default: "both:default-v1",
          catppuccin: "both:catppuccin-v2",
        },
      }),
    });

    const refreshedStore = await initialize(
      bootstrap({
        themes: [],
        themeVersions: {
          default: "both:default-v1",
          catppuccin: "both:catppuccin-v2",
        },
      })
    );
    await flushPromises();

    expect(apiMocks.getUIThemeBootstrap).toHaveBeenCalledWith(
      {
        surface: "console",
        includeThemes: true,
      },
      {
        mute: true,
      }
    );
    expect(refreshedStore.lightTheme).toBe("catppuccin");
    expect(
      document.documentElement.style.getPropertyValue("--ui-color-background")
    ).toBe("catppuccin-v2-light");
    expect(readStoredPreference().cache.light.version).toBe(
      "both:catppuccin-v2"
    );
  });

  it("does not apply stale cached tokens before refreshing themes", async () => {
    writeStoredPreference({
      appearance: "light",
      lightTheme: "catppuccin",
      cache: {
        light: {
          name: "catppuccin",
          version: "both:catppuccin-v1",
          tokens: {
            "--ui-color-background": "catppuccin-stale-v1",
          },
        },
      },
    });

    let resolveBootstrap!: (value: { data: UIThemeBootstrap }) => void;
    apiMocks.getUIThemeBootstrap.mockImplementationOnce(
      () =>
        new Promise<{ data: UIThemeBootstrap }>((resolve) => {
          resolveBootstrap = resolve;
        })
    );

    const store = await initialize(
      bootstrap({
        themes: [],
        themeVersions: {
          default: "both:default-v1",
          catppuccin: "both:catppuccin-v2",
        },
      })
    );

    expect(store.lightTheme).toBe("default");
    expect(document.documentElement.dataset.themePreset).toBe("default");
    expect(
      document.documentElement.style.getPropertyValue("--ui-color-background")
    ).toBe("default-light");

    resolveBootstrap({
      data: bootstrap({
        themes: [
          descriptor("default", { builtin: true }),
          descriptor("catppuccin", {
            builtin: true,
            tokens: {
              shared: {},
              light: { "--ui-color-background": "catppuccin-v2-light" },
              dark: { "--ui-color-background": "catppuccin-v2-dark" },
            },
          }),
        ],
        themeVersions: {
          default: "both:default-v1",
          catppuccin: "both:catppuccin-v2",
        },
      }),
    });
    await flushPromises();

    expect(store.lightTheme).toBe("catppuccin");
    expect(document.documentElement.dataset.themePreset).toBe("catppuccin");
    expect(
      document.documentElement.style.getPropertyValue("--ui-color-background")
    ).toBe("catppuccin-v2-light");
    expect(readStoredPreference().cache.light.version).toBe(
      "both:catppuccin-v2"
    );
  });

  it("does not apply unversioned cached tokens before refreshing themes", async () => {
    writeStoredPreference({
      appearance: "light",
      lightTheme: "catppuccin",
      cache: {
        light: {
          name: "catppuccin",
          tokens: {
            "--ui-color-background": "catppuccin-unversioned",
          },
        },
      },
    });

    let resolveBootstrap!: (value: { data: UIThemeBootstrap }) => void;
    apiMocks.getUIThemeBootstrap.mockImplementationOnce(
      () =>
        new Promise<{ data: UIThemeBootstrap }>((resolve) => {
          resolveBootstrap = resolve;
        })
    );

    const store = await initialize(
      bootstrap({
        themes: [],
        themeVersions: {
          default: "both:default-v1",
          catppuccin: "both:catppuccin-v1",
        },
      })
    );

    expect(store.lightTheme).toBe("default");
    expect(document.documentElement.dataset.themePreset).toBe("default");
    expect(
      document.documentElement.style.getPropertyValue("--ui-color-background")
    ).toBe("default-light");

    resolveBootstrap({
      data: bootstrap({
        themes: [
          descriptor("default", { builtin: true }),
          descriptor("catppuccin", {
            builtin: true,
            tokens: {
              shared: {},
              light: { "--ui-color-background": "catppuccin-v1-light" },
              dark: { "--ui-color-background": "catppuccin-v1-dark" },
            },
          }),
        ],
        themeVersions: {
          default: "both:default-v1",
          catppuccin: "both:catppuccin-v1",
        },
      }),
    });
    await flushPromises();

    expect(
      document.documentElement.style.getPropertyValue("--ui-color-background")
    ).toBe("catppuccin-v1-light");
  });

  it("uses server default tokens instead of a stale default-theme cache", async () => {
    writeStoredPreference({
      appearance: "light",
      lightTheme: "default",
      cache: {
        light: {
          name: "default",
          version: "both:default-v0",
          tokens: {
            "--ui-color-background": "default-stale",
          },
        },
      },
    });

    const store = await initialize(
      bootstrap({
        themes: [],
        themeVersions: {
          default: "both:default-v1",
          catppuccin: "both:catppuccin-v1",
        },
      })
    );

    expect(store.lightTheme).toBe("default");
    expect(apiMocks.getUIThemeBootstrap).not.toHaveBeenCalled();
    expect(document.documentElement.dataset.themePreset).toBe("default");
    expect(
      document.documentElement.style.getPropertyValue("--ui-color-background")
    ).toBe("default-light");
  });

  it("uses descriptor tokens when a storage event brings a stale cache", async () => {
    const store = await initialize(
      bootstrap({
        themeVersions: {
          default: "both:default-v1",
          catppuccin: "both:catppuccin-v2",
        },
      })
    );

    apiMocks.getUIThemeBootstrap.mockReturnValueOnce(
      new Promise<{ data: UIThemeBootstrap }>(() => {})
    );

    writeStoredPreference({
      appearance: "light",
      lightTheme: "catppuccin",
      cache: {
        light: {
          name: "catppuccin",
          version: "both:catppuccin-v1",
          tokens: {
            "--ui-color-background": "catppuccin-stale-v1",
          },
        },
      },
    });

    window.dispatchEvent(
      new StorageEvent("storage", {
        key: UI_THEME_STORAGE_KEY,
        newValue: window.localStorage.getItem(UI_THEME_STORAGE_KEY),
      })
    );

    expect(store.lightTheme).toBe("catppuccin");
    expect(document.documentElement.dataset.themePreset).toBe("catppuccin");
    expect(
      document.documentElement.style.getPropertyValue("--ui-color-background")
    ).toBe("catppuccin-light");
  });

  it("syncs preference changes from other tabs via storage events", async () => {
    const store = await initialize(
      bootstrap({
        themes: [],
        themeVersions: {
          default: "both:default-v1",
          catppuccin: "both:catppuccin-v1",
        },
      })
    );

    expect(store.appearanceMode).toBe("auto");

    writeStoredPreference({
      appearance: "dark",
      darkTheme: "default",
      cache: {
        dark: {
          name: "default",
          version: "both:default-v1",
          tokens: {
            "--ui-color-background": "default-dark-from-tab",
          },
        },
      },
    });

    window.dispatchEvent(
      new StorageEvent("storage", {
        key: UI_THEME_STORAGE_KEY,
        newValue: window.localStorage.getItem(UI_THEME_STORAGE_KEY),
      })
    );
    await flushPromises();

    expect(store.appearanceMode).toBe("dark");
    expect(store.darkTheme).toBe("default");
    expect(
      document.documentElement.style.getPropertyValue("--ui-color-background")
    ).toBe("default-dark-from-tab");
  });

  it("does not write back to localStorage on storage events when tabs hold different theme snapshots", async () => {
    const store = await initialize(
      bootstrap({
        themes: [
          descriptor("default", { builtin: true }),
          descriptor("catppuccin", {
            builtin: true,
            tokens: {
              shared: {},
              light: { "--ui-color-background": "catppuccin-v1-light" },
              dark: { "--ui-color-background": "catppuccin-v1-dark" },
            },
          }),
        ],
        themeVersions: {
          default: "both:default-v1",
          catppuccin: "both:catppuccin-v1",
        },
      })
    );

    const updatedCatppuccin = descriptor("catppuccin", {
      builtin: true,
      tokens: {
        shared: {},
        light: { "--ui-color-background": "catppuccin-v2-light" },
        dark: { "--ui-color-background": "catppuccin-v2-dark" },
      },
    });
    apiMocks.getUIThemeBootstrap.mockResolvedValueOnce({
      data: bootstrap({
        themes: [descriptor("default", { builtin: true }), updatedCatppuccin],
        themeVersions: {
          default: "both:default-v1",
          catppuccin: "both:catppuccin-v2",
        },
      }),
    });

    writeStoredPreference({
      appearance: "light",
      lightTheme: "catppuccin",
      cache: {
        light: {
          name: "catppuccin",
          version: "both:catppuccin-v2",
          tokens: {
            "--ui-color-background": "catppuccin-v2-light",
          },
        },
      },
    });

    const setItemSpy = vi.spyOn(Storage.prototype, "setItem");
    const removeItemSpy = vi.spyOn(Storage.prototype, "removeItem");

    window.dispatchEvent(
      new StorageEvent("storage", {
        key: UI_THEME_STORAGE_KEY,
        newValue: window.localStorage.getItem(UI_THEME_STORAGE_KEY),
      })
    );
    await flushPromises();

    expect(setItemSpy).not.toHaveBeenCalled();
    expect(removeItemSpy).not.toHaveBeenCalled();
    expect(store.lightTheme).toBe("catppuccin");
    expect(
      document.documentElement.style.getPropertyValue("--ui-color-background")
    ).toBe("catppuccin-v2-light");

    setItemSpy.mockRestore();
    removeItemSpy.mockRestore();
  });

  it("ignores prototype property names stored as preferred themes without throwing", async () => {
    writeStoredPreference({
      appearance: "light",
      lightTheme: "constructor",
      darkTheme: "toString",
    });

    const store = await initialize(
      bootstrap({
        themes: [],
        themeVersions: {
          default: "both:default-v1",
          catppuccin: "both:catppuccin-v1",
        },
      })
    );

    expect(store.lightTheme).toBe("default");
    expect(store.darkTheme).toBe("catppuccin");
    expect(document.documentElement.dataset.themePreset).toBe("default");
    expect(
      document.documentElement.style.getPropertyValue("--ui-color-background")
    ).toBe("default-light");
  });

  it("keeps preset and tokens in sync when applyConfig changes default themes before themes are loaded", async () => {
    const store = await initialize(
      bootstrap({
        themes: [],
        appearance: "light",
        lightTheme: "default",
        darkTheme: "catppuccin",
        config: {
          console: surface({
            appearance: "light",
            lightTheme: "default",
            darkTheme: "catppuccin",
          }),
          uc: surface(),
        },
      })
    );

    let resolveRefresh!: (value: { data: UIThemeBootstrap }) => void;
    apiMocks.getUIThemeBootstrap.mockImplementationOnce(
      () =>
        new Promise<{ data: UIThemeBootstrap }>((resolve) => {
          resolveRefresh = resolve;
        })
    );

    const nextConfig = {
      console: surface({
        appearance: "light",
        lightTheme: "catppuccin",
        darkTheme: "catppuccin",
      }),
      uc: surface(),
    };

    const applyPromise = store.applyConfig(nextConfig);

    // Before refresh resolves, preset name must not jump ahead of old tokens
    expect(store.lightTheme).toBe("default");
    expect(document.documentElement.dataset.themePreset).toBe("default");
    expect(
      document.documentElement.style.getPropertyValue("--ui-color-background")
    ).toBe("default-light");

    resolveRefresh({
      data: bootstrap({
        themes: [],
        appearance: "light",
        lightTheme: "catppuccin",
        darkTheme: "catppuccin",
        tokens: {
          light: { "--ui-color-background": "catppuccin-light" },
          dark: { "--ui-color-background": "catppuccin-dark" },
        },
        config: nextConfig,
      }),
    });
    await applyPromise;

    expect(store.lightTheme).toBe("catppuccin");
    expect(document.documentElement.dataset.themePreset).toBe("catppuccin");
    expect(
      document.documentElement.style.getPropertyValue("--ui-color-background")
    ).toBe("catppuccin-light");

    // If refresh fails, keep the previous consistent preset and tokens
    const warn = vi.spyOn(console, "warn").mockImplementation(() => {});
    apiMocks.getUIThemeBootstrap.mockRejectedValueOnce(new Error("network"));
    await store.applyConfig({
      console: surface({
        appearance: "light",
        lightTheme: "default",
        darkTheme: "catppuccin",
      }),
      uc: surface(),
    });

    expect(store.lightTheme).toBe("catppuccin");
    expect(document.documentElement.dataset.themePreset).toBe("catppuccin");
    expect(
      document.documentElement.style.getPropertyValue("--ui-color-background")
    ).toBe("catppuccin-light");
    warn.mockRestore();
  });

  it("resets only allowed fields and clears storage when empty", async () => {
    writeStoredPreference({
      appearance: "dark",
      lightTheme: "catppuccin",
      cache: {
        light: {
          name: "catppuccin",
          version: "both:catppuccin-v1",
          tokens: { "--ui-color-background": "catppuccin-light" },
        },
      },
    });
    const store = await initialize(
      bootstrap({
        allowUserAppearance: false,
        allowUserTheme: true,
        config: {
          console: surface({
            appearance: "light",
            allowUserAppearance: false,
            allowUserTheme: true,
          }),
          uc: surface(),
        },
      })
    );

    expect(store.lightTheme).toBe("catppuccin");
    store.resetPreference();
    expect(store.lightTheme).toBe("default");
    expect(store.hasPreference).toBe(false);
    // Appearance stays preserved for other surfaces where it is allowed
    expect(readStoredPreference()).toEqual({ appearance: "dark" });

    // When both are allowed, reset removes storage key completely
    resetPinia();

    const fullStore = await initialize();
    expect(fullStore.hasPreference).toBe(true);
    fullStore.resetPreference();
    expect(fullStore.hasPreference).toBe(false);
    expect(readStoredPreference()).toBeNull();
  });

  it("suppresses transitions until the theme change is painted", async () => {
    const themeStore = await initialize();

    themeStore.setAppearance("dark");

    expect(document.documentElement.dataset.themeSwitching).toBe("");

    await new Promise<void>((resolve) => {
      requestAnimationFrame(() => requestAnimationFrame(() => resolve()));
    });

    expect(document.documentElement.dataset.themeSwitching).toBeUndefined();
  });
});
