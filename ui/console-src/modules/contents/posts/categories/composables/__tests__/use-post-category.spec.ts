import type { CategoryTreeNode } from "@halo-dev/api-client";
import { QueryClient, VueQueryPlugin } from "@tanstack/vue-query";
import { flushPromises, mount } from "@vue/test-utils";
import { beforeEach, expect, it, vi } from "vite-plus/test";
import { defineComponent, h } from "vue";
import { usePostCategory } from "../use-post-category";

const { listCategoryTree } = vi.hoisted(() => ({
  listCategoryTree: vi.fn(),
}));

vi.mock("@halo-dev/api-client", () => ({
  consoleApiClient: {
    content: {
      category: {
        listCategoryTree,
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
      children: [
        {
          category: {
            metadata: { name: "category-1-1" },
            spec: { displayName: "Category 1.1", slug: "category-1-1" },
            status: { permalink: "/categories/category-1-1" },
          },
          children: [],
        },
      ],
    },
  ] as unknown as CategoryTreeNode[];
}

function mountUsePostCategory(queryClient: QueryClient) {
  let result: ReturnType<typeof usePostCategory> | undefined;

  mount(
    defineComponent({
      setup() {
        result = usePostCategory();
        return () => h("div");
      },
    }),
    {
      global: {
        plugins: [[VueQueryPlugin, { queryClient }]],
      },
    }
  );

  return result as ReturnType<typeof usePostCategory>;
}

beforeEach(() => {
  listCategoryTree.mockReset();
});

it("binds a mutable copy of the query cache to the draggable", async () => {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  const cached = buildTree();
  listCategoryTree.mockResolvedValue({ data: cached });
  queryClient.setQueryData(["post-categories"], cached);

  const { categoriesTree } = mountUsePostCategory(queryClient);
  await flushPromises();

  expect(categoriesTree.value).toHaveLength(1);

  // @he-tree/vue mutates the bound tree in place while dragging. The tree comes
  // from a vue-query cache entry, which is deeply readonly, so the drag never
  // applied and helper-js retried the removal forever.
  const [removed] = categoriesTree.value.splice(0, 1);

  expect(removed).toBeDefined();
  expect(categoriesTree.value).toHaveLength(0);
  expect(queryClient.getQueryData<string[]>(["post-categories"])).toHaveLength(
    1
  );
  expect(cached).toHaveLength(1);
});
