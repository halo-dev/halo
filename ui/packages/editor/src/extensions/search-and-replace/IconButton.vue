<script lang="ts" setup>
defineProps<{
  disabled?: boolean;
}>();
</script>
<template>
  <button
    type="button"
    class="rounded-sm p-1"
    :class="{
      'text-foreground-secondary hover:bg-surface-muted hover:text-foreground active:bg-surface-muted opacity-100':
        !disabled,
      'opacity-50': disabled,
    }"
    :disabled="disabled"
  >
    <slot />
  </button>
</template>
