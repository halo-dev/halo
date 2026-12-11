<script lang="ts" setup>
import type { FormKitFrameworkContext } from "@formkit/core";
import {
  IconAddCircle,
  VDropdown,
  VDropdownDivider,
  VDropdownItem,
} from "@halo-dev/components";
import { utils, type AttachmentLike } from "@halo-dev/ui-shared";
import { computed, ref, useTemplateRef, type PropType } from "vue";
import { useDraggable } from "vue-draggable-plus";
import MingcuteMore2Line from "~icons/mingcute/more-2-line";
import AttachmentDropdownItem from "./AttachmentDropdownItem.vue";
import AttachmentPreview from "./AttachmentPreview.vue";
import CustomLinkDropdownItem from "./CustomLinkDropdownItem.vue";
import UploadDropdownItem from "./UploadDropdownItem.vue";

const props = defineProps({
  context: {
    type: Object as PropType<FormKitFrameworkContext>,
    required: true,
  },
});

const multiple = computed(() => props.context.multiple as boolean);
const width = computed(() => props.context.width as string);
const aspectRatio = computed(() => props.context.aspectRatio as string);
const accepts = computed(() => {
  return props.context.accepts as string[];
});

const currentValue = computed({
  get() {
    if (!props.context._value) {
      return [];
    }
    if (multiple.value) {
      return props.context._value as string[];
    }
    return [props.context._value as string];
  },
  set(value: string[]) {
    props.context.node.input(value);
  },
});

function onAttachmentsSelect(attachments: AttachmentLike[]) {
  if (!attachments.length) {
    return;
  }
  if (multiple.value) {
    props.context.node.input([
      ...currentValue.value,
      ...attachments
        .map((attachment) => utils.attachment.getUrl(attachment))
        .filter(Boolean),
    ]);
  } else {
    props.context.node.input(utils.attachment.getUrl(attachments[0]));
  }
}

function onAttachmentReplace(index: number, attachments: AttachmentLike[]) {
  if (!attachments.length) {
    return;
  }
  if (multiple.value) {
    const newAttachments = [...currentValue.value];

    const url = utils.attachment.getUrl(attachments[0]);
    if (!url) {
      return;
    }

    newAttachments[index] = url;
    props.context.node.input(newAttachments);
  } else {
    props.context.node.input(utils.attachment.getUrl(attachments[0]));
  }
}

const handleRemove = (index: number) => {
  if (multiple.value) {
    props.context.node.input(currentValue.value.filter((_, i) => i !== index));
  } else {
    props.context.node.input("");
  }
};

// The custom link panel is portaled, so only the menu that owns the open panel
// may stay open; otherwise the menu closes as usual.
const openCustomLinkKey = ref<number | "add" | null>(null);
const itemDropdowns =
  useTemplateRef<InstanceType<typeof VDropdown>[]>("itemDropdown");
const addDropdown =
  useTemplateRef<InstanceType<typeof VDropdown>>("addDropdown");

function setCustomLinkOpen(key: number | "add", open: boolean) {
  openCustomLinkKey.value = open ? key : null;
}

function onCustomLinkSubmit(url: string) {
  if (multiple.value) {
    props.context.node.input([...currentValue.value, url]);
  } else {
    props.context.node.input(url);
  }

  addDropdown.value?.hide();
}

function onLinkReplace(index: number, url: string) {
  if (multiple.value) {
    const newAttachments = [...currentValue.value];
    newAttachments[index] = url;
    props.context.node.input(newAttachments);
  } else {
    props.context.node.input(url);
  }

  itemDropdowns.value?.[index]?.hide();
}

// Drag
const container = useTemplateRef<HTMLDivElement>("container");

useDraggable(container, currentValue, {
  disabled: !multiple.value,
  draggable: "[data-draggable='true']",
});

// Permission
const canUploadAttachment = computed(() => {
  return utils.permission.has([
    "system:attachments:manage",
    "uc:attachments:manage",
  ]);
});

