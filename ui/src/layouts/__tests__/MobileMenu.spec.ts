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
        VScrollArea: { template: "<div><slot /></div>" },
        UserProfileBanner: true,
      },
    },
  });
}

async function openMoreMenu(wrapper: ReturnType<typeof mountMobileMenu>) {
  await wrapper.get(".mobile-nav__item").trigger("click");
  await nextTick();
}

describe("MobileMenu", () => {
  it("labels both navigation landmarks", async () => {
    const wrapper = mountMobileMenu();

    await openMoreMenu(wrapper);

    const labels = Array.from(
      document.body.querySelectorAll('[role="navigation"]')
    ).map((element) => element.getAttribute("aria-label"));

    expect(labels).toEqual(["Home", "Main menu"]);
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
    await nextTick();

    expect(wrapper.emitted("search")).toHaveLength(1);
    expect(document.body.querySelector(".drawer")).toBeNull();
    expect(document.activeElement).toBe(
      wrapper.get('.mobile-nav__item[role="button"]').element
    );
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

    document.body.querySelector<HTMLElement>(".drawer__overlay")?.click();
    await nextTick();
    expect(document.body.style.overflow).toBe("");
  });
});
