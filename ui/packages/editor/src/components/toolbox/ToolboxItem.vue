<script lang="ts" setup>
import type { ToolboxItemComponentProps } from "@/types";

defineProps<ToolboxItemComponentProps>();
</script>

<template>
  <button
    type="button"
    role="menuitem"
    tabindex="-1"
    class="group hover:bg-surface-hover focus-visible:bg-surface-hover focus-visible:ring-ring my-1.5 flex w-full cursor-pointer flex-row items-center gap-3 rounded-sm px-1.5 py-1 text-left transition-colors first:mt-0 last:mb-0 focus-visible:ring-2 focus-visible:outline-hidden focus-visible:ring-inset"
    :aria-label="title"
    @click="action?.()"
  >
    <div
      class="group-hover:bg-surface bg-surface-muted size-7 flex-none rounded-sm p-1.5"
    >
      <component :is="icon" class="size-full" />
    </div>

    <div class="flex min-w-0 flex-1 shrink flex-col gap-0.5">
      <span
        class="text-foreground-secondary group-hover:text-foreground line-clamp-1 text-sm group-hover:font-medium"
        :title="title"
      >
        {{ title }}
      </span>
      <span
        v-if="description"
        class="text-foreground-muted line-clamp-2 text-xs"
        :title="description"
      >
        {{ description }}
      </span>
    </div>
  </button>
</template>