const canViewAttachment = computed(() => {
  return utils.permission.has([
    "system:attachments:view",
    "uc:attachments:manage",
  ]);
});
</script>
<template>
  <div ref="container" class="inline-flex w-full flex-wrap gap-2">
    <div
      v-for="(item, index) in currentValue"
      :key="item"
      data-draggable="true"
      class="group/attachment-item bg-surface relative overflow-hidden rounded-lg border"
      :style="{ width: width, aspectRatio: aspectRatio }"
    >
      <AttachmentPreview :url="item" />

      <!-- @vue-ignore -->
      <VDropdown
        ref="itemDropdown"
        class="absolute top-1 right-1 inline-flex"
        :unmount-on-hide="false"
        :auto-hide="openCustomLinkKey !== index"
      >
        <template #default="{ shown }">
          <button
            :aria-label="$t('core.common.buttons.more')"
            type="button"
            class="focus-visible:ring-ring inline-flex size-5 items-center justify-center rounded-sm transition-all focus-visible:ring-2 focus-visible:outline-hidden"
            :class="{
              'bg-primary opacity-100': shown,
              'bg-primary/80 hover:bg-primary active:bg-primary/80 opacity-0 group-focus-within/attachment-item:opacity-100 group-hover/attachment-item:opacity-100':
                !shown,
            }"
          >
            <MingcuteMore2Line
              aria-hidden="true"
              class="text-primary-foreground size-4"
            />
          </button>
        </template>
        <template #popper>
          <UploadDropdownItem
            v-if="canUploadAttachment"
            :multiple="false"
            :accepts="accepts"
            @selected="(attachments) => onAttachmentReplace(index, attachments)"
          />
          <AttachmentDropdownItem
            v-if="canViewAttachment"
            :multiple="false"
            :accepts="accepts"
            @selected="(attachments) => onAttachmentReplace(index, attachments)"
          />
          <CustomLinkDropdownItem
            :url="item"
            :open="openCustomLinkKey === index"
            @update:open="(open) => setCustomLinkOpen(index, open)"
            @submit="(url) => onLinkReplace(index, url)"
          />
          <VDropdownDivider />
          <VDropdownItem type="danger" @click="handleRemove(index)">
            {{ $t("core.common.buttons.remove") }}
          </VDropdownItem>
        </template>
      </VDropdown>
    </div>

    <!-- @vue-ignore -->
    <VDropdown
      v-if="multiple || currentValue.length === 0"
      ref="addDropdown"
      class="inline-flex"
      :style="{ width: width, aspectRatio: aspectRatio }"
      :unmount-on-hide="false"
      :auto-hide="openCustomLinkKey !== 'add'"
    >
      <button
        :aria-label="$t('core.common.buttons.add')"
        type="button"
        class="group/trigger hover:border-primary focus-visible:border-ring focus-visible:ring-ring/30 inline-flex size-full items-center justify-center rounded-lg border border-dashed transition-colors focus-visible:ring-2 focus-visible:outline-hidden"
      >
        <IconAddCircle
          aria-hidden="true"
          class="group-hover/trigger:text-primary-strong text-foreground-secondary transition-colors"
        />
      </button>
      <template #popper>
        <UploadDropdownItem
          v-if="canUploadAttachment"
          :multiple="multiple"
          :accepts="accepts"
          @selected="onAttachmentsSelect"
        />
        <AttachmentDropdownItem
          v-if="canViewAttachment"
          :multiple="multiple"
          :accepts="accepts"
          @selected="onAttachmentsSelect"
        />
        <CustomLinkDropdownItem
          :open="openCustomLinkKey === 'add'"
          @update:open="(open) => setCustomLinkOpen('add', open)"
          @submit="onCustomLinkSubmit"
        />
      </template>
    </VDropdown>
  </div>
</template>
