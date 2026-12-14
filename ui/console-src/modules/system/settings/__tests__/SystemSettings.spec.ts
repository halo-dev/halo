import messages from "@intlify/unplugin-vue-i18n/messages";
import { QueryClient, VueQueryPlugin } from "@tanstack/vue-query";
import { flushPromises, mount, type VueWrapper } from "@vue/test-utils";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
import { nextTick } from "vue";
import { createI18n } from "vue-i18n";
import { createMemoryHistory, createRouter } from "vue-router";
import SystemSettings from "../SystemSettings.vue";

const { sections } = vi.hoisted(() => {
  const icon = { render: () => null };
  const category = {
    id: "site",
    label: "core.setting.categories.site",
    priority: 10,
  };

  return {
    sections: [
      {
        id: "basic",
        title: "Basic",
        navTitle: "General",
        icon,
        category,
        fields: [],
        searchTerms: ["General"],
      },
      {
        id: "seo",
        title: "SEO",
        icon,
        category,
        fields: [],
        searchTerms: [],
      },
    ],
  };
});

vi.mock("../composables/use-setting-sections", async () => {
  const { shallowRef } = await import("vue");

  return {
    useSettingSections: () => ({
      sections: shallowRef(sections),
      isLoading: shallowRef(false),
    }),
  };
});

// The real section queries system configs; only its mount state matters here.
vi.mock("../components/SchemaSection.vue", async () => {
  const { defineComponent, h, ref } = await import("vue");

  return {
    default: defineComponent({
      props: {
        section: { type: Object, required: true },
      },
      setup(props) {
        const value = ref("");
        return () =>
          h("div", { "data-schema-section": props.section.id }, [
            h("input", {
              "data-section-input": "",
              value: value.value,
              onInput: (event: Event) => {
                value.value = (event.target as HTMLInputElement).value;
              },
            }),
          ]);
      },
    }),
  };
});

const scrolled: Element[] = [];

beforeEach(() => {
  scrolled.length = 0;
  vi.spyOn(window, "scrollTo").mockImplementation(() => {});
  Element.prototype.scrollIntoView = vi.fn(function (this: Element) {
    scrolled.push(this);
  });
});

afterEach(() => {
  vi.restoreAllMocks();
});

async function mountPage(path = "/settings") {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      {
        path: "/settings",
        name: "SystemSetting",
        component: SystemSettings,
      },
    ],
  });
  await router.push(path);
  await router.isReady();

  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });

  // Render through `router-view` so the dirty-state route guard has a route
  // record to attach to.
  const wrapper = mount(
    { template: "<router-view />" },
    {
      global: {
        plugins: [
          router,
          [VueQueryPlugin, { queryClient }],
          createI18n({ legacy: false, locale: "en", messages }),
        ],
      },
    }
  );

  await flushPromises();
  await nextTick();
  await flushPromises();

  return { wrapper, router };
}

function sectionElement(wrapper: VueWrapper, id: string) {
  return wrapper
    .get(`[data-schema-section="${id}"]`)
    .element.closest("section") as HTMLElement | null;
}

describe("SystemSettings", () => {
  it("scrolls to the deep-linked section and removes the query", async () => {
    const { router } = await mountPage("/settings?tab=seo");

    expect(router.currentRoute.value.query.tab).toBeUndefined();
    expect(
      scrolled.some(
        (element) =>
          element.querySelector('[data-schema-section="seo"]') !== null
      )
    ).toBe(true);
  });

  it("prefers the nav title in the settings navigation", async () => {
    const { wrapper } = await mountPage();

    expect(wrapper.get('[data-section-id="basic"]').text()).toBe("General");
    expect(wrapper.text()).not.toContain("Basic");
  });

  it("keeps filtered-out sections mounted so edits survive a search", async () => {
    const { wrapper } = await mountPage();

    await wrapper.get('[data-schema-section="basic"] input').setValue("draft");
    await wrapper.get('input[type="search"]').setValue("seo");
    await nextTick();

    expect(sectionElement(wrapper, "basic")?.style.display).toBe("none");
    expect(sectionElement(wrapper, "seo")?.style.display).not.toBe("none");
    expect(
      (
        wrapper.get('[data-schema-section="basic"] input')
          .element as HTMLInputElement
      ).value
    ).toBe("draft");
    expect(
      wrapper.get('[data-section-id="basic"]').attributes("disabled")
    ).toBeDefined();
  });

  it("shows the empty state and clears the search", async () => {
    const { wrapper } = await mountPage();

    await wrapper.get('input[type="search"]').setValue("no-such-setting");
    await nextTick();

    expect(wrapper.text()).toContain("No matching settings");

    const clear = wrapper
      .findAll("button")
      .find((button) => button.text() === "Clear");
    expect(clear).toBeDefined();
    await clear!.trigger("click");
    await nextTick();

    expect(wrapper.text()).not.toContain("No matching settings");
    expect(sectionElement(wrapper, "basic")?.style.display).not.toBe("none");
    expect(
      (wrapper.get('input[type="search"]').element as HTMLInputElement).value
    ).toBe("");
  });
});
