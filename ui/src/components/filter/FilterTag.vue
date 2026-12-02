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
    <span v-if="$slots.default" class="text-xs text-white transition-all">
      <slot />
    </span>
    <div
      class="h-4 w-4 rounded-full ring-white transition-all group-hover:ring-1"
      @click="emit('close')"
    >
      <IconCloseCircle
        class="h-4 w-4 text-gray-200 transition-all group-hover:text-white"
      />
    </div>
  </div>
</template>
