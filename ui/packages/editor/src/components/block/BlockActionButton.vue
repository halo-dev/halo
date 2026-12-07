<script lang="ts" setup>
import { vTooltip } from "@halo-dev/components";

withDefaults(
  defineProps<{
    tooltip?: string;
    selected?: boolean;
    disabled?: boolean;
    isActive?: boolean;
    visible?: boolean;
  }>(),
  {
    tooltip: undefined,
    selected: false,
    disabled: false,
    isActive: false,
    visible: true,
  }
);
</script>

<template>
  <button
    v-if="visible"
    v-tooltip="tooltip"
    type="button"
    class="editor-block__actions-button"
    :class="{
      'editor-block__actions-button--selected': selected,
      'editor-block__actions-button--active': isActive,
    }"
    :disabled="disabled"
  >
    <slot name="icon" />
  </button>
</template>

<style>
@reference "../../styles/tailwind.css";

.editor-block__actions-button {
  @apply text-foreground-secondary hover:bg-surface-hover active:!bg-surface-pressed inline-flex size-8 items-center justify-center rounded-md text-lg;

  &.editor-block__actions-button--selected {
    @apply bg-surface-selected;
  }

  &.editor-block__actions-button--active {
    @apply bg-surface-selected;
  }
}
</style>
