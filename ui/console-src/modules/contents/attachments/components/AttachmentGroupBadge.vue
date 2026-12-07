<script lang="ts" setup>
import type {
  Attachment,
  AttachmentV1alpha1ConsoleApiSearchAttachmentsRequest,
  Group,
} from "@halo-dev/api-client";
import {
  consoleApiClient,
  coreApiClient,
  paginate,
} from "@halo-dev/api-client";
import {
  Dialog,
  IconCheckboxCircle,
  IconMore,
  Toast,
  VDropdown,
  VDropdownItem,
  VStatusDot,
} from "@halo-dev/components";
import { useQueryClient } from "@tanstack/vue-query";
import { chunk } from "es-toolkit";
import { ref } from "vue";
import { useI18n } from "vue-i18n";
import AttachmentGroupEditingModal from "./AttachmentGroupEditingModal.vue";

const props = withDefaults(
  defineProps<{
    group?: Group;
    isSelected?: boolean;
    features?: { actions: boolean; checkIcon?: boolean };
  }>(),
  {
    group: undefined,
    isSelected: false,
    features: () => {
      return {
        actions: true,
        checkIcon: false,
      };
    },
  }
);

const { t } = useI18n();
const queryClient = useQueryClient();

const handleDelete = () => {
  Dialog.warning({
    title: t("core.attachment.group_list.operations.delete.title"),
    description: t("core.attachment.group_list.operations.delete.description"),
    confirmType: "danger",
    onConfirm: async () => {
      if (!props.group) {
        return;
      }

      // TODO: 后续将修改为在后端进行批量操作处理
      const attachments = await fetchAllAttachmentsByGroupName(
        props.group.metadata.name
      );

      await coreApiClient.storage.group.deleteGroup({
        name: props.group.metadata.name,
      });

      const attachmentChunks = chunk(attachments, 10);

      for (const attachmentChunk of attachmentChunks) {
        const moveToUnGroupRequests = attachmentChunk.map((attachment) => {
          return coreApiClient.storage.attachment.patchAttachment({
            name: attachment.metadata.name,
            jsonPatchInner: [
              {
                op: "remove",
                path: "/spec/groupName",
              },
            ],
          });
        });

        await Promise.all(moveToUnGroupRequests);
      }

      queryClient.invalidateQueries({ queryKey: ["attachment-groups"] });
      queryClient.invalidateQueries({ queryKey: ["attachments"] });

      Toast.success(
        t("core.attachment.group_list.operations.delete.toast_success", {
          total: attachments.length,
        })
      );
    },
  });
};

async function fetchAllAttachmentsByGroupName(groupName: string) {
  return await paginate<
    AttachmentV1alpha1ConsoleApiSearchAttachmentsRequest,
    Attachment
  >((params) => consoleApiClient.storage.attachment.searchAttachments(params), {
    fieldSelector: [`spec.groupName=${groupName}`],
    size: 1000,
  });
}

const handleDeleteWithAttachments = () => {
  Dialog.warning({
    title: t(
      "core.attachment.group_list.operations.delete_with_attachments.title"
    ),
    description: t(
      "core.attachment.group_list.operations.delete_with_attachments.description"
    ),
    confirmType: "danger",
    onConfirm: async () => {
      if (!props.group) {
        return;
      }

      // TODO: 后续将修改为在后端进行批量操作处理
      const attachments = await fetchAllAttachmentsByGroupName(
        props.group.metadata.name
      );

      await coreApiClient.storage.group.deleteGroup({
        name: props.group.metadata.name,
      });

      const attachmentChunks = chunk(attachments, 10);

      for (const attachmentChunk of attachmentChunks) {
        const deleteAttachmentRequests = attachmentChunk.map((attachment) => {
          return coreApiClient.storage.attachment.deleteAttachment({
            name: attachment.metadata.name,
          });
        });
        await Promise.all(deleteAttachmentRequests);
      }

      queryClient.invalidateQueries({ queryKey: ["attachment-groups"] });
      queryClient.invalidateQueries({ queryKey: ["attachments"] });

      Toast.success(
        t(
          "core.attachment.group_list.operations.delete_with_attachments.toast_success",
          { total: attachments.length }
        )
      );
    },
  });
};

// Editing
const editingModalVisible = ref(false);

const onEditingModalClose = () => {
  queryClient.invalidateQueries({ queryKey: ["attachment-groups"] });
  editingModalVisible.value = false;
};
</script>

<template>
  <div
    class="border-border bg-surface text-foreground hover:bg-surface-hover-subtle inline-flex h-full w-full items-center gap-2 rounded-md border px-3 py-2.5 text-sm font-medium hover:shadow-xs"
    :class="{ '!bg-surface-selected shadow-xs': isSelected }"
  >
    <button
      type="button"
      :aria-pressed="group ? isSelected : undefined"
      class="focus-visible:ring-ring inline-flex min-w-0 flex-1 items-center gap-2 rounded-sm text-left focus-visible:ring-2 focus-visible:outline-hidden"
    >
      <span class="inline-flex w-full flex-1 gap-x-2 text-left break-all">
        <slot name="text">
          {{ group?.spec.displayName }}
        </slot>
        <VStatusDot
          v-if="group?.metadata.deletionTimestamp"
          :label="$t('core.common.status.deleting')"
          state="warning"
          animate
        />
      </span>
    </button>
    <div class="flex-none">
      <HasPermission
        v-if="features.actions"
        :permissions="['system:attachments:manage']"
      >
        <VDropdown>
          <button
            type="button"
            :aria-label="$t('core.common.buttons.more')"
            class="text-foreground-muted hover:bg-surface-hover hover:text-foreground inline-flex items-center justify-center rounded-md p-1 transition-colors"
            @click.stop
          >
            <IconMore />
          </button>
          <template #popper>
            <VDropdownItem @click="editingModalVisible = true">
              {{ $t("core.attachment.group_list.operations.rename.button") }}
            </VDropdownItem>
            <VDropdown placement="right" :triggers="['click']">
              <VDropdownItem type="danger">
                {{ $t("core.common.buttons.delete") }}
              </VDropdownItem>
              <template #popper>
                <VDropdownItem type="danger" @click="handleDelete()">
                  {{
                    $t("core.attachment.group_list.operations.delete.button")
                  }}
                </VDropdownItem>
                <VDropdownItem
                  type="danger"
                  @click="handleDeleteWithAttachments()"
                >
                  {{
                    $t(
                      "core.attachment.group_list.operations.delete_with_attachments.button"
                    )
                  }}
                </VDropdownItem>
              </template>
            </VDropdown>
          </template>
        </VDropdown>
      </HasPermission>

      <IconCheckboxCircle
        v-if="isSelected && features.checkIcon"
        class="text-primary-strong"
      />

      <slot name="actions" />
    </div>

    <AttachmentGroupEditingModal
      v-if="editingModalVisible"
      :group="group"
      @close="onEditingModalClose"
    />
  </div>
</template>
