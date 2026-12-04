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
    <button
      :aria-label="$t('core.common.buttons.remove')"
      class="ring-primary-foreground/60 flex h-4 w-4 items-center justify-center rounded-full transition-all group-hover:ring-1"
      type="button"
      @click="emit('close')"
    >
      <IconCloseCircle
        aria-hidden="true"
        class="text-primary-foreground/70 group-hover:text-primary-foreground h-4 w-4 transition-all"
      />
    </button>
  </div>
</template>
