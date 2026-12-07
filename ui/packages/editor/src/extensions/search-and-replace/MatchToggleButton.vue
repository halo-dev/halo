<script lang="ts" setup>
defineProps<{
  isActive: boolean;
}>();
</script>
<template>
  <button
    type="button"
    class="rounded-sm p-0.5 transition-all"
    :class="{
      'text-foreground-secondary hover:bg-surface-hover hover:text-foreground active:bg-surface-pressed':
        !isActive,
      'bg-primary/20 outline-primary/50 hover:bg-primary/30 text-foreground outline outline-1':
        isActive,
    }"
  >
    <slot />
  </button>
</template>
