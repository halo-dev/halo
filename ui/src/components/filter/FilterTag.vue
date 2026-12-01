<script lang="ts" setup>
import { IconCloseCircle } from "@halo-dev/components";

const emit = defineEmits<{
  (event: "close"): void;
}>();
</script>

<template>
  <div
    class="group bg-primary ring-primary hover:ring-primary/50 inline-flex cursor-pointer items-center justify-center gap-1.5 rounded-full px-2 py-1 ring-1 transition-all duration-300 hover:shadow-xs"
  >
    <span
      v-if="$slots.default"
      class="text-primary-foreground text-xs transition-all"
    >
      <slot />
    </span>
    <div
      class="ring-primary-foreground/60 h-4 w-4 rounded-full transition-all group-hover:ring-1"
      @click="emit('close')"
    >
      <IconCloseCircle
        class="text-primary-foreground/70 group-hover:text-primary-foreground h-4 w-4 transition-all"
      />
    </div>
  </div>
</template>
