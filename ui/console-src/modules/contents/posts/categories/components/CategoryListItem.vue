<script setup lang="ts">
import { coreApiClient, type Category } from "@halo-dev/api-client";
import {
  Dialog,
  IconEyeOff,
  IconList,
  IconMore,
  Toast,
  VButton,
  VDropdown,
  VDropdownItem,
  VStatusDot,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { useQueryClient } from "@tanstack/vue-query";
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";
import GridiconsLinkBreak from "~icons/gridicons/link-break";
import { convertCategoryTreeToCategory, type CategoryTreeNode } from "../utils";
import CategoryEditingModal from "./CategoryEditingModal.vue";

const { t } = useI18n();
const queryClient = useQueryClient();

const props = defineProps<{
  categoryTreeNode: CategoryTreeNode;
}>();

const category = computed(() => props.categoryTreeNode.category);

const handleDelete = async () => {
  Dialog.warning({
    title: t("core.post_category.operations.delete.title"),
    description: t("core.post_category.operations.delete.description"),
    confirmType: "danger",
    onConfirm: async () => {
      try {
        await coreApiClient.content.category.deleteCategory({
          name: category.value.metadata.name,
        });

        Toast.success(t("core.common.toast.delete_success"));

        queryClient.invalidateQueries({ queryKey: ["post-categories"] });
      } catch (e) {
        console.error("Failed to delete category", e);
      }
    },
  });
};

// Editing category
const editingModal = ref(false);
const selectedCategory = ref<Category>();
const selectedParentCategory = ref<Category>();

function onEditingModalClose() {
  selectedCategory.value = undefined;
  selectedParentCategory.value = undefined;
  editingModal.value = false;
}

const handleOpenEditingModal = () => {
  selectedCategory.value = convertCategoryTreeToCategory(
    props.categoryTreeNode
  );
  editingModal.value = true;
};

const handleOpenCreateByParentModal = () => {
  selectedParentCategory.value = convertCategoryTreeToCategory(
    props.categoryTreeNode
  );
  editingModal.value = true;
};
</script>
<template>
  <div
    class="group hover:bg-surface-hover relative flex w-full items-center justify-between px-4 py-3"
  >
    <div class="min-w-0 flex-1 shrink">
      <div
        v-permission="['system:posts:manage']"
        class="drag-element bg-surface-muted hover:bg-surface-hover absolute inset-y-0 left-0 hidden w-3.5 cursor-move items-center transition-all group-hover:flex! [@media(hover:none)]:flex!"
      >
        <IconList class="h-3.5 w-3.5" />
      </div>
      <div class="flex flex-col gap-1">
        <div class="inline-flex items-center gap-2">
          <span class="text-foreground truncate text-sm font-medium">
            {{ category.spec.displayName }}
          </span>
        </div>
        <a
          v-if="category.status?.permalink"
          :href="category.status?.permalink"
          :title="category.status?.permalink"
          target="_blank"
          class="text-foreground-muted group-hover:text-foreground max-w-full self-start truncate rounded-xs text-xs"
        >
          {{ category.status.permalink }}
        </a>
      </div>
    </div>
    <div class="flex flex-none items-center gap-6">
      <VStatusDot
        v-if="category.metadata.deletionTimestamp"
        :label="$t('core.common.status.deleting')"
        color="warning"
        animate
      />
      <IconEyeOff
        v-if="category.spec.hideFromList"
        v-tooltip="$t('core.post_category.list.fields.hide_from_list')"
        class="hover:text-primary-strong cursor-pointer text-sm transition-all"
      />
      <GridiconsLinkBreak
        v-if="category.spec.preventParentPostCascadeQuery"
        v-tooltip="
          $t('core.post_category.list.fields.prevent_parent_post_cascade_query')
        "
        class="hover:text-primary-strong cursor-pointer text-sm transition-all"
      />
      <span class="text-foreground-muted truncate text-xs">
        {{
          $t("core.common.fields.post_count", {
            count: category.status?.postCount || 0,
          })
        }}
      </span>
      <span class="text-foreground-muted truncate text-xs tabular-nums">
        {{ utils.date.format(category.metadata.creationTimestamp) }}
      </span>
      <VDropdown v-if="utils.permission.has(['system:posts:manage'])">
        <div @click.stop>
          <VButton
            size="sm"
            variant="ghost"
            :label="$t('core.common.buttons.more')"
          >
            <template #icon>
              <IconMore />
            </template>
          </VButton>
        </div>
        <template #popper>
          <VDropdownItem @click="handleOpenEditingModal">
            {{ $t("core.common.buttons.edit") }}
          </VDropdownItem>
          <VDropdownItem @click="handleOpenCreateByParentModal">
            {{ $t("core.post_category.operations.add_sub_category.button") }}
          </VDropdownItem>
          <VDropdownItem type="danger" @click="handleDelete">
            {{ $t("core.common.buttons.delete") }}
          </VDropdownItem>
        </template>
      </VDropdown>
    </div>

    <CategoryEditingModal
      v-if="editingModal"
      :category="selectedCategory"
      :parent-category="selectedParentCategory"
      @close="onEditingModalClose"
    />
  </div>
</template>
