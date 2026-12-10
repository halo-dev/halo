<script lang="ts" setup>
import { coreApiClient } from "@halo-dev/api-client";
import {
  IconRiPencilFill,
  VButton,
  VDescription,
  VDescriptionItem,
  VLoading,
  VModal,
  VSpace,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { useQuery } from "@tanstack/vue-query";
import prettyBytes from "pretty-bytes";
import { computed, ref, toRefs, useTemplateRef } from "vue";
import AttachmentImagePreview from "@/components/attachment/AttachmentImagePreview.vue";
import AttachmentPermalinkList from "@/components/attachment/AttachmentPermalinkList.vue";
import { isImage } from "@/utils/image";
import DisplayNameEditForm from "./DisplayNameEditForm.vue";

const props = withDefaults(
  defineProps<{
    name?: string;
    mountToBody?: boolean;
  }>(),
  {
    name: undefined,
    mountToBody: false,
  }
);

const emit = defineEmits<{
  (event: "close"): void;
}>();

const { name } = toRefs(props);

const modal = useTemplateRef<InstanceType<typeof VModal> | null>("modal");

const { data: attachment, isLoading } = useQuery({
  queryKey: ["core:attachment-by-name", name],
  queryFn: async () => {
    const { data } = await coreApiClient.storage.attachment.getAttachment({
      name: name.value as string,
    });
    return data;
  },
  enabled: computed(() => !!name.value),
});

const policyName = computed(() => {
  return attachment.value?.spec.policyName;
});

const groupName = computed(() => {
  return attachment.value?.spec.groupName;
});

const { data: policy } = useQuery({
  queryKey: ["core:attachment-policy-by-name", policyName],
  queryFn: async () => {
    if (!policyName.value) {
      return;
    }

    const { data } = await coreApiClient.storage.policy.getPolicy({
      name: policyName.value,
    });

    return data;
  },
  enabled: computed(() => !!policyName.value),
});

const { data: group } = useQuery({
  queryKey: ["core:attachment-group-by-name", groupName],
  queryFn: async () => {
    if (!groupName.value) {
      return;
    }

    const { data } = await coreApiClient.storage.group.getGroup({
      name: groupName.value,
    });

    return data;
  },
  enabled: computed(() => !!groupName.value),
});

const showDisplayNameForm = ref(false);
</script>
<template>
  <VModal
    ref="modal"
    :title="
      $t('core.attachment.detail_modal.title', {
        display_name: attachment?.spec.displayName || '',
      })
    "
    :width="1200"
    :mount-to-body="mountToBody"
    :layer-closable="true"
    height="calc(100vh - 20px)"
    :body-class="['!p-0']"
    @close="emit('close')"
  >
    <template #actions>
      <slot name="actions"></slot>
    </template>
    <div>
      <VLoading v-if="isLoading" />
      <div v-else class="bg-surface overflow-hidden">
        <VDescription>
          <VDescriptionItem
            :label="$t('core.attachment.detail_modal.fields.preview')"
          >
            <div v-if="isImage(attachment?.spec.mediaType)" class="lg:w-3/5">
              <AttachmentImagePreview :attachment="attachment" />
            </div>
            <div v-else-if="attachment?.spec.mediaType?.startsWith('video/')">
              <video
                :src="attachment.status?.permalink"
                controls
                class="rounded-base max-w-full sm:max-w-[50%]!"
              >
                {{
                  $t("core.attachment.detail_modal.preview.video_not_support")
                }}
              </video>
            </div>
            <div v-else-if="attachment?.spec.mediaType?.startsWith('audio/')">
              <audio :src="attachment.status?.permalink" controls>
                {{
                  $t("core.attachment.detail_modal.preview.audio_not_support")
                }}
              </audio>
            </div>
            <span v-else>
              {{ $t("core.attachment.detail_modal.preview.not_support") }}
            </span>
          </VDescriptionItem>
          <VDescriptionItem
            :label="$t('core.attachment.detail_modal.fields.storage_policy')"
            :content="policy?.spec.displayName"
          >
          </VDescriptionItem>
          <VDescriptionItem
            :label="$t('core.attachment.detail_modal.fields.group')"
            :content="
              group?.spec.displayName ||
              $t('core.attachment.common.text.ungrouped')
            "
          />
          <VDescriptionItem
            :label="$t('core.attachment.detail_modal.fields.display_name')"
          >
            <DisplayNameEditForm
              v-if="showDisplayNameForm && attachment"
              :attachment="attachment"
              @close="showDisplayNameForm = false"
            />
            <div v-else class="flex items-center gap-3">
              <span>
                {{ attachment?.spec.displayName }}
              </span>
              <HasPermission :permissions="['system:attachments:manage']">
                <VButton
                  :label="$t('core.common.buttons.edit')"
                  variant="ghost"
                  shape="circle"
                  size="sm"
                  @click="showDisplayNameForm = true"
                >
                  <template #icon>
                    <IconRiPencilFill />
                  </template>
                </VButton>
              </HasPermission>
            </div>
          </VDescriptionItem>
          <VDescriptionItem
            :label="$t('core.attachment.detail_modal.fields.media_type')"
            :content="attachment?.spec.mediaType"
          />
          <VDescriptionItem
            :label="$t('core.attachment.detail_modal.fields.size')"
            :content="prettyBytes(attachment?.spec.size || 0)"
          />
          <VDescriptionItem
            :label="$t('core.attachment.detail_modal.fields.owner')"
            :content="attachment?.spec.ownerName"
          />
          <VDescriptionItem
            :label="$t('core.attachment.detail_modal.fields.creation_time')"
            :content="utils.date.format(attachment?.metadata.creationTimestamp)"
          />
          <VDescriptionItem
            :label="$t('core.attachment.detail_modal.fields.permalink')"
          >
            <div class="lg:w-3/5">
              <AttachmentPermalinkList :attachment="attachment" />
            </div>
          </VDescriptionItem>
        </VDescription>
      </div>
    </div>

    <template #footer>
      <VSpace>
        <VButton color="neutral" @click="modal?.close()">
          {{ $t("core.common.buttons.close_and_shortcut") }}
        </VButton>
        <slot name="footer" />
      </VSpace>
    </template>
  </VModal>
</template>
