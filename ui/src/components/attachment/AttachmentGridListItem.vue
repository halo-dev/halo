<script lang="ts" setup>
import AttachmentError from "@console/modules/contents/attachments/components/AttachmentError.vue";
import AttachmentLoading from "@console/modules/contents/attachments/components/AttachmentLoading.vue";
import type { Attachment } from "@halo-dev/api-client";
import { IconCheckboxFill } from "@halo-dev/components";
import { UseImage } from "@vueuse/components";
import { isImage } from "@/utils/image";
import LazyVideo from "../video/LazyVideo.vue";

withDefaults(
  defineProps<{
    attachment: Attachment;
    isSelected?: boolean;
    isDisabled?: boolean;
  }>(),
  {
    isSelected: false,
    isDisabled: false,
  }
);

const emit = defineEmits<{
  (event: "select"): void;
}>();
</script>
<template>
  <div
    class="group rounded-base bg-surface ring-border relative inline-flex cursor-pointer flex-col overflow-hidden ring-1 transition-all hover:shadow"
    role="listitem"
    :class="{
      '!ring-primary': isSelected,
      '!ring-danger': attachment.metadata.deletionTimestamp,
      'pointer-events-none !cursor-not-allowed opacity-50': isDisabled,
    }"
  >
    <div class="bg-surface-muted block aspect-[5/4] overflow-hidden">
      <AttachmentFileTypeIcon
        v-if="!attachment.status?.permalink"
        :file-name="attachment.spec.displayName"
      />
      <UseImage
        v-else-if="isImage(attachment.spec.mediaType)"
        :src="attachment.status?.thumbnails?.S || attachment.status.permalink"
        class="h-full w-full"
      >
        <template #loading>
          <AttachmentLoading />
        </template>
        <template #error>
          <AttachmentError />
        </template>
        <template #default>
          <Transition appear name="fade">
            <img
              :alt="attachment.spec.displayName"
              :src="
                attachment.status?.thumbnails?.S || attachment.status.permalink
              "
              class="pointer-events-none h-full w-full transform-gpu object-cover group-hover:opacity-75"
            />
          </Transition>
        </template>
      </UseImage>
      <LazyVideo
        v-else-if="attachment?.spec.mediaType?.startsWith('video/')"
        :src="attachment.status?.permalink"
        classes="h-full w-full object-cover group-hover:opacity-75"
      >
        <template #loading>
          <AttachmentLoading />
        </template>
        <template #error>
          <AttachmentError />
        </template>
      </LazyVideo>
      <AttachmentFileTypeIcon v-else :file-name="attachment.spec.displayName" />
    </div>

    <p
      v-tooltip="attachment.spec.displayName"
      class="text-foreground-secondary block cursor-pointer truncate px-2 py-1 text-center text-xs font-medium"
    >
      {{ attachment.spec.displayName }}
    </p>

    <div
      v-if="attachment.metadata.deletionTimestamp"
      class="text-danger absolute top-1 right-1 text-xs"
    >
      {{ $t("core.common.status.deleting") }}...
    </div>

    <div
      v-if="!attachment.metadata.deletionTimestamp"
      v-permission="['system:attachments:manage']"
      :class="{
        '!pointer-events-auto !flex !opacity-100': isSelected,
      }"
      class="from-scrim pointer-events-none absolute top-0 left-0 flex h-1/3 w-full cursor-pointer justify-end bg-gradient-to-b to-transparent opacity-0 transition-opacity ease-in-out group-focus-within:pointer-events-auto group-focus-within:opacity-100 group-hover:pointer-events-auto group-hover:opacity-100"
    >
      <slot name="actions" />
      <button
        :aria-label="$t('core.common.buttons.select')"
        :aria-pressed="isSelected"
        :disabled="isDisabled"
        type="button"
        :class="{
          '!text-primary-strong': isSelected,
        }"
        class="hover:text-primary mt-1 mr-1 flex h-6 w-6 items-center justify-center rounded-sm text-white transition-all"
        @click.stop="emit('select')"
      >
        <IconCheckboxFill aria-hidden="true" class="h-6 w-6" />
      </button>
    </div>
  </div>
</template>
