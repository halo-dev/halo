<script lang="ts" setup>
defineProps<{
  label?: string;
}>();
</script>

<template>
  <div
    class="grid grid-cols-1 gap-1 sm:grid-cols-[minmax(0,10rem)_minmax(0,1fr)]! sm:gap-4!"
  >
    <dt class="text-foreground-secondary text-sm font-medium">
      <slot name="label">{{ label }}</slot>
    </dt>
    <dd class="text-foreground min-w-0 text-sm break-words">
      <slot />
    </dd>
  </div>
</template>
