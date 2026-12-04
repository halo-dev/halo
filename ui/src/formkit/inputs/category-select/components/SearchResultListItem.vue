<script lang="ts" setup>
import {
  getCategoryPath,
  getCategoryFromNode,
  type CategoryTreeNode,
} from "@console/modules/contents/posts/categories/utils";
import type { Category } from "@halo-dev/api-client";
import { IconCheckboxCircle } from "@halo-dev/components";
import { computed, inject, ref, type Ref } from "vue";

const props = withDefaults(
  defineProps<{
    category: Category;
  }>(),
  {}
);

const categoriesTree = inject<Ref<CategoryTreeNode[]>>(
  "categoriesTree",
  ref([])
);
const selectedCategory = inject<Ref<Category | CategoryTreeNode | undefined>>(
  "selectedCategory",
  ref(undefined)
);
const selectedCategoryName = computed(() => {
  return selectedCategory.value
    ? getCategoryFromNode(selectedCategory.value).metadata.name
    : undefined;
});

const isSelected =
  inject<(category: Category | CategoryTreeNode) => boolean>("isSelected");

const emit = defineEmits<{
  (event: "select", category: CategoryTreeNode | Category): void;
}>();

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
  <li role="none">
    <div
      :id="`category-${category.metadata.name}`"
      class="flex cursor-pointer items-center justify-between rounded p-2 hover:bg-gray-100"
      :class="{
        'bg-gray-100': selectedCategoryName === category.metadata.name,
      }"
      :aria-selected="isSelected?.(category) ?? false"
      role="option"
      @click="emit('select', category)"
    >
      <span
        class="flex-1 truncate text-xs text-gray-700 group-hover:text-gray-900"
        :class="{
          'text-gray-900':
            isSelected?.(category) &&
            selectedCategoryName === category.metadata.name,
        }"
      >
        {{ label }}
      </span>
      <IconCheckboxCircle
        class="text-primary-strong h-5 w-5 opacity-0"
        :class="{ 'opacity-100': isSelected?.(category) }"
      />
    </div>
  </li>
</template>
