import type { DetailedUser, Role } from "@halo-dev/api-client";
import { Dialog } from "@halo-dev/components";
import { stores } from "@halo-dev/ui-shared";
import { enableAutoUnmount, mount } from "@vue/test-utils";
import { createPinia, setActivePinia } from "pinia";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
import { defineComponent, nextTick } from "vue";
import { rbacAnnotations } from "@/constants/annotations";
import { useThemeStore } from "@/stores/theme";
import UserProfileBanner from "../UserProfileBanner.vue";

vi.mock("vue-i18n", () => ({
  useI18n: () => ({ t: (key: string) => key }),
  createI18n: () => ({
    global: {
      t: (key: string) => key,
      availableLocales: [] as string[],
      locale: { value: "en" },
      fallbackLocale: { value: "en" },
      setLocaleMessage: vi.fn(),
    },
  }),
}));

const ThemeSettingsModalStub = defineComponent({
  name: "ThemeSettingsModal",
  props: {
    visible: {
      type: Boolean,
      default: false,
    },
  },
  emits: ["update:visible"],
  template: `<div data-theme-settings-modal :data-visible="visible" />`,
});

class ResizeObserverMock {
  observe() {}
  unobserve() {}
  disconnect() {}
}

enableAutoUnmount(afterEach);

function createRole(
  name: string,
  displayName?: string,
  disallowConsole = false
): Role {
  const annotations: Record<string, string> = {};
  if (displayName) {
    annotations[rbacAnnotations.DISPLAY_NAME] = displayName;
  }
  if (disallowConsole) {
    annotations[rbacAnnotations.DISALLOW_ACCESS_CONSOLE] = "true";
  }
  return {
    apiVersion: "v1alpha1",
    kind: "Role",
    metadata: {
      name,
      annotations,
    },
    rules: [],
  };
}

function createDetailedUser(
  overrides: {
    displayName?: string;
    name?: string;
    email?: string;
    avatar?: string;
    roles?: Role[];
    impersonator?: string;
  } = {}
): DetailedUser {
  return {
    impersonator: overrides.impersonator,
    roles: overrides.roles ?? [createRole("super-role", "Super Admin")],
    user: {
      apiVersion: "v1alpha1",
      kind: "User",
      metadata: {
        name: overrides.name ?? "admin",
      },
      spec: {
        displayName: overrides.displayName ?? "Ryan Wang",
        email: overrides.email ?? "ryan@halo.run",
        avatar: overrides.avatar,
      },
    },
  };
}

async function bootstrapTheme(
  options: {
    allowUserAppearance?: boolean;
    allowUserTheme?: boolean;
    appearance?: "auto" | "light" | "dark";
  } = {}
) {
  window.__HALO_UI_THEME__ = {
    surface: "console",
    allowUserAppearance: options.allowUserAppearance ?? true,
    allowUserTheme: options.allowUserTheme ?? true,
    appearance: options.appearance ?? "auto",
    lightTheme: "default",
    darkTheme: "default",
    config: {
      console: {
        appearance: options.appearance ?? "auto",
        lightTheme: "default",
        darkTheme: "default",
        allowUserAppearance: options.allowUserAppearance ?? true,
        allowUserTheme: options.allowUserTheme ?? true,
      },
      uc: {
        appearance: options.appearance ?? "auto",
        lightTheme: "default",
        darkTheme: "default",
        allowUserAppearance: options.allowUserAppearance ?? true,
        allowUserTheme: options.allowUserTheme ?? true,
      },
    },
    themeVersions: {
      default: "both:default-v1",
    },
    tokens: { light: {}, dark: {} },
    themes: [],
  };
  const themeStore = useThemeStore();
  await themeStore.initialize("console");
  return themeStore;
}

function mountBanner(
  props: {
    platform?: "console" | "uc";
    collapsed?: boolean;
  } = {}
) {
  const pinia = createPinia();
  setActivePinia(pinia);

  return {
    pinia,
    mountWithStores: () =>
      mount(UserProfileBanner, {
        attachTo: document.body,
        props: {
          platform: "console",
          collapsed: false,
          ...props,
        },
        global: {
          plugins: [pinia],
          mocks: { $t: (key: string) => key },
          stubs: {
            ThemeSettingsModal: ThemeSettingsModalStub,
          },
        },
      }),
  };
}

async function openDropdown(
  trigger: ReturnType<ReturnType<typeof mount>["get"]>
) {
  await trigger.trigger("click");
  await nextTick();
  await vi.waitFor(() => {
    expect(
      document.body.querySelector(".user-profile__dropdown")
    ).not.toBeNull();
  });
}

beforeEach(() => {
  window.localStorage.clear();
  vi.stubGlobal("ResizeObserver", ResizeObserverMock);
  vi.stubGlobal("matchMedia", () => ({
    matches: false,
    addEventListener: vi.fn(),
    removeEventListener: vi.fn(),
  }));
});

afterEach(() => {
  window.localStorage.clear();
  delete window.__HALO_UI_THEME__;
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
});

