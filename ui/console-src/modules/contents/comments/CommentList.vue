<script lang="ts" setup>
import BatchOperationItems from "@console/components/batch-operations/BatchOperationItems.vue";
import { useBatchOperationExtensionPoint } from "@console/composables/use-batch-operation-extension-point";
import type { CommentStatusCounts, ListedComment } from "@halo-dev/api-client";
import { consoleApiClient, coreApiClient } from "@halo-dev/api-client";
import {
  Dialog,
  IconCheck,
  IconDeleteBin,
  IconMessage,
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
  type SegmentedControlOption,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { useQuery } from "@tanstack/vue-query";
import { useDebounce } from "@vueuse/core";
import { useRouteQuery } from "@vueuse/router";
import { chunk } from "es-toolkit";
import { computed, onBeforeUnmount, provide, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import UserFilterDropdown from "@/components/filter/UserFilterDropdown.vue";
import CommentListItem from "./components/CommentListItem.vue";
import useCommentsFetch from "./composables/use-comments-fetch";
import {
  commentContentProviderKey,
  useContentProviderExtensionPoint,
} from "./composables/use-content-provider-extension-point";

const { t } = useI18n();

const { data: commentContentProvider } = useContentProviderExtensionPoint();
provide(commentContentProviderKey, commentContentProvider);

const canManageComments = computed(() =>
  utils.permission.has(["system:comments:manage"])
);

// Filters
const page = useRouteQuery<number>("page", 1, {
  transform: Number,
});
const size = useRouteQuery<number>("size", 20, {
  transform: Number,
});
const keyword = useRouteQuery<string>("keyword", "");
const debouncedKeyword = useDebounce(keyword, 300);
const selectedApprovedStatus = useRouteQuery<string | undefined>("approved");
const selectedSort = useRouteQuery<string | undefined>("sort");
const selectedUser = useRouteQuery<string | undefined>("user");

const selectedStatusTab = computed({
  get: () => {
    if (selectedApprovedStatus.value === "true") {
      return "approved";
    }

    if (selectedApprovedStatus.value === "false") {
      return "pending";
    }

    return "all";
  },
  set: (value: string | number) => {
    if (value === "approved") {
      selectedApprovedStatus.value = "true";
      return;
    }

    if (value === "pending") {
      selectedApprovedStatus.value = "false";
      return;
    }

    selectedApprovedStatus.value = undefined;
  },
});

watch(
  () => [
    selectedApprovedStatus.value,
    selectedSort.value,
    selectedUser.value,
    keyword.value,
  ],
  () => {
    page.value = 1;
  }
);

const {
  data: comments,
  isLoading,
  isFetching,
  refetch,
} = useCommentsFetch(
  "core:comments",
  page,
  size,
  selectedApprovedStatus,
  selectedSort,
  selectedUser,
  keyword
);

const INITIAL_RENDER_BATCH_SIZE = 10;
const RENDER_BATCH_SIZE = 20;

const renderedCommentCount = ref(0);
let renderFrame: number | undefined;

function cancelPendingRender() {
  if (renderFrame === undefined) {
    return;
  }

  cancelAnimationFrame(renderFrame);
  renderFrame = undefined;
}

watch(
  () => comments.value?.items,
  (items) => {
    cancelPendingRender();

    if (!items?.length) {
      renderedCommentCount.value = 0;
      return;
    }

    renderedCommentCount.value =
      renderedCommentCount.value === 0
        ? Math.min(INITIAL_RENDER_BATCH_SIZE, items.length)
        : Math.min(renderedCommentCount.value, items.length);

    const renderNextBatch = () => {
      const nextCount = Math.min(
        renderedCommentCount.value + RENDER_BATCH_SIZE,
        items.length
      );

      if (nextCount <= renderedCommentCount.value) {
        renderFrame = undefined;
        return;
      }

      renderedCommentCount.value = nextCount;

      if (nextCount < items.length) {
        renderFrame = requestAnimationFrame(renderNextBatch);
      } else {
        renderFrame = undefined;
      }
    };

    if (renderedCommentCount.value < items.length) {
      renderFrame = requestAnimationFrame(renderNextBatch);
    }
  },
  { immediate: true }
);

const renderedComments = computed(() => {
  return comments.value?.items.slice(0, renderedCommentCount.value) ?? [];
});

onBeforeUnmount(cancelPendingRender);

const { data: statusCounts, refetch: refetchStatusCounts } =
  useQuery<CommentStatusCounts>({
    // Nested under the list query key so that invalidating "core:comments"
    // after approving, replying to or deleting a comment also refreshes the
    // status counts.
    queryKey: [
      "core:comments",
      "status-counts",
      selectedUser,
      debouncedKeyword,
    ],
    queryFn: async () => {
      const { data } =
        await consoleApiClient.content.comment.getCommentStatusCounts({
          keyword: debouncedKeyword.value,
          ownerName: selectedUser.value,
          ownerKind: selectedUser.value ? "User" : undefined,
        });

      return data;
    },
    staleTime: 30_000,
  });

const statusTabItems = computed<SegmentedControlOption<string>[]>(() => [
  {
    label: t("core.common.filters.item_labels.all"),
    value: "all",
    badge: statusCounts.value?.all,
  },
  {
    label: t("core.comment.filters.status.items.approved"),
    value: "approved",
    badge: statusCounts.value?.approved,
  },
  {
    label: t("core.comment.filters.status.items.pending_review"),
    value: "pending",
    badge: statusCounts.value?.pending,
  },
]);

const hasActiveFilters = computed(
  () =>
    !!selectedApprovedStatus.value ||
    !!selectedSort.value ||
    !!selectedUser.value ||
    !!keyword.value.trim()
);

function resetAllFilters() {
  selectedApprovedStatus.value = undefined;
  selectedSort.value = undefined;
  selectedUser.value = undefined;
  keyword.value = "";
}

function refreshList() {
  return Promise.all([refetch(), refetchStatusCounts()]);
}

// Selection
const selectedCommentNames = ref<string[]>([]);

watch(
  () => comments.value?.items,
  (items) => {
    if (!items || !selectedCommentNames.value.length) {
      return;
    }

    const visibleNames = new Set(
      items.map((item) => item.comment.metadata.name)
    );
    const next = selectedCommentNames.value.filter((name) =>
      visibleNames.has(name)
    );

    if (next.length !== selectedCommentNames.value.length) {
      selectedCommentNames.value = next;
    }
  }
);

const handleSelectAllChange = (checked: boolean) => {
  if (checked) {
    selectedCommentNames.value =
      comments.value?.items.map((comment) => {
        return comment.comment.metadata.name;
      }) || [];
  } else {
    selectedCommentNames.value = [];
  }
};

const isSelection = (comment: ListedComment) => {
  return selectedCommentNames.value.includes(comment.comment.metadata.name);
};

const selectedComments = computed(() =>
  (comments.value?.items || []).filter((comment) =>
    selectedCommentNames.value.includes(comment.comment.metadata.name)
  )
);

const { data: batchOperations, context: batchOperationContext } =
  useBatchOperationExtensionPoint({
    extensionPoint: "comment:list:batch-operation:create",
    items: selectedComments,
    selectionKey: selectedCommentNames,
    refresh: refreshList,
    clearSelection: () => (selectedCommentNames.value = []),
  });

const handleDeleteInBatch = async () => {
  Dialog.warning({
    title: t("core.comment.operations.delete_comment_in_batch.title"),
    description: t(
      "core.comment.operations.delete_comment_in_batch.description"
    ),
    confirmType: "danger",
    onConfirm: async () => {
      try {
        const commentChunk = chunk(selectedCommentNames.value, 5);

        for (const item of commentChunk) {
          await Promise.all(
            item.map((name) => {
              return coreApiClient.content.comment.deleteComment({
                name,
              });
            })
          );
        }

        selectedCommentNames.value = [];

        Toast.success(t("core.common.toast.delete_success"));
      } catch (e) {
        console.error("Failed to delete comments", e);
      } finally {
        refreshList();
      }
    },
  });
};

const handleApproveInBatch = async () => {
  Dialog.warning({
    title: t("core.comment.operations.approve_comment_in_batch.title"),
    onConfirm: async () => {
      try {
        const commentsToUpdate = comments.value?.items.filter((comment) => {
          return (
            selectedCommentNames.value.includes(
              comment.comment.metadata.name
            ) && !comment.comment.spec.approved
          );
        });

        if (!commentsToUpdate?.length) {
          return;
        }

        const commentChunk = chunk(commentsToUpdate, 5);

        for (const item of commentChunk) {
          await Promise.all(
            item.map((comment) => {
              return coreApiClient.content.comment.patchComment({
                name: comment.comment.metadata.name,
                jsonPatchInner: [
                  {
                    op: "add",
                    path: "/spec/approved",
                    value: true,
                  },
                  {
                    op: "add",
                    path: "/spec/approvedTime",
                    value: new Date().toISOString(),
                  },
                ],
              });
            })
          );
        }

        selectedCommentNames.value = [];

        Toast.success(t("core.common.toast.operation_success"));
      } catch (e) {
        console.error("Failed to approve comments in batch", e);
      } finally {
        refreshList();
      }
    },
  });
};
</script>
<template>
  <VPageShell>
    <template #header>
      <VPageHeader :title="$t('core.comment.title')">
        <template #icon>
          <IconMessage />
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
            :selectable="canManageComments"
            :selected-count="selectedCommentNames.length"
            :item-count="comments?.items.length || 0"
            :refreshing="isFetching"
            batch-actions-placement="action-bar"
            @select-all-change="handleSelectAllChange"
            @clear-filters="resetAllFilters"
            @clear-selection="selectedCommentNames = []"
            @refresh="refreshList"
          >
            <template #search>
              <SearchInput v-model="keyword" />
            </template>
            <template #filters>
              <HasPermission :permissions="['system:users:view']">
                <UserFilterDropdown
                  v-model="selectedUser"
                  :label="$t('core.comment.filters.owner.label')"
                />
              </HasPermission>
              <VFilterDropdown
                v-model="selectedSort"
                :label="$t('core.common.filters.labels.sort')"
                show-clear-option
                :clear-label="t('core.common.filters.item_labels.default')"
                :options="[
                  {
                    label: t(
                      'core.comment.filters.sort.items.last_reply_time_desc'
                    ),
                    value: 'status.lastReplyTime,desc',
                  },
                  {
                    label: t(
                      'core.comment.filters.sort.items.last_reply_time_asc'
                    ),
                    value: 'status.lastReplyTime,asc',
                  },
                  {
                    label: t(
                      'core.comment.filters.sort.items.reply_count_desc'
                    ),
                    value: 'status.replyCount,desc',
                  },
                  {
                    label: t('core.comment.filters.sort.items.reply_count_asc'),
                    value: 'status.replyCount,asc',
                  },
                  {
                    label: t(
                      'core.comment.filters.sort.items.create_time_desc'
                    ),
                    value: 'metadata.creationTimestamp,desc',
                  },
                  {
                    label: t('core.comment.filters.sort.items.create_time_asc'),
                    value: 'metadata.creationTimestamp,asc',
                  },
                ]"
              />
            </template>
            <template #batchActions>
              <VButton
                color="primary"
                variant="soft"
                @click="handleApproveInBatch"
              >
                <template #icon>
                  <IconCheck />
                </template>
                {{
                  $t("core.comment.operations.approve_comment_in_batch.button")
                }}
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
        <Transition v-else-if="!comments?.items.length" appear name="fade">
          <VEmpty
            :message="
              hasActiveFilters
                ? $t('core.comment.empty.filtered.message')
                : $t('core.comment.empty.message')
            "
            :title="
              hasActiveFilters
                ? $t('core.comment.empty.filtered.title')
                : $t('core.comment.empty.title')
            "
          >
            <template #actions>
              <VButton
                v-if="hasActiveFilters"
                color="primary"
                @click="resetAllFilters"
              >
                {{ $t("core.comment.empty.clear_filters") }}
              </VButton>
              <VButton v-else @click="refreshList">
                {{ $t("core.common.buttons.refresh") }}
              </VButton>
            </template>
          </VEmpty>
        </Transition>
        <Transition v-else appear name="fade">
          <VEntityContainer>
            <CommentListItem
              v-for="comment in renderedComments"
              :key="comment.comment.metadata.name"
              :comment="comment"
              :is-selected="isSelection(comment)"
              :default-expand-replies="selectedApprovedStatus === 'false'"
            >
              <template #checkbox>
                <input
                  v-model="selectedCommentNames"
                  :value="comment?.comment?.metadata.name"
                  name="comment-checkbox"
                  type="checkbox"
                />
              </template>
            </CommentListItem>
          </VEntityContainer>
        </Transition>

        <template #footer>
          <VPagination
            v-model:page="page"
            v-model:size="size"
            :total="comments?.total || 0"
            :size-options="[20, 30, 50, 100]"
          />
        </template>
      </VCard>
    </div>
  </VPageShell>
</template>
