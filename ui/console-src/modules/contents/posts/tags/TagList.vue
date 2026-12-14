<script lang="ts" setup>
import BatchOperationItems from "@console/components/batch-operations/BatchOperationItems.vue";
import { useBatchOperationExtensionPoint } from "@console/composables/use-batch-operation-extension-point";
import type { Tag } from "@halo-dev/api-client";
import { coreApiClient } from "@halo-dev/api-client";
import {
  IconAddCircle,
  IconBookRead,
  IconDeleteBin,
  VButton,
  VCard,
  VEmpty,
  VEntityContainer,
  VFilterDropdown,
  VListToolbar,
  VLoading,
  VPageShell,
  VPageHeader,
  VPagination,
  VSpace,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { useRouteQuery } from "@vueuse/router";
import { computed, onMounted, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import TagEditingModal from "./components/TagEditingModal.vue";
import TagListItem from "./components/TagListItem.vue";
import { usePostTag } from "./composables/use-post-tag";

const { t } = useI18n();

const editingModal = ref(false);
const selectedTag = ref<Tag>();

const selectedTagNames = ref<string[]>([]);
const canManageTags = computed(() =>
  utils.permission.has(["system:posts:manage"])
);

const keyword = useRouteQuery<string>("keyword", "");
const page = useRouteQuery<number>("page", 1, {
  transform: Number,
});
const size = useRouteQuery<number>("size", 20, {
  transform: Number,
});
const selectedSort = useRouteQuery<string | undefined>("sort");

const {
  tags,
  total,
  hasNext,
  hasPrevious,
  isLoading,
  isFetching,
  handleFetchTags,
  handleDelete,
  handleDeleteInBatch,
} = usePostTag({
  page,
  size,
  keyword,
  sort: selectedSort,
});

const sortOptions = computed(() => [
  {
    label: t("core.post.tag.filters.sort.items.create_time_desc"),
    value: "metadata.creationTimestamp,desc",
  },
  {
    label: t("core.post.tag.filters.sort.items.create_time_asc"),
    value: "metadata.creationTimestamp,asc",
  },
  {
    label: t("core.post.tag.filters.sort.items.display_name_desc"),
    value: "spec.displayName,desc",
  },
  {
    label: t("core.post.tag.filters.sort.items.display_name_asc"),
    value: "spec.displayName,asc",
  },
  {
    label: t("core.post.tag.filters.sort.items.post_desc"),
    value: "status.postCount,desc",
  },
]);

const hasActiveFilters = computed(
  () => !!selectedSort.value || !!keyword.value?.trim()
);

function resetAllFilters() {
  selectedSort.value = undefined;
  keyword.value = "";
}

const handleOpenEditingModal = (tag?: Tag) => {
  selectedTag.value = tag;
  editingModal.value = true;
};

const handleDeleteTagInBatch = () => {
  handleDeleteInBatch(selectedTagNames.value).then(() => {
    selectedTagNames.value = [];
  });
};

watch(
  () => tags.value,
  (items) => {
    if (!items || !selectedTagNames.value.length) {
      return;
    }

    const visibleNames = new Set(items.map((item) => item.metadata.name));
    const next = selectedTagNames.value.filter((name) =>
      visibleNames.has(name)
    );

    if (next.length !== selectedTagNames.value.length) {
      selectedTagNames.value = next;
    }
  }
);

const handleSelectAllChange = (checked: boolean) => {
  if (checked) {
    selectedTagNames.value = tags.value?.map((tag) => tag.metadata.name) || [];
  } else {
    selectedTagNames.value = [];
  }
};

const selectedTags = computed(() =>
  (tags.value || []).filter((tag) =>
    selectedTagNames.value.includes(tag.metadata.name)
  )
);

const { data: batchOperations, context: batchOperationContext } =
  useBatchOperationExtensionPoint({
    extensionPoint: "tag:list:batch-operation:create",
    items: selectedTags,
    selectionKey: selectedTagNames,
    refresh: handleFetchTags,
    clearSelection: () => (selectedTagNames.value = []),
  });

const handleSelectPrevious = async () => {
  if (!tags.value) return;

  const currentIndex = tags.value.findIndex(
    (tag) => tag.metadata.name === selectedTag.value?.metadata.name
  );

  if (currentIndex > 0) {
    selectedTag.value = tags.value[currentIndex - 1];
    return;
  }

  if (currentIndex === 0 && hasPrevious.value) {
    page.value--;
    await handleFetchTags();
    setTimeout(() => {
      if (!tags.value) return;
      selectedTag.value = tags.value[tags.value.length - 1];
    });
  }
};

const handleSelectNext = async () => {
  if (!tags.value) return;

  if (!selectedTag.value) {
    selectedTag.value = tags.value[0];
    return;
  }
  const currentIndex = tags.value.findIndex(
    (tag) => tag.metadata.name === selectedTag.value?.metadata.name
  );
  if (currentIndex !== tags.value.length - 1) {
    selectedTag.value = tags.value[currentIndex + 1];
  }

  if (currentIndex === tags.value.length - 1 && hasNext.value) {
    page.value++;
    await handleFetchTags();
    setTimeout(() => {
      if (!tags.value) return;
      selectedTag.value = tags.value[0];
    });
  }
};

const onEditingModalClose = () => {
  selectedTag.value = undefined;
  queryName.value = null;
  editingModal.value = false;
  handleFetchTags();
};

const queryName = useRouteQuery("name");

onMounted(async () => {
  if (queryName.value) {
    const { data } = await coreApiClient.content.tag.getTag({
      name: queryName.value as string,
    });
    selectedTag.value = data;
    editingModal.value = true;
  }
});
</script>
<template>
  <TagEditingModal
    v-if="editingModal"
    :tag="selectedTag"
    @close="onEditingModalClose"
    @next="handleSelectNext"
    @previous="handleSelectPrevious"
  />
  <VPageShell>
    <template #header>
      <VPageHeader :title="$t('core.post_tag.title')">
        <template #icon>
          <IconBookRead />
        </template>
        <template #actions>
          <VButton
            v-permission="['system:posts:manage']"
            color="primary"
            @click="editingModal = true"
          >
            <template #icon>
              <IconAddCircle />
            </template>
            {{ $t("core.common.buttons.new") }}
          </VButton>
        </template>
      </VPageHeader>
    </template>

    <VCard flush>
      <template #toolbar>
        <VListToolbar
          :selectable="canManageTags"
          :selected-count="selectedTagNames.length"
          :item-count="tags?.length || 0"
          :refreshing="isFetching"
          batch-actions-placement="action-bar"
          @select-all-change="handleSelectAllChange"
          @clear-filters="resetAllFilters"
          @clear-selection="selectedTagNames = []"
          @refresh="handleFetchTags"
        >
          <template #search>
            <SearchInput v-model="keyword" />
          </template>
          <template #filters>
            <VFilterDropdown
              v-model="selectedSort"
              :label="$t('core.common.filters.labels.sort')"
              show-clear-option
              :clear-label="t('core.common.filters.item_labels.default')"
              :options="sortOptions"
            />
          </template>
          <template #batchActions>
            <VButton
              color="danger"
              variant="soft"
              @click="handleDeleteTagInBatch"
            >
              <template #icon>
                <IconDeleteBin />
              </template>
              {{ $t("core.common.buttons.delete") }}
            </VButton>
            <BatchOperationItems
              :operations="batchOperations || []"
              :context="batchOperationContext"
            />
          </template>
        </VListToolbar>
      </template>
      <VLoading v-if="isLoading" />
      <Transition v-else-if="!tags?.length" appear name="fade">
        <VEmpty
          :message="
            hasActiveFilters
              ? $t('core.post_tag.empty.filtered.message')
              : $t('core.post_tag.empty.message')
          "
          :title="
            hasActiveFilters
              ? $t('core.post_tag.empty.filtered.title')
              : $t('core.post_tag.empty.title')
          "
        >
          <template #actions>
            <VSpace>
              <VButton
                v-if="hasActiveFilters"
                color="primary"
                @click="resetAllFilters"
              >
                {{ $t("core.post_tag.empty.clear_filters") }}
              </VButton>
              <VButton
                v-else
                v-permission="['system:posts:manage']"
                color="primary"
                @click="editingModal = true"
              >
                <template #icon>
                  <IconAddCircle />
                </template>
                {{ $t("core.common.buttons.new") }}
              </VButton>
              <VButton @click="handleFetchTags()">
                {{ $t("core.common.buttons.refresh") }}
              </VButton>
            </VSpace>
          </template>
        </VEmpty>
      </Transition>

      <Transition appear name="fade">
        <VEntityContainer>
          <TagListItem
            v-for="tag in tags"
            :key="tag.metadata.name"
            :tag="tag"
            :is-selected="selectedTag?.metadata.name === tag.metadata.name"
            @editing="handleOpenEditingModal"
            @delete="handleDelete"
          >
            <template #checkbox>
              <input
                v-model="selectedTagNames"
                :value="tag.metadata.name"
                type="checkbox"
              />
            </template>
          </TagListItem>
        </VEntityContainer>
      </Transition>
      <template #footer>
        <VPagination
          v-model:page="page"
          v-model:size="size"
          :total="total"
          :size-options="[20, 30, 50, 100]"
        />
      </template>
    </VCard>
  </VPageShell>
</template>
