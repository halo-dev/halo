<script lang="ts" setup>
import {
  getCategoryFromNode,
  type CategoryTreeNode,
} from "@console/modules/contents/posts/categories/utils";
import type { Category } from "@halo-dev/api-client";
import { IconCheckboxCircle } from "@halo-dev/components";
import { computed, inject, ref, type Ref } from "vue";

withDefaults(
  defineProps<{
    category: CategoryTreeNode;
  }>(),
  {}
);

const isSelected =
  inject<(category: CategoryTreeNode) => boolean>("isSelected");
const selectedCategory = inject<Ref<Category | CategoryTreeNode | undefined>>(
  "selectedCategory",
  ref(undefined)
);
const selectedCategoryName = computed(() => {
  return selectedCategory.value
    ? getCategoryFromNode(selectedCategory.value).metadata.name
    : undefined;
});

const emit = defineEmits<{
  (event: "select", category: CategoryTreeNode): void;
}>();

const onSelect = (childCategory: CategoryTreeNode) => {
  emit("select", childCategory);
};
</script>

<template>
  <li role="none">
    <div
      :id="`category-${category.category.metadata.name}`"
      class="flex cursor-pointer items-center justify-between rounded p-2 hover:bg-gray-100"
      :class="{
        'bg-gray-100': selectedCategoryName === category.category.metadata.name,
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
            selectedCategoryName === category.category.metadata.name,
        }"
      >
        {{ category.category.spec.displayName }}
      </span>

      <IconCheckboxCircle
        class="text-primary-strong opacity-0"
        :class="{ 'opacity-100': isSelected?.(category) }"
      />
    </div>

    <ul
      v-if="category.children.length > 0"
      class="my-2.5 ml-2.5 border-l pl-1.5"
      role="group"
    >
      <CategoryListItem
        v-for="childCategory in category.children"
        :key="childCategory.category.metadata.name"
        :category="childCategory"
        @select="onSelect"
      />
    </ul>
  </li>
</template>
