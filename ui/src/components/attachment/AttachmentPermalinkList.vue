<script lang="ts" setup>
import type { Attachment } from "@halo-dev/api-client";
import {
  Toast,
  VButton,
  VSegmentedControl,
  type SegmentedControlOption,
} from "@halo-dev/components";
import { stores } from "@halo-dev/ui-shared";
import { useClipboard } from "@vueuse/core";
import { computed, ref, toRefs } from "vue";
import { useI18n } from "vue-i18n";
import { matchMediaType } from "@/utils/media-type";

const props = withDefaults(
  defineProps<{
    attachment?: Attachment;
  }>(),
  {
    attachment: undefined,
  }
);

const { attachment } = toRefs(props);

const { copy } = useClipboard({ legacy: true });
const { t } = useI18n();
const { globalInfo } = stores.globalInfo();

const activeId = ref<"relative" | "absolute">("relative");

const permalinkModeOptions = computed<
  SegmentedControlOption<"relative" | "absolute">[]
>(() => [
  {
    value: "relative",
    label: t("core.attachment.permalink_list.relative"),
  },
  {
    value: "absolute",
    label: t("core.attachment.permalink_list.absolute"),
  },
]);

const mediaType = computed(() => {
  return attachment.value?.spec.mediaType;
});

const isImage = computed(() => {
  return mediaType.value && matchMediaType(mediaType.value, "image/*");
});

const isVideo = computed(() => {
  return mediaType.value && matchMediaType(mediaType.value, "video/*");
});

const isAudio = computed(() => {
  return mediaType.value && matchMediaType(mediaType.value, "audio/*");
});

const isLocalAttachment = computed(() => {
  return props.attachment?.status?.permalink?.startsWith("/");
});

const permalink = computed(() => {
  const { permalink: value } = props.attachment?.status || {};

  if (!isLocalAttachment.value) {
    return value;
  }

  if (activeId.value === "relative") {
    return value;
  }

  return new URL(value || "", globalInfo?.externalUrl).href;
});

const htmlText = computed(() => {
  const { displayName } = attachment.value?.spec || {};

  if (isImage.value) {
    return `<img src="${permalink.value}" alt="${displayName}" />`;
  } else if (isVideo.value) {
    return `<video src="${permalink.value}" controls></video>`;
  } else if (isAudio.value) {
    return `<audio src="${permalink.value}" controls></audio>`;
  }
  return `<a href="${permalink.value}">${displayName}</a>`;
});

const markdownText = computed(() => {
  const { displayName } = attachment.value?.spec || {};
  if (isImage.value) {
    return `![${displayName}](${permalink.value})`;
  }
  return `[${displayName}](${permalink.value})`;
});

const handleCopy = (format: "markdown" | "html" | "url") => {
  if (format === "url") {
    copy(permalink.value || "");
  } else if (format === "markdown") {
    copy(markdownText.value);
  } else if (format === "html") {
    copy(htmlText.value);
  }

  Toast.success(t("core.common.toast.copy_success"));
};

const formats = computed(
  (): {
    label: string;
    key: "url" | "html" | "markdown";
    value?: string;
  }[] => {
    return [
      {
        label: "URL",
        key: "url",
        value: permalink.value,
      },
      {
        label: "HTML",
        key: "html",
        value: htmlText.value,
      },
      {
        label: "Markdown",
        key: "markdown",
        value: markdownText.value,
      },
    ];
  }
);
</script>

<template>
  <VSegmentedControl
    v-if="isLocalAttachment"
    v-model="activeId"
    :aria-label="$t('core.attachment.detail_modal.fields.permalink')"
    :options="permalinkModeOptions"
    size="md"
  />
  <ul class="mt-3 flex flex-col space-y-2">
    <li v-for="format in formats" :key="format.key">
      <div
        class="hover:border-primary rounded-base flex w-full cursor-pointer items-center justify-between space-x-3 border p-3"
      >
        <div class="text-foreground flex flex-1 flex-col space-y-2 text-xs">
          <span class="font-semibold">
            {{ format.label }}
          </span>
          <span class="break-all">
            {{ format.value }}
          </span>
        </div>
        <div>
          <VButton size="sm" @click="handleCopy(format.key)">
            {{ $t("core.common.buttons.copy") }}
          </VButton>
        </div>
      </div>
    </li>
  </ul>
</template>
