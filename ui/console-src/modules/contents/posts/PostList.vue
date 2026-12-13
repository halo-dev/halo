<script lang="ts" setup>
import BatchOperationItems from "@console/components/batch-operations/BatchOperationItems.vue";
import { useBatchOperationExtensionPoint } from "@console/composables/use-batch-operation-extension-point";
import type { ListedPost, Post, PostStatusCounts } from "@halo-dev/api-client";
import { consoleApiClient, coreApiClient } from "@halo-dev/api-client";
import {
  Dialog,
  IconAddCircle,
  IconArrowLeft,
  IconArrowRight,
  IconBookRead,
  IconDeleteBin,
  IconListSettings,
  IconSendPlaneFill,
  IconStopCircle,
  Toast,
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
  VSegmentedControl,
  VSpace,
  type SegmentedControlOption,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { useQuery } from "@tanstack/vue-query";
import { useDebounce } from "@vueuse/core";
import { useRouteQuery } from "@vueuse/router";
import { chunk } from "es-toolkit";
import type { Ref } from "vue";
import { computed, provide, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import CategoryFilterDropdown from "@/components/filter/CategoryFilterDropdown.vue";
import TagFilterDropdown from "@/components/filter/TagFilterDropdown.vue";
import UserFilterDropdown from "@/components/filter/UserFilterDropdown.vue";
import { postLabels } from "@/constants/labels";
import PostBatchSettingModal from "./components/PostBatchSettingModal.vue";
import PostListItem from "./components/PostListItem.vue";
import PostSettingModal from "./components/PostSettingModal.vue";

const { t } = useI18n();

const settingModal = ref(false);
const selectedPost = ref<Post>();
const selectedPostNames = ref<string[]>([]);
const canManagePosts = computed(() =>
  utils.permission.has(["system:posts:manage"])
);

provide<Ref<string[]>>("selectedPostNames", selectedPostNames);

// Filters
const page = useRouteQuery<number>("page", 1, {
  transform: Number,
});
const size = useRouteQuery<number>("size", 20, {
  transform: Number,
});
const selectedVisible = useRouteQuery<
  "PUBLIC" | "INTERNAL" | "PRIVATE" | undefined
>("visible");
type PostPublishStatus = "published" | "draft" | "scheduled";

const publishStatusQuery = useRouteQuery<string | undefined>("status");
const selectedPublishStatus = computed<PostPublishStatus | undefined>({
  get: () => {
    const value = publishStatusQuery.value;

    if (!value) {
      return undefined;
    }

    if (value === "published" || value === "draft" || value === "scheduled") {
      return value;
    }

    // Keep old bookmarked URLs working. The status query used to store a raw
    // label selector instead of a stable tab value.
    if (value.includes(`${postLabels.SCHEDULING_PUBLISH}=true`)) {
      return "scheduled";
    }

    if (value.includes(`${postLabels.PUBLISHED}=true`)) {
      return "published";
    }

    if (value.includes(`${postLabels.PUBLISHED}=false`)) {
      return "draft";
    }

    return undefined;
  },
  set: (value) => {
    publishStatusQuery.value = value;
  },
});
const selectedSort = useRouteQuery<string | undefined>("sort");
const selectedCategory = useRouteQuery<string | undefined>("category");
const selectedTag = useRouteQuery<string | undefined>("tag");
const selectedContributor = useRouteQuery<string | undefined>("contributor");
const keyword = useRouteQuery<string>("keyword", "");
const debouncedKeyword = useDebounce(keyword, 300);

const selectedStatusTab = computed({
  get: () => selectedPublishStatus.value ?? "all",
  set: (value: string | number) => {
    selectedPublishStatus.value =
      value === "all"
        ? undefined
        : (value as "published" | "draft" | "scheduled");
  },
});
const total = ref(0);
const hasPrevious = ref(false);
const hasNext = ref(false);

const sortOptions = computed(() => [
  {
    label: t("core.post.filters.sort.items.publish_time_desc"),
    value: "spec.publishTime,desc",
  },
  {
    label: t("core.post.filters.sort.items.publish_time_asc"),
    value: "spec.publishTime,asc",
  },
  {
    label: t("core.post.filters.sort.items.create_time_desc"),
    value: "metadata.creationTimestamp,desc",
  },
  {
    label: t("core.post.filters.sort.items.create_time_asc"),
    value: "metadata.creationTimestamp,asc",
  },
  {
    label: t("core.post.filters.sort.items.last_modify_time_desc"),
    value: "status.lastModifyTime,desc",
  },
  {
    label: t("core.post.filters.sort.items.last_modify_time_asc"),
    value: "status.lastModifyTime,asc",
  },
  {
    label: t("core.post.filters.sort.items.visit_desc"),
    value: "stats.visit,desc",
  },
  {
    label: t("core.post.filters.sort.items.comment_desc"),
    value: "stats.totalComment,desc",
  },
]);

function buildListSelectors() {
  const labelSelector: string[] = [`${postLabels.DELETED}=false`];
  const fieldSelector: string[] = [];

  if (selectedCategory.value) {
    fieldSelector.push(`spec.categories=${selectedCategory.value}`);
  }

  if (selectedTag.value) {
    fieldSelector.push(`spec.tags=${selectedTag.value}`);
  }

  if (selectedContributor.value) {
    fieldSelector.push(`status.contributors=${selectedContributor.value}`);
  }

  if (selectedVisible.value) {
    fieldSelector.push(`spec.visible=${selectedVisible.value}`);
  }

  return { labelSelector, fieldSelector };
}

watch(
  () => [
    selectedVisible.value,
    selectedPublishStatus.value,
    selectedSort.value,
    selectedCategory.value,
    selectedTag.value,
    selectedContributor.value,
    keyword.value,
  ],
  () => {
    page.value = 1;
  }
);

const {
  data: posts,
  isLoading,
  isFetching,
  refetch,
} = useQuery<ListedPost[]>({
  queryKey: [
    "posts",
    page,
    size,
    selectedCategory,
    selectedTag,
    selectedContributor,
    selectedPublishStatus,
    selectedVisible,
    selectedSort,
    keyword,
  ],
  queryFn: async () => {
    const { labelSelector, fieldSelector } = buildListSelectors();

    if (selectedPublishStatus.value === "published") {
      labelSelector.push(`${postLabels.PUBLISHED}=true`);
    } else if (selectedPublishStatus.value === "draft") {
      labelSelector.push(`${postLabels.PUBLISHED}=false`);
      labelSelector.push(`${postLabels.SCHEDULING_PUBLISH}!=true`);
    } else if (selectedPublishStatus.value === "scheduled") {
      labelSelector.push(`${postLabels.SCHEDULING_PUBLISH}=true`);
    }

    const { data } = await consoleApiClient.content.post.listPosts({
      labelSelector,
      fieldSelector,
      page: page.value,
      size: size.value,
      sort: selectedSort.value ? [selectedSort.value] : undefined,
      keyword: keyword.value,
    });

    total.value = data.total;
    hasNext.value = data.hasNext;
    hasPrevious.value = data.hasPrevious;

    return data.items;
  },
  refetchInterval: (data) => {
    const hasDeletingPost = data?.some((post) => post.post.spec.deleted);

    if (hasDeletingPost) {
      return 1000;
    }

    const hasPublishingPost = data?.some((post) => {
      const { spec, metadata } = post.post;
      return (
        metadata.labels?.[postLabels.PUBLISHED] !== spec.publish + "" &&
        metadata.labels?.[postLabels.SCHEDULING_PUBLISH] !== "true"
      );
    });

    if (hasPublishingPost) {
      return 1000;
    }

    const hasCancelingPublishPost = data?.some((post) => {
      const { spec, metadata } = post.post;
      return (
        !spec.publish &&
        (metadata.labels?.[postLabels.PUBLISHED] === "true" ||
          metadata.labels?.[postLabels.SCHEDULING_PUBLISH] === "true")
      );
    });

    return hasCancelingPublishPost ? 1000 : false;
  },
});

const { data: statusCounts, refetch: refetchStatusCounts } =
  useQuery<PostStatusCounts>({
    // Nested under the list query key so that invalidating "posts" after
    // publishing or deleting a post also refreshes the status counts.
    queryKey: [
      "posts",
      "status-counts",
      selectedVisible,
      selectedCategory,
      selectedTag,
      selectedContributor,
      debouncedKeyword,
    ],
    queryFn: async () => {
      const { labelSelector, fieldSelector } = buildListSelectors();

      const { data } = await consoleApiClient.content.post.getPostStatusCounts({
        labelSelector,
        fieldSelector,
        keyword: debouncedKeyword.value,
      });

      return data;
    },
    staleTime: 30_000,
  });

function refreshList() {
  return Promise.all([refetch(), refetchStatusCounts()]);
}

const statusTabItems = computed<SegmentedControlOption<string>[]>(() => [
  {
    label: t("core.common.filters.item_labels.all"),
    value: "all",
    badge: statusCounts.value?.all,
  },
  {
    label: t("core.post.filters.status.items.published"),
    value: "published",
    badge: statusCounts.value?.published,
  },
  {
    label: t("core.post.filters.status.items.draft"),
    value: "draft",
    badge: statusCounts.value?.draft,
  },
  {
    label: t("core.post.filters.status.items.scheduling"),
    value: "scheduled",
    badge: statusCounts.value?.scheduled,
  },
]);

const hasActiveFilters = computed(
  () =>
    !!selectedPublishStatus.value ||
    !!selectedVisible.value ||
    !!selectedCategory.value ||
    !!selectedTag.value ||
    !!selectedContributor.value ||
    !!selectedSort.value ||
    !!keyword.value.trim()
);

function resetAllFilters() {
  selectedSort.value = undefined;
  selectedPublishStatus.value = undefined;
  selectedVisible.value = undefined;
  selectedCategory.value = undefined;
  selectedTag.value = undefined;
  selectedContributor.value = undefined;
  keyword.value = "";
}

const handleOpenSettingModal = async (post: Post) => {
  const { data } = await coreApiClient.content.post.getPost({
    name: post.metadata.name,
  });
  selectedPost.value = data;
  settingModal.value = true;
};

const onSettingModalClose = () => {
  selectedPost.value = undefined;
  settingModal.value = false;
  refreshList();
};

const handleSelectPrevious = async () => {
  if (!posts.value) return;

  const index = posts.value.findIndex(
    (post) => post.post.metadata.name === selectedPost.value?.metadata.name
  );

  if (index > 0) {
    const { data: previousPost } = await coreApiClient.content.post.getPost({
      name: posts.value[index - 1].post.metadata.name,
    });
    selectedPost.value = previousPost;
    return;
  }
  if (index === 0 && hasPrevious.value) {
    page.value--;
    await refetch();
    selectedPost.value = posts.value[posts.value.length - 1].post;
  }
};

const handleSelectNext = async () => {
  if (!posts.value) return;

  const index = posts.value.findIndex(
    (post) => post.post.metadata.name === selectedPost.value?.metadata.name
  );
  if (index < posts.value.length - 1) {
    const { data: nextPost } = await coreApiClient.content.post.getPost({
      name: posts.value[index + 1].post.metadata.name,
    });
    selectedPost.value = nextPost;
    return;
  }
  if (index === posts.value.length - 1 && hasNext) {
    page.value++;
    await refetch();
    selectedPost.value = posts.value[0].post;
  }
};

const checkSelection = (post: Post) => {
  return (
    post.metadata.name === selectedPost.value?.metadata.name ||
    selectedPostNames.value.includes(post.metadata.name)
  );
};

watch(
  () => posts.value,
  (items) => {
    if (!items || !selectedPostNames.value.length) {
      return;
    }

    const visibleNames = new Set(items.map((item) => item.post.metadata.name));
    const next = selectedPostNames.value.filter((name) =>
      visibleNames.has(name)
    );

    if (next.length !== selectedPostNames.value.length) {
      selectedPostNames.value = next;
    }
  }
);

const handleSelectAllChange = (checked: boolean) => {
  if (checked) {
    selectedPostNames.value =
      posts.value?.map((post) => {
        return post.post.metadata.name;
      }) || [];
  } else {
    selectedPostNames.value = [];
  }
};

const selectedPosts = computed(() =>
  (posts.value || []).filter((post) =>
    selectedPostNames.value.includes(post.post.metadata.name)
  )
);

const { data: batchOperations, context: batchOperationContext } =
  useBatchOperationExtensionPoint({
    extensionPoint: "post:list:batch-operation:create",
    items: selectedPosts,
    selectionKey: selectedPostNames,
    refresh: refreshList,
    clearSelection: () => (selectedPostNames.value = []),
  });

const handleDeleteInBatch = async () => {
  Dialog.warning({
    title: t("core.post.operations.delete_in_batch.title"),
    description: t("core.post.operations.delete_in_batch.description"),
    confirmType: "danger",
    onConfirm: async () => {
      const chunks = chunk(selectedPostNames.value, 5);

      for (const chunk of chunks) {
        await Promise.all(
          chunk.map((name) => {
            return consoleApiClient.content.post.recyclePost({
              name,
            });
          })
        );
      }

      await refreshList();
      selectedPostNames.value = [];

      Toast.success(t("core.common.toast.delete_success"));
    },
  });
};

const handlePublishInBatch = async () => {
  Dialog.info({
    title: t("core.post.operations.publish_in_batch.title"),
    description: t("core.post.operations.publish_in_batch.description"),
    onConfirm: async () => {
      const chunks = chunk(selectedPostNames.value, 5);

      for (const chunk of chunks) {
        await Promise.all(
          chunk.map((name) => {
            return consoleApiClient.content.post.publishPost({ name });
          })
        );
      }

      await refreshList();
      selectedPostNames.value = [];

      Toast.success(t("core.common.toast.publish_success"));
    },
  });
};

const handleCancelPublishInBatch = async () => {
  Dialog.warning({
    title: t("core.post.operations.cancel_publish_in_batch.title"),
    description: t("core.post.operations.cancel_publish_in_batch.description"),
    onConfirm: async () => {
      const chunks = chunk(selectedPostNames.value, 5);

      for (const chunk of chunks) {
        await Promise.all(
          chunk.map((name) => {
            return consoleApiClient.content.post.unpublishPost({ name });
          })
        );
      }

      await refreshList();
      selectedPostNames.value = [];

      Toast.success(t("core.common.toast.cancel_publish_success"));
    },
  });
};

// Batch settings
const batchSettingModalVisible = ref(false);
const batchSettingPosts = ref<ListedPost[]>([]);

function handleOpenBatchSettingModal() {
  batchSettingPosts.value = selectedPostNames.value
    .map((name) =>
      posts.value?.find((post) => post.post.metadata.name === name)
    )
    .filter((post): post is ListedPost => Boolean(post));

  if (!batchSettingPosts.value.length) {
    return;
  }

  batchSettingModalVisible.value = true;
}

function onBatchSettingModalClose() {
  batchSettingModalVisible.value = false;
  batchSettingPosts.value = [];
}
</script>
<template>
  <PostSettingModal
    v-if="settingModal"
    :post="selectedPost"
    @close="onSettingModalClose"
  >
    <template #actions>
      <VButton
        :label="$t('core.common.buttons.previous')"
        variant="ghost"
        shape="circle"
        size="sm"
        @click="handleSelectPrevious"
      >
        <template #icon>
          <IconArrowLeft />
        </template>
      </VButton>
      <VButton
        :label="$t('core.common.buttons.next')"
        variant="ghost"
        shape="circle"
        size="sm"
        @click="handleSelectNext"
      >
        <template #icon>
          <IconArrowRight />
        </template>
      </VButton>
    </template>
  </PostSettingModal>
  <PostBatchSettingModal
    v-if="batchSettingModalVisible"
    :posts="batchSettingPosts"
    @close="onBatchSettingModalClose"
  />
  <VPageShell>
    <template #header>
      <VPageHeader :title="$t('core.post.title')">
        <template #icon>
          <IconBookRead />
        </template>
        <template #actions>
          <VButton
            v-permission="['system:posts:manage']"
            :route="{ name: 'PostEditor' }"
            color="primary"
          >
            <template #icon>
              <IconAddCircle />
            </template>
            {{ $t("core.common.buttons.new") }}
          </VButton>
        </template>
      </VPageHeader>
    </template>

    <div class="flex flex-col gap-4">
      <div class="overflow-x-auto">
        <VSegmentedControl
          v-model="selectedStatusTab"
          :aria-label="$t('core.common.filters.labels.status')"
          :options="statusTabItems"
        />
      </div>
      <VCard flush>
        <template #toolbar>
          <VListToolbar
            :selectable="canManagePosts"
            :selected-count="selectedPostNames.length"
            :item-count="posts?.length || 0"
            :refreshing="isFetching"
            batch-actions-placement="action-bar"
            @select-all-change="handleSelectAllChange"
            @clear-filters="resetAllFilters"
            @clear-selection="selectedPostNames = []"
            @refresh="refreshList"
          >
            <template #search>
              <SearchInput v-model="keyword" />
            </template>
            <template #filters>
              <VFilterDropdown
                v-model="selectedVisible"
                :label="$t('core.post.filters.visible.label')"
                show-clear-option
                :clear-label="t('core.common.filters.item_labels.all')"
                :options="[
                  {
                    label: t('core.post.filters.visible.items.public'),
                    value: 'PUBLIC',
                  },
                  {
                    label: t('core.post.filters.visible.items.private'),
                    value: 'PRIVATE',
                  },
                ]"
              />
              <CategoryFilterDropdown
                v-model="selectedCategory"
                :label="$t('core.post.filters.category.label')"
              />
              <TagFilterDropdown
                v-model="selectedTag"
                :label="$t('core.post.filters.tag.label')"
              />
              <HasPermission :permissions="['system:users:view']">
                <UserFilterDropdown
                  v-model="selectedContributor"
                  :label="$t('core.post.filters.author.label')"
                />
              </HasPermission>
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
                color="primary"
                variant="soft"
                @click="handlePublishInBatch"
              >
                <template #icon>
                  <IconSendPlaneFill />
                </template>
                {{ $t("core.common.buttons.publish") }}
              </VButton>
              <VButton variant="ghost" @click="handleCancelPublishInBatch">
                <template #icon>
                  <IconStopCircle />
                </template>
                {{ $t("core.common.buttons.cancel_publish") }}
              </VButton>
              <VButton variant="ghost" @click="handleOpenBatchSettingModal">
                <template #icon>
                  <IconListSettings />
                </template>
                {{ $t("core.post.operations.batch_setting.button") }}
              </VButton>
              <VButton
                color="danger"
                variant="ghost"
                @click="handleDeleteInBatch"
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
        <Transition v-else-if="!posts?.length" appear name="fade">
          <VEmpty
            :message="
              hasActiveFilters
                ? $t('core.post.empty.filtered.message')
                : $t('core.post.empty.message')
            "
            :title="
              hasActiveFilters
                ? $t('core.post.empty.filtered.title')
                : $t('core.post.empty.title')
            "
          >
            <template #actions>
              <VSpace>
                <VButton
                  v-if="hasActiveFilters"
                  color="primary"
                  @click="resetAllFilters"
                >
                  {{ $t("core.post.empty.clear_filters") }}
                </VButton>
                <VButton
                  v-else
                  v-permission="['system:posts:manage']"
                  :route="{ name: 'PostEditor' }"
                  color="primary"
                >
                  <template #icon>
                    <IconAddCircle />
                  </template>
                  {{ $t("core.common.buttons.new") }}
                </VButton>
                <VButton @click="refreshList">
                  {{ $t("core.common.buttons.refresh") }}
                </VButton>
              </VSpace>
            </template>
          </VEmpty>
        </Transition>
        <Transition v-else appear name="fade">
          <VEntityContainer>
            <PostListItem
              v-for="post in posts"
              :key="post.post.metadata.name"
              :post="post"
              :is-selected="checkSelection(post.post)"
              @open-setting-modal="handleOpenSettingModal"
            />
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
    </div>
  </VPageShell>
</template>
