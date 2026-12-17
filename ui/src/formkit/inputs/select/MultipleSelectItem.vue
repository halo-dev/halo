<script lang="ts" setup>
import { IconClose } from "@halo-dev/components";

const emit = defineEmits<{
  (event: "deleteSelectItem"): void;
}>();
</script>
<template>
  <div
    class="bg-surface-muted text-foreground inline-flex items-center self-center rounded-sm px-2 py-1 text-sm font-medium select-none"
  >
    <slot></slot>
    <button
      :aria-label="$t('core.common.buttons.remove')"
      class="inline-flex items-center rounded-xs"
      type="button"
      @click.stop="emit('deleteSelectItem')"
    >
      <IconClose
        aria-hidden="true"
        class="text-foreground-subtle hover:text-foreground-secondary h-4 w-4"
      />
    </button>
  </div>
</template>
