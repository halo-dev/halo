/* eslint-disable vue/one-component-per-file -- Test-local route and harness components keep the composable isolated. */
import { QueryClient, VueQueryPlugin } from "@tanstack/vue-query";
import { mount } from "@vue/test-utils";
import { describe, expect, it, vi } from "vite-plus/test";
import { defineComponent, h, nextTick, ref } from "vue";
import { createI18n } from "vue-i18n";
import { createMemoryHistory, createRouter } from "vue-router";
import { useCommandPalette } from "../use-command-palette";

vi.mock("@/composables/use-route-menu-generator", async () => {
  const { ref: createRef } = await import("vue");
  return {
    useRouteMenuGenerator: () => ({
      data: createRef({
        menus: [
          {
            id: "content",
            items: [
              {
                name: "core.sidebar.menu.items.posts",
                path: "/console/posts",
              },
            ],
          },
        ],
      }),
      isLoading: createRef(false),
    }),
  };
});

vi.mock("../use-global-search", async () => {
  const { ref: createRef } = await import("vue");
  return {
    useGlobalSearch: () => ({
      keyword: createRef(""),
      normalizedKeyword: createRef(""),
      results: createRef([]),
      isInitial: createRef(true),
      isSearching: createRef(false),
      hasPartialFailure: createRef(false),
    }),
  };
});

vi.mock("../use-command-palette-history", async () => {
  const { ref: createRef } = await import("vue");
  return {
    useCommandPaletteHistory: () => ({
      items: createRef([]),
      add: vi.fn(),
      clear: vi.fn(),
    }),
  };
});

vi.mock("@halo-dev/ui-shared", () => ({
  stores: {
    currentUser: () => ({
      currentUser: { user: { metadata: { name: "admin" } } },
    }),
  },
  utils: {
    permission: {
      has: () => false,
    },
  },
}));

const messages = {
  "core.sidebar.menu.items.posts": "文章",
  "core.components.global_search.groups.console": "后台页面",
  "core.components.command_palette.groups.history": "最近访问",
  "core.components.command_palette.groups.navigation": "快速导航",
  "core.components.command_palette.groups.recent_posts": "最近文章",
  "core.components.command_palette.actions.clear_history": "清除",
};

describe("useCommandPalette", () => {
  it("translates localized route-menu names for the default navigation", async () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        {
          path: "/console/posts",
          name: "Posts",
          component: defineComponent({ render: () => h("div") }),
        },
      ],
    });
    await router.push("/console/posts");
    await router.isReady();

    let palette!: ReturnType<typeof useCommandPalette>;
    mount(
      defineComponent({
        setup() {
          palette = useCommandPalette({ open: ref(true) });
          return () => h("div");
        },
      }),
      {
        global: {
          plugins: [
            router,
            createI18n({
              legacy: false,
              locale: "zh-CN",
              messages: { "zh-CN": messages },
            }),
            [
              VueQueryPlugin,
              {
                queryClient: new QueryClient({
                  defaultOptions: { queries: { retry: false } },
                }),
              },
            ],
          ],
        },
      }
    );

    await nextTick();

    const navigation = palette.sections.value.find(
      (section) => section.id === "navigation"
    );
    expect(navigation?.items[0].title).toBe("文章");
  });
});
