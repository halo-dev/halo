import {
  consoleApiClient,
  type Category,
  type CategoryTreeNode,
} from "@halo-dev/api-client";
import { useQuery } from "@tanstack/vue-query";
import { cloneDeep } from "es-toolkit";
import { ref, watch, type MaybeRefOrGetter } from "vue";
import { flattenCategoryTreeNodes } from "../utils";

export function usePostCategory(options?: {
  enabled?: MaybeRefOrGetter<boolean>;
}) {
  const categoriesTree = ref<CategoryTreeNode[]>([]);
  const previousCategoriesTree = ref<CategoryTreeNode[]>([]);
  const categories = ref<Category[]>([]);

  function setCategoriesTree(tree: CategoryTreeNode[]) {
    categoriesTree.value = cloneDeep(tree);
    previousCategoriesTree.value = cloneDeep(tree);
    categories.value = flattenCategoryTreeNodes(tree);
  }

  const { data, isLoading, refetch } = useQuery({
    queryKey: ["post-categories"],
    queryFn: async () => {
      const { data } =
        await consoleApiClient.content.category.listCategoryTree();
      return data;
    },
    enabled: options?.enabled,
    refetchInterval(data) {
      const hasAbnormalCategory = flattenCategoryTreeNodes(data || []).some(
        (category) =>
          !!category.metadata.deletionTimestamp || !category.status?.permalink
      );
      return hasAbnormalCategory ? 1000 : false;
    },
  });

  watch(
    data,
    (tree) => {
      if (tree) {
        setCategoriesTree(tree);
      }
    },
    { immediate: true }
  );

  return {
    categories,
    categoriesTree,
    previousCategoriesTree,
    isLoading,
    handleFetchCategories: refetch,
    setCategoriesTree,
  };
}
