<script lang="ts" setup>
import type { ListedPost, Post } from "@halo-dev/api-client";
import { consoleApiClient, coreApiClient } from "@halo-dev/api-client";
import {
  Dialog,
  IconAddCircle,
  IconArrowLeft,
  IconArrowRight,
  IconBookRead,
  IconRefreshLine,
  Toast,
  VButton,
  VCard,
  VEmpty,
  VEntityContainer,
  VFilterBar,
  VFilterDropdown,
  VLoading,
  VPageShell,
  VPageHeader,
  VPagination,
  VSegmentedControl,
  VSpace,
  type SegmentedControlOption,
} from "@halo-dev/components";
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
const checkedAll = ref(false);
const selectedPostNames = ref<string[]>([]);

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

interface PostStatusCounts {
  all: number;
  published: number;
  draft: number;
  scheduled: number;
}

const { data: statusCounts, refetch: refetchStatusCounts } =
  useQuery<PostStatusCounts>({
    queryKey: [
      "post-status-counts",
      selectedVisible,
      selectedCategory,
      selectedTag,
      selectedContributor,
      debouncedKeyword,
    ],
    queryFn: async () => {
      const countByStatus = async (status: PostPublishStatus | "all") => {
        const { labelSelector, fieldSelector } = buildListSelectors();

        if (status === "published") {
          labelSelector.push(`${postLabels.PUBLISHED}=true`);
        } else if (status === "draft") {
          labelSelector.push(`${postLabels.PUBLISHED}=false`);
          labelSelector.push(`${postLabels.SCHEDULING_PUBLISH}!=true`);
        } else if (status === "scheduled") {
          labelSelector.push(`${postLabels.SCHEDULING_PUBLISH}=true`);
        }

        const { data } = await consoleApiClient.content.post.listPosts({
          labelSelector,
          fieldSelector,
          page: 1,
          size: 1,
          keyword: debouncedKeyword.value,
        });

        return data.total;
      };

      const [all, published, draft, scheduled] = await Promise.all([
        countByStatus("all"),
        countByStatus("published"),
        countByStatus("draft"),
        countByStatus("scheduled"),
      ]);

      return {
        all,
        published,
        draft,
        scheduled,
      };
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
    count: statusCounts.value?.all,
  },
  {
    label: t("core.post.filters.status.items.published"),
    value: "published",
    count: statusCounts.value?.published,
  },
  {
    label: t("core.post.filters.status.items.draft"),
    value: "draft",
    count: statusCounts.value?.draft,
  },
  {
    label: t("core.post.filters.status.items.scheduling"),
    value: "scheduled",
    count: statusCounts.value?.scheduled,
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

const handleCheckAllChange = (e: Event) => {
  const { checked } = e.target as HTMLInputElement;

  if (checked) {
    selectedPostNames.value =
      posts.value?.map((post) => {
        return post.post.metadata.name;
      }) || [];
  } else {
    selectedPostNames.value = [];
  }
};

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
  batchSettingPosts.value = selectedPostNames.value.map((name) => {
    return posts.value?.find((post) => post.post.metadata.name === name);
  }) as ListedPost[];

  batchSettingModalVisible.value = true;
}

function onBatchSettingModalClose() {
  batchSettingModalVisible.value = false;
  batchSettingPosts.value = [];
}

watch(
  () => selectedPostNames.value,
  (newValue) => {
    checkedAll.value = newValue.length === posts.value?.length;
  }
);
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
          <div
            class="relative flex min-w-0 flex-nowrap items-center gap-2 lg:gap-3"
          >
            <div
              v-permission="['system:posts:manage']"
              class="flex shrink-0 items-center"
            >
              <input
                v-model="checkedAll"
                type="checkbox"
                @change="handleCheckAllChange"
              />
            </div>
            <div class="flex min-w-0 flex-1 items-center">
              <SearchInput v-if="!selectedPostNames.length" v-model="keyword" />
              <VSpace v-else>
                <VButton @click="handlePublishInBatch">
                  {{ $t("core.common.buttons.publish") }}
                </VButton>
                <VButton @click="handleCancelPublishInBatch">
                  {{ $t("core.common.buttons.cancel_publish") }}
                </VButton>
                <VButton @click="handleOpenBatchSettingModal">
                  {{ $t("core.post.operations.batch_setting.button") }}
                </VButton>
                <VButton color="danger" @click="handleDeleteInBatch">
                  {{ $t("core.common.buttons.delete") }}
                </VButton>
              </VSpace>
            </div>
            <div class="flex shrink-0 items-center gap-1 sm:gap-2">
              <VFilterBar class="min-w-0" @clear-all="resetAllFilters">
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
              </VFilterBar>
              <VButton
                :label="$t('core.common.buttons.refresh')"
                variant="ghost"
                size="sm"
                @click="refreshList()"
              >
                <template #icon>
                  <IconRefreshLine :class="{ 'animate-spin': isFetching }" />
                </template>
              </VButton>
            </div>
          </div>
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
                <VButton v-if="hasActiveFilters" @click="resetAllFilters">
                  {{ $t("core.post.empty.clear_filters") }}
                </VButton>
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
