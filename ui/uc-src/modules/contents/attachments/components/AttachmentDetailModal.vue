<script lang="ts" setup>
import { type Attachment } from "@halo-dev/api-client";
import {
  VButton,
  VDescription,
  VDescriptionItem,
  VModal,
  VSpace,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import prettyBytes from "pretty-bytes";
import { useTemplateRef } from "vue";
import AttachmentImagePreview from "@/components/attachment/AttachmentImagePreview.vue";
import AttachmentPermalinkList from "@/components/attachment/AttachmentPermalinkList.vue";
import { isImage } from "@/utils/image";

withDefaults(
  defineProps<{
    attachment: Attachment;
    mountToBody?: boolean;
  }>(),
  {
    mountToBody: false,
  }
);

const emit = defineEmits<{
  (event: "close"): void;
}>();

const modal = useTemplateRef<InstanceType<typeof VModal> | null>("modal");
</script>
<template>
  <VModal
    ref="modal"
    :title="
      $t('core.uc_attachment.detail_modal.title', {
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
      <div class="bg-surface overflow-hidden">
        <VDescription>
          <VDescriptionItem
            :label="$t('core.uc_attachment.detail_modal.fields.preview')"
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
                  $t(
                    "core.uc_attachment.detail_modal.preview.video_not_support"
                  )
                }}
              </video>
            </div>
            <div v-else-if="attachment?.spec.mediaType?.startsWith('audio/')">
              <audio :src="attachment.status?.permalink" controls>
                {{
                  $t(
                    "core.uc_attachment.detail_modal.preview.audio_not_support"
                  )
                }}
              </audio>
            </div>
            <span v-else>
              {{ $t("core.uc_attachment.detail_modal.preview.not_support") }}
            </span>
          </VDescriptionItem>
          <VDescriptionItem
            :label="$t('core.uc_attachment.detail_modal.fields.display_name')"
          >
            <span>
              {{ attachment?.spec.displayName }}
            </span>
          </VDescriptionItem>
          <VDescriptionItem
            :label="$t('core.uc_attachment.detail_modal.fields.media_type')"
            :content="attachment?.spec.mediaType"
          />
          <VDescriptionItem
            :label="$t('core.uc_attachment.detail_modal.fields.size')"
            :content="prettyBytes(attachment?.spec.size || 0)"
          />
          <VDescriptionItem
            :label="$t('core.uc_attachment.detail_modal.fields.owner')"
            :content="attachment?.spec.ownerName"
          />
          <VDescriptionItem
            :label="$t('core.uc_attachment.detail_modal.fields.creation_time')"
            :content="utils.date.format(attachment?.metadata.creationTimestamp)"
          />
          <VDescriptionItem
            :label="$t('core.uc_attachment.detail_modal.fields.permalink')"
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
