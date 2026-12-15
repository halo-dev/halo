<script lang="ts" setup>
import {
  getCategoryPath,
  type CategoryTreeNode,
} from "@console/modules/contents/posts/categories/utils";
import type { Category } from "@halo-dev/api-client";
import { VTag } from "@halo-dev/components";
import { computed, inject, ref, type Ref } from "vue";

const props = withDefaults(
  defineProps<{
    category: Category;
  }>(),
  {}
);

const emit = defineEmits<{
  (event: "select", category: CategoryTreeNode | Category): void;
}>();

const categoriesTree = inject<Ref<CategoryTreeNode[]>>(
  "categoriesTree",
  ref([])
);

const label = computed(() => {
  const categories = getCategoryPath(
    categoriesTree.value,
    props.category.metadata.name
  );
  return categories
    ?.map((category: CategoryTreeNode) => category.category.spec.displayName)
    .join(" / ");
});
</script>

<template>
  <div class="inline-flex items-center p-1">
    <VTag closable rounded @close="emit('select', category)">
      {{ label }}
    </VTag>
  </div>
</template>
