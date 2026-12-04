<script lang="ts" setup>
import { IconClose } from "@halo-dev/components";

const emit = defineEmits<{
  (event: "deleteSelectItem"): void;
}>();
</script>
<template>
  <div
    class="inline-flex items-center self-center rounded-sm bg-gray-200 px-2 py-1 text-sm font-medium text-gray-800 select-none"
  >
    <slot></slot>
    <button
      :aria-label="$t('core.common.buttons.remove')"
      class="inline-flex items-center"
      type="button"
      @click.stop="emit('deleteSelectItem')"
    >
      <IconClose
        aria-hidden="true"
        class="h-4 w-4 text-gray-400 hover:text-gray-700"
      />
    </button>
  </div>
</template>