describe("UserProfileBanner", () => {
  it("renders avatar fallback, display name, and aggregate role summary in expanded mode", async () => {
    const { mountWithStores } = mountBanner();
    stores.currentUser().currentUser = createDetailedUser({
      displayName: "Alex Chen",
      avatar: undefined,
      roles: [
        createRole("editor", "Content Editor"),
        createRole("designer", "Theme Designer"),
      ],
    });
    await bootstrapTheme();

    const wrapper = mountWithStores();

    expect(wrapper.find(".avatar-wrapper").exists()).toBe(true);
    expect(wrapper.get(".user-profile__name").text()).toBe("Alex Chen");
    expect(wrapper.get(".user-profile__subtitle").text()).toBe(
      "core.sidebar.profile.aggregate_role (2)"
    );
  });

  it("opens unified account menu with roles, 3-way appearance switcher, theme settings modal, and danger logout", async () => {
    const dialogSpy = vi.spyOn(Dialog, "warning").mockImplementation(() => {
      return {} as ReturnType<typeof Dialog.warning>;
    });
    const { mountWithStores } = mountBanner({ platform: "console" });
    stores.currentUser().currentUser = createDetailedUser({
      displayName: "Ryan Wang",
      email: "ryan@halo.run",
      roles: [
        createRole("editor", "Content Editor"),
        createRole("admin", "Super Admin"),
      ],
      impersonator: "root",
    });
    const themeStore = await bootstrapTheme({
      allowUserAppearance: true,
      allowUserTheme: true,
      appearance: "auto",
    });
    const setAppearanceSpy = vi
      .spyOn(themeStore, "setAppearance")
      .mockImplementation(() => {});

    const wrapper = mountWithStores();
    expect(wrapper.find(".user-profile__impersonation-dot").exists()).toBe(
      true
    );

    await openDropdown(wrapper.get(".user-profile__trigger"));

    const menu = document.body.querySelector(".user-profile__dropdown")!;
    expect(menu.textContent).toContain("Ryan Wang");
    expect(menu.textContent).toContain("ryan@halo.run");
    expect(menu.textContent).toContain("Content Editor");
    expect(menu.textContent).toContain("Super Admin");
    expect(menu.textContent).toContain(
      "core.sidebar.operations.profile.tooltip"
    );
    expect(menu.textContent).toContain(
      "core.sidebar.operations.theme.settings"
    );
    expect(menu.textContent).toContain(
      "core.impersonation.operations.exit.tooltip"
    );

    const radios = Array.from(
      menu.querySelectorAll<HTMLButtonElement>('[role="radio"]')
    );
    expect(radios).toHaveLength(3);
    expect(radios[0].getAttribute("aria-checked")).toBe("true");

    radios[2].click();
    await nextTick();
    expect(setAppearanceSpy).toHaveBeenCalledWith("dark");

    const menuItems = Array.from(
      menu.querySelectorAll<HTMLElement>('[role="menuitem"]')
    );
    const themeItem = menuItems.find((item) =>
      item.textContent?.includes("core.sidebar.operations.theme.settings")
    );
    expect(themeItem).toBeDefined();
    const appearanceRow = menu.querySelector(".user-profile__appearance-row");
    expect(appearanceRow?.nextElementSibling).toBe(themeItem);
    themeItem!.click();
    await nextTick();

    expect(
      wrapper.get("[data-theme-settings-modal]").attributes("data-visible")
    ).toBe("true");

    await openDropdown(wrapper.get(".user-profile__trigger"));
    const reopenedMenu = document.body.querySelector(
      ".user-profile__dropdown"
    )!;
    const logoutItem = reopenedMenu.querySelector<HTMLElement>(
      ".dropdown-item-wrapper--danger"
    );
    expect(logoutItem).not.toBeNull();
    logoutItem!.click();
    await nextTick();
    expect(dialogSpy).toHaveBeenCalledTimes(1);
  });

  it("hides console entry in uc when disallowed and respects theme permission flags", async () => {
    const { mountWithStores } = mountBanner({ platform: "uc" });
    stores.currentUser().currentUser = createDetailedUser({
      roles: [createRole("member", "Member", true)],
    });
    await bootstrapTheme({
      allowUserAppearance: false,
      allowUserTheme: false,
    });

    const wrapper = mountWithStores();
    await openDropdown(wrapper.get(".user-profile__trigger"));

    const menu = document.body.querySelector(".user-profile__dropdown")!;
    expect(menu.textContent).not.toContain(
      "core.uc_sidebar.operations.console.tooltip"
    );
    expect(menu.textContent).not.toContain(
      "core.sidebar.operations.theme.settings"
    );
    expect(menu.querySelector('[role="radiogroup"]')).toBeNull();
    expect(menu.querySelectorAll('[role="separator"]')).toHaveLength(1);
  });

  it("renders icon-only trigger when collapsed and closes open dropdown on collapse change", async () => {
    const { mountWithStores } = mountBanner({
      platform: "console",
      collapsed: true,
    });
    stores.currentUser().currentUser = createDetailedUser();
    await bootstrapTheme();

    const wrapper = mountWithStores();
    expect(wrapper.find(".user-profile__name").exists()).toBe(false);
    expect(wrapper.find(".user-profile__trigger--collapsed").exists()).toBe(
      true
    );

    await openDropdown(wrapper.get(".user-profile__trigger"));
    expect(
      document.body.querySelector(".user-profile__dropdown")
    ).not.toBeNull();

    await wrapper.setProps({ collapsed: false });
    await nextTick();
    await vi.waitFor(() => {
      expect(document.body.querySelector(".user-profile__dropdown")).toBeNull();
    });
  });
});
