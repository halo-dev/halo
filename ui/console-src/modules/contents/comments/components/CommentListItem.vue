<script lang="ts" setup>
import { useEntityFieldItemExtensionPoint } from "@console/composables/use-entity-extension-points";
import { useOperationItemExtensionPoint } from "@console/composables/use-operation-extension-points";
import type {
  ListedComment,
  ListedReply,
  ReplyV1alpha1ConsoleApiListRepliesRequest,
} from "@halo-dev/api-client";
import {
  consoleApiClient,
  coreApiClient,
  paginate,
} from "@halo-dev/api-client";
import {
  Dialog,
  IconAddCircle,
  IconExternalLinkLine,
  Toast,
  VButton,
  VDropdownDivider,
  VDropdownItem,
  VEmpty,
  VEntity,
  VEntityContainer,
  VEntityField,
  VLoading,
  VSpace,
  VStatusDot,
  VTag,
} from "@halo-dev/components";
import {
  utils,
  type EntityFieldItem,
  type OperationItem,
} from "@halo-dev/ui-shared";
import { useQuery, useQueryClient } from "@tanstack/vue-query";
import { computed, markRaw, provide, ref, toRefs, type Ref } from "vue";
import { useI18n } from "vue-i18n";
import EntityFieldItems from "@/components/entity-fields/EntityFieldItems.vue";
import EntityDropdownItems from "@/components/entity/EntityDropdownItems.vue";
import { useCommentLastReadTimeMutate } from "../composables/use-comment-last-readtime-mutate";
import { useDelayedVisible } from "../composables/use-delayed-visible";
import { useSubjectRef } from "../composables/use-subject-ref";
import CollapsibleCommentContent from "./CollapsibleCommentContent.vue";
import CommentDetailModal from "./CommentDetailModal.vue";
import CommentEditingModal from "./CommentEditingModal.vue";
import OwnerButton from "./OwnerButton.vue";
import ReplyCreationModal from "./ReplyCreationModal.vue";
import ReplyListItem from "./ReplyListItem.vue";

const { t } = useI18n();
const queryClient = useQueryClient();

const props = withDefaults(
  defineProps<{
    comment: ListedComment;
    isSelected?: boolean;
    defaultExpandReplies?: boolean;
  }>(),
  {
    isSelected: false,
    defaultExpandReplies: false,
  }
);

const { comment } = toRefs(props);

const { data: fields } = useEntityFieldItemExtensionPoint<ListedComment>(
  "comment:list-item:field:create",
  comment,
  computed((): EntityFieldItem[] => [])
);

const hoveredReply = ref<ListedReply>();
const pendingReplyCount = computed(
  () => props.comment.comment.status?.pendingReplyCount || 0
);
const showReplies = ref(
  props.defaultExpandReplies && pendingReplyCount.value > 0
);
const replyListRef = ref<HTMLElement>();
const repliesVisible = useDelayedVisible(replyListRef);
const estimatedReplyListHeight = computed(() => {
  const replyCount = Math.max(
    props.comment.comment.status?.replyCount || 0,
    pendingReplyCount.value
  );

  return replyCount > 0 ? `${replyCount * 96 + 32}px` : undefined;
});
const replyModal = ref(false);
const detailModalVisible = ref(false);
const editingModalVisible = ref(false);

provide<Ref<ListedReply | undefined>>("hoveredReply", hoveredReply);

const creationTime = computed(() => {
  return (
    props.comment?.comment.spec.creationTime ||
    props.comment?.comment.metadata.creationTimestamp
  );
});

const handleDelete = async () => {
  Dialog.warning({
    title: t("core.comment.operations.delete_comment.title"),
    description: t("core.comment.operations.delete_comment.description"),
    confirmType: "danger",
    onConfirm: async () => {
      try {
        await coreApiClient.content.comment.deleteComment({
          name: props.comment?.comment?.metadata.name as string,
        });

        Toast.success(t("core.common.toast.delete_success"));
      } catch (error) {
        console.error("Failed to delete comment", error);
      } finally {
        queryClient.invalidateQueries({ queryKey: ["core:comments"] });
      }
    },
  });
};

async function fetchReplies() {
  return await paginate<ReplyV1alpha1ConsoleApiListRepliesRequest, ListedReply>(
    (params) => consoleApiClient.content.reply.listReplies(params),
    {
      commentName: props.comment.comment.metadata.name,
      size: 1000,
    }
  );
}

