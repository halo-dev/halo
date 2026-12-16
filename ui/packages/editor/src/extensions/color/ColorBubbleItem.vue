<script lang="ts" setup>
import { BubbleButton } from "@/components";
import ColorPickerDropdown from "@/components/common/ColorPickerDropdown.vue";
import { i18n } from "@/locales";
import type { BubbleItemComponentProps } from "@/types";

const props = defineProps<BubbleItemComponentProps>();

function handleSetColor(color?: string) {
  if (!color) {
    return;
  }
  // Applying a color must not refocus the editor: the picker stays open while
  // the user drags, and stealing focus moves the caret and the floating panels.
  props.editor?.chain().setColor(color).run();
}

function handleUnsetColor() {
  props.editor?.chain().focus().unsetColor().run();
}
</script>

<template>
  <ColorPickerDropdown @update:model-value="handleSetColor">
    <BubbleButton
      v-if="!visible || visible({ editor })"
      :title="i18n.global.t('editor.common.color')"
      :is-active="isActive?.({ editor })"
    >
      <template #icon>
        <component :is="icon" :style="iconStyle" />
      </template>
    </BubbleButton>
    <template #prefix>
      <div class="p-1">
        <button
          class="hover:bg-surface-hover focus-visible:ring-ring flex w-full cursor-pointer items-center gap-2 rounded-sm p-1 focus-visible:ring-2 focus-visible:outline-hidden"
          type="button"
          @click="handleUnsetColor"
        >
          <div
            class="ring-offset-surface ring-border size-5 cursor-pointer rounded-xs bg-black ring-offset-1 hover:ring-1"
          ></div>
          <span class="text-foreground-secondary text-xs">
            {{ i18n.global.t("editor.common.button.restore_default") }}
          </span>
        </button>
      </div>
    </template>
  </ColorPickerDropdown>
</template>
