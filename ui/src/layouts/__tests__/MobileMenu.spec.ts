import { enableAutoUnmount, mount } from "@vue/test-utils";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
import { nextTick } from "vue";
import MobileMenu from "../MobileMenu.vue";

vi.mock("vue-router", () => ({
  useRoute: () => ({ matched: [], path: "/" }),
  useRouter: () => ({ push: vi.fn() }),
}));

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

enableAutoUnmount(afterEach);

beforeEach(() => {
  document.body.style.overflow = "";
});

function mountMobileMenu(options: { searchable?: boolean } = {}) {
  return mount(MobileMenu, {
    attachTo: document.body,
    props: {
      menus: [
        {
          name: "",
          items: [{ name: "Posts", path: "/posts" }],
        },
      ],
      minimenus: [],
      ...options,
    },
    global: {
      mocks: {
        $t: (key: string) => key,
      },
      stubs: {
        UserProfileBanner: true,
      },
    },
  });
}

async function openMoreMenu(wrapper: ReturnType<typeof mountMobileMenu>) {
  await wrapper.get(".mobile-nav__item").trigger("click");
  await nextTick();

  await vi.waitFor(() => {
    expect(document.body.querySelector(".drawer-panel")).not.toBeNull();
  });
}

describe("MobileMenu", () => {
  it("labels the navigation drawer", async () => {
    const wrapper = mountMobileMenu();

    await openMoreMenu(wrapper);

    const panel = document.body.querySelector<HTMLElement>(".drawer-panel");
    const labelledby = panel?.getAttribute("aria-labelledby");

    expect(panel?.getAttribute("role")).toBe("dialog");
    expect(document.getElementById(labelledby!)?.textContent?.trim()).toBe(
      "core.sidebar.mobile_menu.title"
    );
  });

  it("labels both navigation landmarks", async () => {
    const wrapper = mountMobileMenu();

    await openMoreMenu(wrapper);

    const labels = Array.from(
      document.body.querySelectorAll('[role="navigation"]')
    ).map((element) => element.getAttribute("aria-label"));

    expect(labels).toEqual(["Home", "Main menu"]);
  });

  it("renders a drag handle for swipe dismissal", async () => {
    const wrapper = mountMobileMenu();

    await openMoreMenu(wrapper);

    expect(document.body.querySelector(".drawer-handle")).not.toBeNull();
  });

  it("closes the drawer, restores focus and emits search when searchable", async () => {
    const wrapper = mountMobileMenu({ searchable: true });

    await openMoreMenu(wrapper);

    const searchMenu = document.body.querySelector<HTMLElement>(
      '[role="navigation"][aria-label="core.sidebar.search.placeholder"]'
    );
    expect(searchMenu).not.toBeNull();

    searchMenu?.querySelector<HTMLElement>(".menu-item")?.click();
    await nextTick();

    await vi.waitFor(() => {
      expect(document.body.querySelector(".drawer-panel")).toBeNull();
    });

    await vi.waitFor(() => {
      expect(wrapper.emitted("search")).toHaveLength(1);
    });

    expect(document.activeElement).toBe(
      wrapper.get('.mobile-nav__item[role="button"]').element
    );
  });

  it("closes the drawer with Escape", async () => {
    const wrapper = mountMobileMenu();

    await openMoreMenu(wrapper);

    window.dispatchEvent(
      new KeyboardEvent("keydown", {
        key: "Escape",
        bubbles: true,
        cancelable: true,
      })
    );

    await vi.waitFor(() => {
      expect(document.body.querySelector(".drawer-panel")).toBeNull();
    });
  });

  it("does not render search when searchable is not enabled", async () => {
    const wrapper = mountMobileMenu();

    await openMoreMenu(wrapper);

    expect(
      document.body.querySelector(
        '[role="navigation"][aria-label="core.sidebar.search.placeholder"]'
      )
    ).toBeNull();
  });

  it("locks body scrolling while the drawer is open", async () => {
    const wrapper = mountMobileMenu();
    expect(document.body.style.overflow).toBe("");

    await openMoreMenu(wrapper);
    expect(document.body.style.overflow).toBe("hidden");

    window.dispatchEvent(
      new KeyboardEvent("keydown", {
        key: "Escape",
        bubbles: true,
        cancelable: true,
      })
    );

    await vi.waitFor(() => {
      expect(document.body.querySelector(".drawer-panel")).toBeNull();
    });

    expect(document.body.style.overflow).toBe("");
  });
});