const handleApproveReplyInBatch = async () => {
  Dialog.warning({
    title: t("core.comment.operations.approve_applies_in_batch.title"),
    onConfirm: async () => {
      try {
        const allReplies = replies.value ?? (await fetchReplies());
        const repliesToUpdate = allReplies.filter((reply) => {
          return !reply.reply.spec.approved;
        });

        if (!repliesToUpdate.length) {
          return;
        }

        await Promise.all(
          repliesToUpdate.map((reply) => {
            return coreApiClient.content.reply.patchReply({
              name: reply.reply.metadata.name,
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

        Toast.success(t("core.common.toast.operation_success"));
      } catch (e) {
        console.error("Failed to approve comment replies in batch", e);
      } finally {
        await refetch();
      }
    },
  });
};

async function handleCancelApprove() {
  await coreApiClient.content.comment.patchComment({
    name: props.comment.comment.metadata.name,
    jsonPatchInner: [
      {
        op: "add",
        path: "/spec/approved",
        value: false,
      },
      {
        op: "add",
        path: "/spec/approvedTime",
        value: "",
      },
    ],
  });

  Toast.success(t("core.common.toast.operation_success"));

  queryClient.invalidateQueries({ queryKey: ["core:comments"] });
}

async function handleToggleHidden() {
  await coreApiClient.content.comment.patchComment({
    name: props.comment.comment.metadata.name,
    jsonPatchInner: [
      {
        op: "add",
        path: "/spec/hidden",
        value: !props.comment.comment.spec.hidden,
      },
    ],
  });
  Toast.success(t("core.common.toast.operation_success"));
  queryClient.invalidateQueries({ queryKey: ["core:comments"] });
  queryClient.invalidateQueries({ queryKey: ["core:comments:with-subject"] });
}

const {
  data: replies,
  isLoading,
  refetch,
} = useQuery<ListedReply[]>({
  queryKey: [
    "core:comment-replies",
    props.comment.comment.metadata.name,
    showReplies,
  ],
  queryFn: fetchReplies,
  refetchInterval(data) {
    const hasDeletingReplies = data?.some(
      (reply) => !!reply.reply.metadata.deletionTimestamp
    );
    return hasDeletingReplies ? 1000 : false;
  },
  enabled: computed(() => showReplies.value && repliesVisible.value),
});

const { mutate: updateCommentLastReadTimeMutate } =
  useCommentLastReadTimeMutate(props.comment);

const handleToggleShowReplies = async () => {
  showReplies.value = !showReplies.value;

  if (props.comment.comment.status?.unreadReplyCount && showReplies.value) {
    updateCommentLastReadTimeMutate();
  }
};

const onReplyCreationModalClose = () => {
  if (showReplies.value) {
    refetch();
  }

  queryClient.invalidateQueries({ queryKey: ["core:comments"] });
  updateCommentLastReadTimeMutate();
  replyModal.value = false;
  detailModalVisible.value = false;
};

const { subjectRefResult } = useSubjectRef(props.comment);

const { data: operationItems } = useOperationItemExtensionPoint<ListedComment>(
  "comment:list-item:operation:create",
  comment,
  computed((): OperationItem<ListedComment>[] => [
    {
      priority: 0,
      component: markRaw(VDropdownItem),
      label: t("core.comment.operations.review.button"),
      action: () => {
        detailModalVisible.value = true;
      },
      hidden: props.comment?.comment.spec.approved,
    },
    {
      priority: 10,
      component: markRaw(VDropdownItem),
      label: t("core.common.text.detail"),
      hidden: !props.comment?.comment.spec.approved,
      action: () => {
        detailModalVisible.value = true;
      },
    },
    {
      priority: 15,
      component: markRaw(VDropdownItem),
      label: t("core.common.buttons.edit"),
      permissions: ["system:comments:manage"],
      hidden: !!props.comment.comment.metadata.deletionTimestamp,
      action: () => {
        editingModalVisible.value = true;
      },
    },
    {
      priority: 20,
      component: markRaw(VDropdownItem),
      label: t(
        props.comment.comment.spec.hidden
          ? "core.comment.operations.make_public.button"
          : "core.comment.operations.make_private.button"
      ),
      permissions: ["system:comments:manage"],
      hidden: !!props.comment.comment.metadata.deletionTimestamp,
      action: handleToggleHidden,
    },
    {
      priority: 30,
      component: markRaw(VDropdownItem),
      label: t("core.comment.operations.approve_applies_in_batch.button"),
      action: handleApproveReplyInBatch,
    },
    {
      priority: 40,
      component: markRaw(VDropdownDivider),
    },
    {
      priority: 50,
      component: markRaw(VDropdownItem),
      props: {
        type: "danger",
      },
      label: t("core.comment.operations.cancel_approve.button"),
      hidden: !props.comment?.comment.spec.approved,
      action: handleCancelApprove,
    },
    {
      priority: 60,
      component: markRaw(VDropdownItem),
      props: {
        type: "danger",
      },
      label: t("core.common.buttons.delete"),
      action: handleDelete,
    },
  ])
);
</script>

<template>
  <CommentEditingModal
    v-if="editingModalVisible"
    :target="comment.comment"
    @close="editingModalVisible = false"
  />
  <ReplyCreationModal
    v-if="replyModal"
    :comment="comment"
    @close="onReplyCreationModalClose"
  />
  <CommentDetailModal
    v-if="detailModalVisible"
    :comment="comment"
    @close="onReplyCreationModalClose"
  />
  <VEntity :is-selected="isSelected">
    <template
      v-if="utils.permission.has(['system:comments:manage']) && $slots.checkbox"
      #checkbox
    >
      <slot name="checkbox" />
    </template>
    <template #start>
      <EntityFieldItems :fields="fields?.start || []" />
      <VEntityField width="100%" max-width="100%">
        <template #description>
          <div class="flex flex-col gap-2">
            <div class="mb-1 flex items-center gap-2">
              <OwnerButton
                :owner="comment?.owner"
                @click="detailModalVisible = true"
              />
              <VTag v-if="comment.comment.spec.hidden">
                {{ $t("core.comment.list.fields.private") }}
              </VTag>
              <span class="text-foreground text-sm whitespace-nowrap">
                {{ $t("core.comment.text.commented_on") }}
              </span>
              <RouterLink
                v-tooltip="`${subjectRefResult.label}`"
                :to="subjectRefResult.route || $route"
                class="text-foreground hover:text-foreground-muted inline-block max-w-md truncate rounded-xs text-sm font-medium"
              >
                {{ subjectRefResult.title }}
              </RouterLink>
              <a
                v-if="comment.permalink || subjectRefResult.externalUrl"
                :href="comment.permalink || subjectRefResult.externalUrl"
                target="_blank"
                :aria-label="$t('core.common.buttons.open_in_new_window')"
                class="focus-visible:ring-ring text-foreground-muted hover:text-foreground rounded-sm opacity-0 transition-all group-focus-within:opacity-100 group-hover:opacity-100 focus-visible:opacity-100 focus-visible:ring-2 focus-visible:outline-hidden"
              >
                <IconExternalLinkLine aria-hidden="true" class="h-3.5 w-3.5" />
              </a>
            </div>
            <CollapsibleCommentContent
              :content="comment?.comment?.spec.content"
            />
            <div class="flex items-center gap-3 text-xs">
              <button
                type="button"
                class="text-foreground-secondary hover:text-foreground cursor-pointer rounded-xs select-none"
                @click="handleToggleShowReplies"
              >
                {{
                  $t("core.comment.list.fields.reply_count", {
                    count: comment?.comment?.status?.replyCount || 0,
                  })
                }}
              </button>
              <button
                v-if="pendingReplyCount > 0"
                type="button"
                class="text-foreground-secondary hover:text-foreground cursor-pointer rounded-xs select-none"
                @click="handleToggleShowReplies"
              >
                {{
                  $t("core.comment.list.fields.pending_reply_count", {
                    count: pendingReplyCount,
                  })
                }}
              </button>
              <VStatusDot
                v-show="(comment?.comment?.status?.unreadReplyCount || 0) > 0"
                :label="$t('core.comment.list.fields.has_new_replies')"
                color="success"
                animate
              />
              <HasPermission :permissions="['system:comments:manage']">
                <button
                  type="button"
                  class="text-foreground-secondary hover:text-foreground cursor-pointer rounded-xs select-none"
                  @click="replyModal = true"
                >
                  {{ $t("core.comment.operations.reply.button") }}
                </button>
              </HasPermission>
            </div>
          </div>
        </template>
      </VEntityField>
    </template>
    <template #end>
      <EntityFieldItems :fields="fields?.end || []" />
      <VEntityField v-if="!comment?.comment.spec.approved">
        <template #description>
          <VStatusDot
            color="warning"
            animate
            :text="$t('core.comment.list.fields.pending_review')"
          />
        </template>
      </VEntityField>
      <VEntityField v-if="comment?.comment?.metadata.deletionTimestamp">
        <template #description>
          <VStatusDot
            :label="$t('core.common.status.deleting')"
            color="warning"
            animate
          />
        </template>
      </VEntityField>
      <VEntityField
        v-tooltip="utils.date.format(creationTime)"
        :description="utils.date.timeAgo(creationTime)"
      />
    </template>
    <template
      v-if="utils.permission.has(['system:comments:manage'])"
      #dropdownItems
    >
      <EntityDropdownItems
        :dropdown-items="operationItems || []"
        :item="comment"
      />
    </template>

    <template v-if="showReplies" #footer>
      <div
        ref="replyListRef"
        :style="
          repliesVisible ? undefined : { minHeight: estimatedReplyListHeight }
        "
      >
        <div v-if="repliesVisible" class="pl-8">
          <VLoading v-if="isLoading" />
          <Transition v-else-if="!replies?.length" appear name="fade">
            <VEmpty
              :message="$t('core.comment.reply_empty.message')"
              :title="$t('core.comment.reply_empty.title')"
            >
              <template #actions>
                <VSpace>
                  <HasPermission :permissions="['system:comments:manage']">
                    <VButton color="primary" @click="replyModal = true">
                      <template #icon>
                        <IconAddCircle />
                      </template>
                      {{ $t("core.comment.reply_empty.new") }}
                    </VButton>
                  </HasPermission>
                  <VButton @click="refetch()">
                    {{ $t("core.common.buttons.refresh") }}
                  </VButton>
                </VSpace>
              </template>
            </VEmpty>
          </Transition>
          <Transition v-else appear name="fade">
            <VEntityContainer>
              <ReplyListItem
                v-for="reply in replies"
                :key="reply.reply.metadata.name"
                :reply="reply"
                :comment="comment"
                :replies="replies"
              ></ReplyListItem>
            </VEntityContainer>
          </Transition>
        </div>
      </div>
    </template>
  </VEntity>
</template>
