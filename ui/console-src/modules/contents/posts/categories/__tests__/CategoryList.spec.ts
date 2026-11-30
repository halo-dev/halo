import type { CategoryTreeNode } from "@halo-dev/api-client";
import { utils } from "@halo-dev/ui-shared";
import messages from "@intlify/unplugin-vue-i18n/messages";
import { QueryClient, VueQueryPlugin } from "@tanstack/vue-query";
import { flushPromises, mount } from "@vue/test-utils";
import { createPinia, setActivePinia } from "pinia";
import { afterEach, beforeEach, expect, it, vi } from "vite-plus/test";
import { createI18n } from "vue-i18n";
import CategoryList from "../CategoryList.vue";

const { listCategoryTree } = vi.hoisted(() => ({
  listCategoryTree: vi.fn(),
}));

vi.mock("@halo-dev/api-client", () => ({
  consoleApiClient: {
    content: {
      category: {
        listCategoryTree,
        updateCategoryPosition: vi.fn(),
      },
    },
  },
}));

function buildTree(): CategoryTreeNode[] {
  return [
    {
      category: {
        metadata: { name: "category-1" },
        spec: { displayName: "Category 1", slug: "category-1" },
        status: { permalink: "/categories/category-1" },
      },
      children: [],
    },
  ] as unknown as CategoryTreeNode[];
}

function mountCategoryList(queryClient: QueryClient) {
  return mount(CategoryList, {
    global: {
      plugins: [
        createI18n({ legacy: false, locale: "en", messages }),
        [VueQueryPlugin, { queryClient }],
      ],
    },
  });
}

let resolveFetch: (value: { data: CategoryTreeNode[] }) => void;

beforeEach(() => {
  setActivePinia(createPinia());
  utils.permission.setUserPermissions([]);
  listCategoryTree.mockReset();
  listCategoryTree.mockImplementation(
    () => new Promise((resolve) => (resolveFetch = resolve))
  );
});

afterEach(() => {
  vi.restoreAllMocks();
});

it("cold cache: renders loading state until data arrives", async () => {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });

  const wrapper = mountCategoryList(queryClient);

  expect(wrapper.find(".empty-wrapper").exists()).toBe(false);
  expect(wrapper.find("svg.animate-spin").exists()).toBe(true);

  resolveFetch({ data: buildTree() });
  await flushPromises();

  expect(wrapper.find(".empty-wrapper").exists()).toBe(false);
  expect(wrapper.find(".he-tree").exists()).toBe(true);
});

it("warm cache: renders cached data immediately", async () => {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  queryClient.setQueryData(["post-categories"], buildTree());

  const wrapper = mountCategoryList(queryClient);

  expect(wrapper.find(".empty-wrapper").exists()).toBe(false);
  expect(wrapper.find(".he-tree").exists()).toBe(true);
});
