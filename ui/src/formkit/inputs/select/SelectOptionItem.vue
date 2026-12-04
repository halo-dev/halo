<script lang="ts" setup>
import type { SelectOption } from "./types";

defineProps<{
  option: SelectOption;
}>();

const handleIconLoadError = (event: Event) => {
  const target = event.target as HTMLImageElement;
  target.hidden = true;
};
</script>

<template>
  <div
    class="flex min-h-[var(--ui-control-height-md)] w-full items-center gap-3 rounded-sm px-[var(--ui-control-padding-x-md)] py-1.5"
  >
    <img
      v-if="option.icon"
      :src="option.icon"
      alt=""
      aria-hidden="true"
      class="shrink-0 rounded-sm object-contain"
      :class="option.description ? 'h-8 w-8' : 'h-5 w-5'"
      loading="lazy"
      referrerpolicy="no-referrer"
      @error="handleIconLoadError"
    />
    <span class="min-w-0 flex-1">
      <span class="block truncate text-sm leading-5 text-inherit">
        {{ option.label }}
      </span>
      <span
        v-if="option.description"
        class="text-foreground-muted block truncate text-xs leading-4"
      >
        {{ option.description }}
      </span>
    </span>
  </div>
</template>
