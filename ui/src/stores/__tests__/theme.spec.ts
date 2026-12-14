import type {
  Surface,
  SurfacePreference,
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
import { useThemeStore } from "../theme";

const apiMocks = vi.hoisted(() => ({
  getUIThemeBootstrap: vi.fn(),
  getMyPreference: vi.fn(),
  updateMyPreference: vi.fn(),
}));

vi.mock("@halo-dev/api-client", () => ({
  ucApiClient: {
    ui: {
      theme: {
        getUIThemeBootstrap: apiMocks.getUIThemeBootstrap,
      },
    },
    user: {
      preference: {
        getMyPreference: apiMocks.getMyPreference,
        updateMyPreference: apiMocks.updateMyPreference,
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

function preferenceSurface(
  overrides: Partial<SurfacePreference> = {}
): SurfacePreference {
  return {
    appearance: "auto",
    lightTheme: "default",
    darkTheme: "catppuccin",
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

function bootstrap(
  overrides: Partial<UIThemeBootstrap> = {}
): UIThemeBootstrap {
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
    preference: {},
    themes: [
      descriptor("default", { builtin: true }),
      descriptor("catppuccin", { builtin: true }),
    ],
    ...overrides,
  };
}

async function initialize(data = bootstrap()) {
  window.__HALO_UI_THEME__ = data;
  const store = useThemeStore();
  await store.initialize("console");
  return store;
}

beforeEach(() => {
  mediaQuery.matches = false;
  mediaQuery.addEventListener.mockClear();
  mediaQuery.removeEventListener.mockClear();
  Object.defineProperty(window, "matchMedia", {
    configurable: true,
    writable: true,
    value: vi.fn(() => mediaQuery),
  });

  document.documentElement.removeAttribute("style");
  delete document.documentElement.dataset.theme;
  delete document.documentElement.dataset.themePreset;
  delete document.documentElement.dataset.themeSwitching;
  delete document.documentElement.dataset.uiTheme;
  delete window.__HALO_UI_THEME__;

  apiMocks.getUIThemeBootstrap.mockReset();
  apiMocks.getMyPreference.mockReset();
  apiMocks.getMyPreference.mockResolvedValue({ data: null });
  apiMocks.updateMyPreference.mockReset();
  apiMocks.updateMyPreference.mockResolvedValue(undefined);
  setActivePinia(createPinia());
});

afterEach(() => {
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
        preference: {
          console: preferenceSurface({
            appearance: "light",
            lightTheme: "default",
            darkTheme: "catppuccin",
          }),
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
        preference: {
          console: preferenceSurface({
            appearance: "dark",
            lightTheme: "catppuccin",
            darkTheme: "catppuccin",
          }),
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
    const store = await initialize(
      bootstrap({
        config: {
          console: surface({ lightTheme: "default" }),
          uc: surface(),
        },
        preference: {
          console: preferenceSurface({ lightTheme: "private" }),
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
    const store = await initialize(
      bootstrap({
        config: {
          console: surface({ lightTheme: "default", darkTheme: "default" }),
          uc: surface(),
        },
        preference: {
          console: preferenceSurface({ lightTheme: "dark-only" }),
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

  it("persists appearance changes in the user preference group", async () => {
    const store = await initialize();
    vi.useFakeTimers();

    store.setAppearance("dark");
    expect(store.appearanceMode).toBe("dark");
    expect(store.activeTheme).toBe("catppuccin");
    expect(document.documentElement.dataset.themePreset).toBe("catppuccin");

    await vi.advanceTimersByTimeAsync(300);
    await flushPromises();

    expect(apiMocks.updateMyPreference).toHaveBeenCalledWith({
      group: "ui",
      body: {
        console: {
          appearance: "dark",
        },
      },
    });
  });

  it("persists light and dark theme changes independently", async () => {
    const store = await initialize(
      bootstrap({
        preference: {
          uc: preferenceSurface({ darkTheme: "catppuccin" }),
        },
      })
    );
    vi.useFakeTimers();

    store.setAppearanceTheme("lightTheme", "catppuccin");
    expect(store.lightTheme).toBe("catppuccin");
    expect(document.documentElement.dataset.themePreset).toBe("catppuccin");

    await vi.advanceTimersByTimeAsync(300);
    await flushPromises();

    expect(apiMocks.updateMyPreference).toHaveBeenCalledWith({
      group: "ui",
      body: {
        console: {
          lightTheme: "catppuccin",
        },
      },
    });
  });

  it("preserves another surface stored on the server when saving", async () => {
    apiMocks.getMyPreference.mockResolvedValue({
      data: {
        uc: preferenceSurface({ darkTheme: "catppuccin" }),
      },
    });
    const store = await initialize();
    vi.useFakeTimers();

    store.setAppearanceTheme("lightTheme", "catppuccin");
    await vi.advanceTimersByTimeAsync(300);
    await flushPromises();

    expect(apiMocks.getMyPreference).toHaveBeenCalledWith({ group: "ui" });
    expect(apiMocks.updateMyPreference).toHaveBeenCalledWith({
      group: "ui",
      body: {
        uc: preferenceSurface({ darkTheme: "catppuccin" }),
        console: {
          lightTheme: "catppuccin",
        },
      },
    });
  });

  it("preserves other fields of the same surface stored on the server", async () => {
    apiMocks.getMyPreference.mockResolvedValue({
      data: {
        console: preferenceSurface({ darkTheme: "catppuccin" }),
      },
    });
    const store = await initialize();
    vi.useFakeTimers();

    store.setAppearanceTheme("lightTheme", "catppuccin");
    await vi.advanceTimersByTimeAsync(300);
    await flushPromises();

    expect(apiMocks.updateMyPreference).toHaveBeenCalledWith({
      group: "ui",
      body: {
        console: preferenceSurface({
          darkTheme: "catppuccin",
          lightTheme: "catppuccin",
        }),
      },
    });
  });

  it("rolls back the local preference when saving fails", async () => {
    apiMocks.updateMyPreference.mockRejectedValueOnce(new Error("save failed"));
    const store = await initialize();

    store.setAppearance("dark");
    expect(store.appearanceMode).toBe("dark");

    await flushPromises();

    expect(store.appearanceMode).toBe("auto");
    expect(store.isSaving).toBe(false);
  });

  it("resets only the current surface preference", async () => {
    apiMocks.getMyPreference.mockResolvedValue({
      data: {
        uc: preferenceSurface({ darkTheme: "catppuccin" }),
      },
    });
    const store = await initialize(
      bootstrap({
        preference: {
          console: preferenceSurface({
            appearance: "dark",
            lightTheme: "catppuccin",
          }),
          uc: preferenceSurface({ darkTheme: "catppuccin" }),
        },
      })
    );
    vi.useFakeTimers();

    expect(store.lightTheme).toBe("catppuccin");
    store.resetPreference();
    expect(store.lightTheme).toBe("default");
    expect(store.hasPreference).toBe(false);

    await vi.advanceTimersByTimeAsync(300);
    await flushPromises();

    expect(apiMocks.updateMyPreference).toHaveBeenCalledWith({
      group: "ui",
      body: {
        uc: preferenceSurface({ darkTheme: "catppuccin" }),
      },
    });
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
