<script setup lang="ts">
defineProps<{
  title?: string;
  bodyClass?: string[];
}>();
</script>
<template>
  <div
    class="bg-surface ring-border flex h-full w-full flex-col overflow-hidden rounded-lg shadow-xs ring-1"
  >
    <div
      v-if="title || $slots.title || $slots.actions"
      class="border-border flex h-10 flex-none items-center justify-between border-b px-4"
    >
      <slot name="title">
        <div class="flex-1 shrink text-base font-medium">
          {{ title }}
        </div>
      </slot>
      <div class="flex-none text-base font-medium">
        <slot name="actions" />
      </div>
    </div>
    <div :class="bodyClass" class="min-h-0 w-full flex-1 shrink">
      <slot />
    </div>
  </div>
</template>
