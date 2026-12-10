<script lang="ts" setup>
import { IconEye } from "@halo-dev/components";

withDefaults(
  defineProps<{
    label?: string;
  }>(),
  {
    label: undefined,
  }
);

const emit = defineEmits<{
  preview: [];
  clear: [];
}>();
</script>

<template>
  <button
    type="button"
    class="ui-theme-preview-trigger bg-surface text-foreground-muted border-border hover:text-foreground focus-visible:ring-ring absolute top-1.5 right-1.5 z-10 grid size-6 place-items-center rounded-full border shadow-sm transition focus-visible:ring-2 focus-visible:outline-hidden"
    :aria-label="label"
    :title="label"
    @mouseenter="emit('preview')"
    @mouseleave="emit('clear')"
    @focus="emit('preview')"
    @blur="emit('clear')"
    @click.stop="emit('preview')"
  >
    <IconEye class="size-3.5" />
  </button>
</template>

<style scoped>
.ui-theme-preview-trigger {
  opacity: 0;
}

.group:hover .ui-theme-preview-trigger,
.group:focus-within .ui-theme-preview-trigger {
  opacity: 1;
}
</style>
