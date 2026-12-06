<script lang="ts" setup>
import type { ListedComment } from "@halo-dev/api-client";
import { coreApiClient } from "@halo-dev/api-client";
import {
  Dialog,
  IconCheck,
  IconDeleteBin,
  IconMessage,
  IconRefreshLine,
  Toast,
  VActionBar,
  VButton,
  VCard,
  VEmpty,
  VEntityContainer,
  VFilterDropdown,
  VFilterDropdownGroup,
  VLoading,
  VPageShell,
  VPageHeader,
  VPagination,
  VSpace,
} from "@halo-dev/components";
import { useRouteQuery } from "@vueuse/router";
import { chunk } from "es-toolkit";
import { ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import UserFilterDropdown from "@/components/filter/UserFilterDropdown.vue";
import CommentListItem from "./components/CommentListItem.vue";
import useCommentsFetch from "./composables/use-comments-fetch";

const { t } = useI18n();

const checkAll = ref(false);
const selectedCommentNames = ref<string[]>([]);

const keyword = useRouteQuery<string>("keyword", "");
const selectedApprovedStatus = useRouteQuery<string | undefined>("approved");
const selectedSort = useRouteQuery<string | undefined>("sort");
const selectedUser = useRouteQuery<string | undefined>("user");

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

const page = useRouteQuery<number>("page", 1, {
  transform: Number,
});
const size = useRouteQuery<number>("size", 20, {
  transform: Number,
});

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

// Selection
const handleCheckAllChange = (e: Event) => {
  const { checked } = e.target as HTMLInputElement;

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

watch(
  () => selectedCommentNames.value,
  (newValue) => {
    checkAll.value = newValue.length === comments.value?.items.length;
  }
);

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
        refetch();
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
        refetch();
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

    <VCard flush>
      <template #toolbar>
        <div
          class="relative flex flex-col flex-wrap items-start gap-4 sm:flex-row sm:items-center"
        >
          <div
            v-permission="['system:comments:manage']"
            class="hidden items-center sm:flex"
          >
            <input
              v-model="checkAll"
              type="checkbox"
              @change="handleCheckAllChange"
            />
          </div>
          <div class="flex w-full flex-1 items-center sm:w-auto">
            <SearchInput v-model="keyword" />
          </div>
          <VSpace spacing="sm" wrap>
            <VFilterDropdownGroup
              :clear-label="$t('core.common.buttons.reset')"
              :has-external-filters="!!selectedUser"
              @clear="selectedUser = undefined"
            >
              <VFilterDropdown
                v-model="selectedApprovedStatus"
                :label="$t('core.common.filters.labels.status')"
                show-clear-option
                :clear-label="t('core.common.filters.item_labels.all')"
                :options="[
                  {
                    label: t('core.comment.filters.status.items.approved'),
                    value: 'true',
                  },
                  {
                    label: t(
                      'core.comment.filters.status.items.pending_review'
                    ),
                    value: 'false',
                  },
                ]"
              />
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
            </VFilterDropdownGroup>
            <div class="flex flex-row gap-2">
              <VButton
                :label="$t('core.common.buttons.refresh')"
                variant="ghost"
                size="sm"
                @click="refetch()"
              >
                <template #icon>
                  <IconRefreshLine :class="{ 'animate-spin': isFetching }" />
                </template>
              </VButton>
            </div>
          </VSpace>
        </div>
      </template>
      <VLoading v-if="isLoading" />
      <Transition v-else-if="!comments?.items.length" appear name="fade">
        <VEmpty
          :message="$t('core.comment.empty.message')"
          :title="$t('core.comment.empty.title')"
        >
          <template #actions>
            <VButton @click="refetch">
              {{ $t("core.common.buttons.refresh") }}
            </VButton>
          </template>
        </VEmpty>
      </Transition>
      <Transition v-else appear name="fade">
        <VEntityContainer>
          <CommentListItem
            v-for="comment in comments.items"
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
  </VPageShell>

  <VActionBar
    :open="selectedCommentNames.length > 0"
    :count="selectedCommentNames.length"
    @close="selectedCommentNames = []"
  >
    <VButton
      color="primary"
      variant="solid"
      shape="circle"
      :label="$t('core.comment.operations.approve_comment_in_batch.button')"
      @click="handleApproveInBatch"
    >
      <template #icon>
        <IconCheck />
      </template>
    </VButton>
    <VButton
      color="danger"
      variant="soft"
      shape="circle"
      :label="$t('core.common.buttons.delete')"
      @click="handleDeleteInBatch"
    >
      <template #icon>
        <IconDeleteBin />
      </template>
    </VButton>
  </VActionBar>
</template>
