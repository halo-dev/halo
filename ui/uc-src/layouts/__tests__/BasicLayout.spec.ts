/* eslint-disable vue/one-component-per-file -- Test-local stubs keep layout props isolated. */
import { flushPromises, mount } from "@vue/test-utils";
import { createPinia } from "pinia";
import { afterEach, beforeEach, expect, it, vi } from "vite-plus/test";
import { defineComponent, nextTick, type Ref } from "vue";
import { createMemoryHistory, createRouter } from "vue-router";
import BasicLayout from "../BasicLayout.vue";

interface MenuData {
  menus: unknown[];
  minimenus: unknown[];
}

const state = vi.hoisted(() => ({
  data: undefined as Ref<MenuData> | undefined,
  isLoading: undefined as Ref<boolean> | undefined,
}));

vi.mock("@/composables/use-route-menu-generator", async () => {
  const { ref } = await import("vue");
  state.data = ref<MenuData>({ menus: [], minimenus: [] });
  state.isLoading = ref(false);
  return {
    useRouteMenuGenerator: () => ({
      data: state.data,
      isLoading: state.isLoading,
    }),
  };
});

const RoutesMenuStub = defineComponent({
  name: "RoutesMenu",
  props: {
    menus: { type: Array, default: () => [] },
    collapsed: { type: Boolean, default: false },
  },
  template: `<div data-menu-content :data-collapsed="collapsed" />`,
});

const UserProfileBannerStub = defineComponent({
  name: "UserProfileBanner",
  props: {
    platform: { type: String, default: undefined },
    collapsed: Boolean,
  },
  template: `<div data-profile :data-collapsed="collapsed" />`,
});

class ResizeObserverMock {
  observe() {}
  unobserve() {}
  disconnect() {}
}

beforeEach(() => {
  localStorage.clear();
  vi.stubGlobal("ResizeObserver", ResizeObserverMock);
});

afterEach(() => {
  vi.unstubAllGlobals();
});

async function mountLayout() {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: "/", component: { template: "<div data-route-view />" } }],
  });
  await router.push("/");
  await router.isReady();

  const wrapper = mount(BasicLayout, {
    attachTo: document.body,
    global: {
      plugins: [createPinia(), router],
      mocks: { $t: (key: string) => key },
      stubs: {
        RoutesMenu: RoutesMenuStub,
        MenuLoading: true,
        MobileMenu: true,
        UserProfileBanner: UserProfileBannerStub,
      },
    },
  });

  await flushPromises();

  return wrapper;
}

it("scrolls the menu inside the sidebar and restores the offset after re-rendering", async () => {
  const wrapper = await mountLayout();

  const sidebar = wrapper.get(".sidebar");
  const scrollArea = sidebar.get(".sidebar__content");
  expect(scrollArea.classes()).toContain("v-scroll-area");
  expect(scrollArea.element.parentElement).toBe(sidebar.element);

  const viewport = scrollArea.get("[data-reka-scroll-area-viewport]");
  expect(viewport.find("[data-menu-content]").exists()).toBe(true);

  // The logo and profile stay outside the scrollable region.
  for (const selector of [
    ".sidebar__logo-container",
    ".sidebar__collapse",
    ".sidebar__profile",
  ]) {
    const element = sidebar.get(selector).element;
    expect(scrollArea.element.contains(element)).toBe(false);
    expect(viewport.element.contains(element)).toBe(false);
  }

  viewport.element.scrollTop = 180;
  await viewport.trigger("scroll");

  viewport.element.scrollTop = 0;
  state.data!.value = {
    menus: [{ id: "content", name: "", items: [] }],
    minimenus: [],
  };
  await nextTick();
  await flushPromises();

  expect(viewport.element.scrollTop).toBe(180);

  wrapper.unmount();
});

it("toggles and persists the collapsed sidebar state", async () => {
  const wrapper = await mountLayout();

  const layout = wrapper.get(".layout");
  expect(layout.classes()).not.toContain("layout--collapsed");
  expect(wrapper.findComponent(RoutesMenuStub).props("collapsed")).toBe(false);
  expect(wrapper.get(".sidebar").attributes("id")).toBe("uc-sidebar");

  const collapse = wrapper.get(".sidebar__collapse-button");
  expect(collapse.attributes("aria-expanded")).toBe("true");
  expect(collapse.attributes("aria-controls")).toBe("uc-sidebar");

  (collapse.element as HTMLElement).focus();
  await collapse.trigger("click");

  expect(layout.classes()).toContain("layout--collapsed");
  expect(document.activeElement).toBe(collapse.element);
  expect(wrapper.findComponent(RoutesMenuStub).props("collapsed")).toBe(true);
  expect(wrapper.findComponent(UserProfileBannerStub).props("collapsed")).toBe(
    true
  );
  expect(localStorage.getItem("halo:sidebar-collapsed")).toBe("true");

  const expand = wrapper.get(".sidebar__collapse-button--collapsed");
  expect(expand.attributes("aria-expanded")).toBe("false");

  await expand.trigger("click");

  expect(layout.classes()).not.toContain("layout--collapsed");
  expect(localStorage.getItem("halo:sidebar-collapsed")).toBe("false");

  wrapper.unmount();
});
