<script setup lang="ts">
import { IconArrowLeft, IconArrowRight } from "@halo-dev/components";

defineProps<{
  index: number;
  total: number;
}>();

const emit = defineEmits<{
  (e: "prev"): void;
  (e: "next"): void;
  (e: "update:index", index: number): void;
}>();
</script>

<template>
  <div
    class="bg-surface flex items-center gap-4 rounded-full p-1 transition-all hover:shadow"
  >
    <button
      v-if="total > 1"
      type="button"
      :aria-label="$t('core.common.buttons.previous')"
      class="group focus-visible:ring-ring hover:bg-surface-muted flex h-7 w-7 items-center justify-center rounded-full bg-transparent transition-all duration-200 focus-visible:ring-2 focus-visible:outline-hidden"
      @click="emit('prev')"
    >
      <IconArrowLeft
        class="text-foreground-subtle group-hover:text-foreground"
      />
    </button>

    <div class="flex items-center gap-2">
      <button
        v-for="i in total"
        :key="i"
        type="button"
        :aria-label="`${$t('core.dashboard.widgets.presets.stack.title')} ${i}`"
        :aria-current="index === i - 1 ? 'true' : undefined"
        class="group focus-visible:ring-ring flex cursor-pointer items-center justify-center border-0 bg-transparent p-0 focus-visible:ring-2 focus-visible:outline-hidden"
        @click="emit('update:index', i - 1)"
      >
        <span
          aria-hidden="true"
          class="h-2 w-2 transform rounded-full transition-all duration-200 ease-in-out"
          :class="{
            'bg-primary scale-150': index === i - 1,
            'bg-border-strong group-hover:bg-foreground-subtle':
              index !== i - 1,
          }"
        />
      </button>
    </div>

    <button
      v-if="total > 1"
      type="button"
      :aria-label="$t('core.common.buttons.next')"
      class="group focus-visible:ring-ring hover:bg-surface-muted flex h-7 w-7 items-center justify-center rounded-full bg-transparent transition-all duration-200 focus-visible:ring-2 focus-visible:outline-hidden"
      @click="emit('next')"
    >
      <IconArrowRight
        class="text-foreground-subtle group-hover:text-foreground"
      />
    </button>
  </div>
</template>
