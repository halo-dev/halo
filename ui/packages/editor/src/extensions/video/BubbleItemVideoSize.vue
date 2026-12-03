<script setup lang="ts">
import { VPopover } from "@halo-dev/components";
import { computed } from "vue";
import MdiImageSizeSelectActual from "~icons/mdi/image-size-select-actual";
import MdiImageSizeSelectLarge from "~icons/mdi/image-size-select-large";
import MdiImageSizeSelectSmall from "~icons/mdi/image-size-select-small";
import Input from "@/components/base/Input.vue";
import BubbleButton from "@/components/bubble/BubbleButton.vue";
import { i18n } from "@/locales";
import type { BubbleItemComponentProps } from "@/types";
import { ExtensionVideo } from "./index";

const props = defineProps<BubbleItemComponentProps>();

const width = computed({
  get: () => {
    return props.editor.getAttributes(ExtensionVideo.name).width;
  },
  set: (width: string) => {
    handleSetSize({ width, height: height.value });
  },
});

const height = computed({
  get: () => {
    return props.editor.getAttributes(ExtensionVideo.name).height;
  },
  set: (height: string) => {
    handleSetSize({ width: width.value, height });
  },
});

function handleSetSize(size: { width?: string; height?: string }) {
  props.editor
    .chain()
    .updateAttributes(ExtensionVideo.name, size)
    .setNodeSelection(props.editor.state.selection.from)
    .focus()
    .run();
}

const presetSizes = [
  {
    width: "25%",
    height: "auto",
    icon: MdiImageSizeSelectSmall,
    title: i18n.global.t("editor.extensions.video.small_size"),
  },
  {
    width: "50%",
    height: "auto",
    icon: MdiImageSizeSelectLarge,
    title: i18n.global.t("editor.extensions.video.medium_size"),
  },
  {
    width: "100%",
    height: "auto",
    icon: MdiImageSizeSelectActual,
    title: i18n.global.t("editor.extensions.video.large_size"),
  },
];
</script>

<template>
  <VPopover v-if="visible?.({ editor })" :offset="10">
    <BubbleButton
      :title="i18n.global.t('editor.extensions.video.resize')"
      show-more-indicator
    >
      <template #icon>
        <MdiImageSizeSelectSmall />
      </template>
    </BubbleButton>
    <template #content>
      <div class="flex w-56 flex-col gap-3">
        <div class="flex flex-col items-center gap-3">
          <Input
            v-model="width"
            :label="i18n.global.t('editor.common.width')"
            :tooltip="i18n.global.t('editor.common.tooltip.custom_width_input')"
          />
          <Input
            v-model="height"
            :label="i18n.global.t('editor.common.height')"
            :tooltip="
              i18n.global.t('editor.common.tooltip.custom_height_input')
            "
          />
        </div>

        <div class="bg-surface-muted flex items-center gap-1 rounded-md p-1">
          <button
            v-for="item in presetSizes"
            :key="item.width"
            v-tooltip="item.title"
            type="button"
            class="text-foreground-secondary hover:text-foreground inline-flex flex-1 items-center justify-center rounded-sm px-2 py-1.5 transition-all"
            :class="{
              'bg-surface text-foreground':
                item.width === width && item.height === height,
            }"
            @click="handleSetSize({ width: item.width, height: item.height })"
          >
            <component :is="item.icon" />
          </button>
        </div>
      </div>
    </template>
  </VPopover>
</template>
