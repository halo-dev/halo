<script setup lang="ts">
import {
  consoleApiClient,
  coreApiClient,
  type ListedComment,
  type ListedReply,
} from "@halo-dev/api-client";
import {
  IconExternalLinkLine,
  IconReplyLine,
  Toast,
  VButton,
  VDescription,
  VDescriptionItem,
  VModal,
  VSpace,
  VTag,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { useQueryClient } from "@tanstack/vue-query";
import { useUserAgent } from "@uc/modules/profile/tabs/composables/use-user-agent";
import sanitizeHtml from "sanitize-html";
import { computed, ref, useTemplateRef } from "vue";
import { useI18n } from "vue-i18n";
import { useContentProviderExtensionPoint } from "../composables/use-content-provider-extension-point";
import { useSubjectRef } from "../composables/use-subject-ref";
import CommentEditingModal from "./CommentEditingModal.vue";
import CommentEditor from "./CommentEditor.vue";
import OwnerButton from "./OwnerButton.vue";

const props = withDefaults(
  defineProps<{
    comment: ListedComment;
    reply: ListedReply;
    quoteReply?: ListedReply;
  }>(),
  {
    quoteReply: undefined,
  }
);

const queryClient = useQueryClient();
const { t } = useI18n();

const emit = defineEmits<{
  (e: "close"): void;
}>();

const modal = useTemplateRef<InstanceType<typeof VModal> | null>("modal");

const { os, browser } = useUserAgent(props.reply.reply.spec.userAgent);

const creationTime = computed(() => {
  return (
    props.reply?.reply.spec.creationTime ||
    props.reply?.reply.metadata.creationTimestamp
  );
});

const editorContent = ref("");
const editorCharacterCount = ref(0);
const hidden = ref(false);

function onCommentEditorUpdate(value: {
  content: string;
  characterCount: number;
}) {
  editorContent.value = value.content;
  editorCharacterCount.value = value.characterCount;
}

async function handleApprove() {
  if (!editorCharacterCount.value) {
    await coreApiClient.content.reply.patchReply({
      name: props.reply.reply.metadata.name,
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
  } else {
    await consoleApiClient.content.comment.createReply({
      name: props.comment?.comment.metadata.name as string,
      replyRequest: {
        raw: editorContent.value,
        content: editorContent.value,
        allowNotification: true,
        hidden: hidden.value,
        quoteReply: props.reply.reply.metadata.name,
      },
    });
  }
  modal.value?.close();
  queryClient.invalidateQueries({
    queryKey: ["core:comment-replies", props.comment.comment.metadata.name],
  });
  Toast.success(t("core.common.toast.operation_success"));
}

const { subjectRefResult } = useSubjectRef(props.comment);

const websiteOfAnonymous = computed(() => {
  return props.reply.reply.spec.owner.annotations?.["website"];
});

const { data: contentProvider } = useContentProviderExtensionPoint();

const commentEditingModalVisible = ref(false);
const replyEditingModalVisible = ref(false);
</script>
<template>
  <VModal
    ref="modal"
    :body-class="['!p-0']"
    :width="900"
    :title="$t('core.comment.reply_detail_modal.title')"
    mount-to-body
    :centered="false"
    @close="emit('close')"
  >
    <div>
      <VDescription>
        <VDescriptionItem :label="$t('core.comment.detail_modal.fields.owner')">
          <div class="flex items-center gap-3">
            <OwnerButton
              v-if="reply.owner.kind === 'User'"
              :owner="reply.owner"
              @click="
                $router.push({
                  name: 'UserDetail',
                  params: { name: reply.owner.name },
                })
              "
            />
            <ul v-else class="space-y-1">
              <li>{{ reply.owner.displayName }}</li>
              <li>{{ reply.owner.name }}</li>
              <li v-if="websiteOfAnonymous">
                <a
                  :href="websiteOfAnonymous"
                  target="_blank"
                  class="rounded-xs"
                  >{{ websiteOfAnonymous }}</a
                >
              </li>
            </ul>
          </div>
        </VDescriptionItem>
        <VDescriptionItem label="IP">
          {{ reply.reply.spec.ipAddress }}
        </VDescriptionItem>
        <VDescriptionItem
          :label="$t('core.comment.detail_modal.fields.user_agent')"
        >
          <span v-tooltip="reply.reply.spec.userAgent">
            {{ os }} {{ browser }}
          </span>
        </VDescriptionItem>
        <VDescriptionItem
          :label="$t('core.comment.detail_modal.fields.creation_time')"
        >
          <span v-tooltip="utils.date.format(creationTime)">
            {{ utils.date.timeAgo(creationTime) }}
          </span>
        </VDescriptionItem>
        <VDescriptionItem
          :label="$t('core.comment.detail_modal.fields.commented_on')"
        >
          <div class="flex items-center gap-2">
            <RouterLink
              v-tooltip="`${subjectRefResult.label}`"
              :to="subjectRefResult.route || $route"
              class="hover:text-foreground-secondary inline-block rounded-xs text-sm"
            >
              {{ subjectRefResult.title }}
            </RouterLink>
            <a
              v-if="reply.permalink || subjectRefResult.externalUrl"
              :href="reply.permalink || subjectRefResult.externalUrl"
              target="_blank"
              :aria-label="$t('core.common.buttons.open_in_new_window')"
              class="text-foreground-secondary hover:text-foreground rounded-sm"
            >
              <IconExternalLinkLine aria-hidden="true" class="h-3.5 w-3.5" />
            </a>
          </div>
        </VDescriptionItem>
        <VDescriptionItem
          :label="$t('core.comment.reply_detail_modal.fields.original_comment')"
        >
          <div class="mb-2 flex items-center gap-2">
            <OwnerButton :owner="comment.owner" />
            <VTag v-if="comment.comment.spec.hidden">
              {{ $t("core.comment.list.fields.private") }}
            </VTag>
          </div>
          <component
            :is="contentProvider?.component"
            :content="comment.comment.spec.content"
          />
          <HasPermission :permissions="['system:comments:manage']">
            <div
              v-if="!comment.comment.metadata.deletionTimestamp"
              class="mt-2"
            >
              <VButton size="sm" @click="commentEditingModalVisible = true">
                {{ $t("core.common.buttons.edit") }}
              </VButton>
            </div>
          </HasPermission>
        </VDescriptionItem>
        <VDescriptionItem
          :label="$t('core.comment.reply_detail_modal.fields.content')"
        >
          <div
            v-if="reply.reply.spec.hidden || comment.comment.spec.hidden"
            class="mb-2"
          >
            <VTag>
              {{ $t("core.comment.list.fields.private") }}
            </VTag>
          </div>
          <div>
            <span
              v-if="quoteReply"
              v-tooltip="{
                content: sanitizeHtml(
                  `${quoteReply.owner.displayName}: ${quoteReply.reply.spec.content}`
                ),
                html: true,
              }"
              class="bg-surface-muted text-foreground-secondary hover:text-foreground mr-1 inline-flex cursor-pointer flex-row items-center gap-1 rounded-sm px-1 py-0.5 text-xs font-medium hover:underline"
            >
              <IconReplyLine />
              <span>{{ quoteReply.owner.displayName }}</span> </span
            ><br v-if="quoteReply" /><component
              :is="contentProvider?.component"
              :content="reply?.reply.spec.content"
            />
          </div>
          <HasPermission :permissions="['system:comments:manage']">
            <div v-if="!reply.reply.metadata.deletionTimestamp" class="mt-2">
              <VButton size="sm" @click="replyEditingModalVisible = true">
                {{ $t("core.common.buttons.edit") }}
              </VButton>
            </div>
          </HasPermission>
        </VDescriptionItem>
        <VDescriptionItem
          v-if="!reply.reply.spec.approved"
          :label="$t('core.comment.detail_modal.fields.new_reply')"
        >
          <CommentEditor @update="onCommentEditorUpdate" />
          <FormKit
            v-model="hidden"
            type="checkbox"
            :label="$t('core.comment.reply_modal.fields.private.label')"
            :help="$t('core.comment.reply_modal.fields.private.help')"
            outer-class="mt-3"
          />
        </VDescriptionItem>
      </VDescription>
    </div>
    <template #footer>
      <VSpace>
        <VButton
          v-if="!reply.reply.spec.approved"
          color="primary"
          @click="handleApprove"
        >
          {{
            editorCharacterCount > 0
              ? $t("core.comment.operations.reply_and_approve.button")
              : $t("core.comment.operations.approve.button")
          }}
        </VButton>
        <VButton @click="modal?.close()">
          {{ $t("core.common.buttons.close") }}
        </VButton>
      </VSpace>
    </template>
  </VModal>

  <CommentEditingModal
    v-if="commentEditingModalVisible"
    :target="comment.comment"
    @close="commentEditingModalVisible = false"
  />

  <CommentEditingModal
    v-if="replyEditingModalVisible"
    :target="reply.reply"
    @close="replyEditingModalVisible = false"
  />
</template>

<style scoped>
@reference "../../../../../src/styles/tailwind.css";

:deep(.description-item__content) {
  @apply lg:col-span-5;
}
</style>
