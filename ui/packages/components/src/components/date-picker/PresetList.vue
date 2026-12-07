<script lang="ts" setup>
import type { DatePickerPreset, DateRangeValue } from "./types";

const props = defineProps<{
  presets: DatePickerPreset<DateRangeValue>[];
}>();

const emit = defineEmits<{
  (event: "select", value: DateRangeValue): void;
}>();

function onSelect(preset: DatePickerPreset<DateRangeValue>) {
  const value =
    typeof preset.value === "function" ? preset.value() : preset.value;
  emit("select", value);
}
</script>

<template>
  <div class="border-border flex w-28 shrink-0 flex-col gap-0.5 border-r p-2">
    <button
      v-for="preset in props.presets"
      :key="preset.label"
      type="button"
      class="focus-visible:ring-ring text-foreground-secondary hover:bg-surface-hover hover:text-foreground rounded-base px-2 py-1.5 text-left text-sm whitespace-nowrap transition-colors focus-visible:ring-2 focus-visible:outline-hidden"
      @click="onSelect(preset)"
    >
      {{ preset.label }}
    </button>
  </div>
</template>
