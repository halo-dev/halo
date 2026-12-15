import { flushPromises, mount } from "@vue/test-utils";
import { createPinia } from "pinia";
import { afterEach, beforeEach, expect, it, vi } from "vite-plus/test";
import { defineComponent, type Ref } from "vue";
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
        UserProfileBanner: true,
      },
    },
  });

  await flushPromises();

  return wrapper;
}

it("keeps search available when the sidebar collapses to icons", async () => {
  const wrapper = await mountLayout();

  expect(wrapper.find(".sidebar__search-text").exists()).toBe(true);
  expect(wrapper.findComponent(RoutesMenuStub).props("collapsed")).toBe(false);
  expect(wrapper.get(".sidebar").attributes("id")).toBe("console-sidebar");

  const collapse = wrapper.get(".sidebar__collapse-button");
  expect(collapse.attributes("aria-controls")).toBe("console-sidebar");
  (collapse.element as HTMLElement).focus();
  await collapse.trigger("click");

  expect(wrapper.find(".sidebar__search-text").exists()).toBe(false);
  expect(document.activeElement).toBe(collapse.element);
  const search = wrapper.get(".sidebar__search--collapsed");
  expect(search.attributes("aria-label")).toContain("core.sidebar.search.");
  expect(wrapper.findComponent(RoutesMenuStub).props("collapsed")).toBe(true);
  expect(localStorage.getItem("halo:sidebar-collapsed")).toBe("true");

  wrapper.unmount();
});
