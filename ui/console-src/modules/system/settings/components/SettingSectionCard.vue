<script lang="ts" setup>
import { VCard } from "@halo-dev/components";
import type { Component } from "vue";

withDefaults(
  defineProps<{
    title: string;
    icon: Component;
    editing?: boolean;
    flush?: boolean;
    /** Field labels matching the page search, shown under the header. */
    searchHits?: string[];
  }>(),
  {
    editing: false,
    flush: false,
    searchHits: () => [],
  }
);
</script>

<template>
  <VCard
    :flush="flush"
    :class="{ 'setting-section-card--editing': editing }"
    class="setting-section-card"
  >
    <template #title>
      <span class="flex min-w-0 items-center gap-2">
        <component
          :is="icon"
          class="text-foreground-muted size-4 flex-none"
          aria-hidden="true"
        />
        <span class="truncate">{{ title }}</span>
      </span>
    </template>
    <template v-if="$slots.actions" #actions>
      <slot name="actions" />
    </template>
    <template v-if="searchHits.length" #toolbar>
      <div class="flex flex-wrap gap-1.5">
        <span
          v-for="hit in searchHits"
          :key="hit"
          class="bg-surface text-foreground-secondary ring-border rounded-base px-2 py-0.5 text-xs font-medium ring-1"
        >
          {{ hit }}
        </span>
      </div>
    </template>
    <slot />
  </VCard>
</template>

<style scoped>
.setting-section-card {
  transition: box-shadow 0.15s ease;
}

.setting-section-card--editing {
  --v-card-border-color: var(--ui-color-primary);
}

/* Keep the title and the Cancel/Save actions reachable while the form scrolls. */
.setting-section-card--editing :deep(.card-header) {
  position: sticky;
  top: var(--settings-sticky-offset, 0px);
  z-index: 4;
  background-color: var(--ui-color-surface);
}
</style>
