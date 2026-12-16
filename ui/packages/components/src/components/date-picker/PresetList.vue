<script lang="ts" setup>
import type { DatePickerPreset, DateRangeValue } from "./types";

const props = withDefaults(
  defineProps<{
    presets: DatePickerPreset<DateRangeValue>[];
    disabled?: boolean;
    readonly?: boolean;
  }>(),
  {
    disabled: false,
    readonly: false,
  }
);

const emit = defineEmits<{
  (event: "select", value: DateRangeValue): void;
}>();

function onSelect(preset: DatePickerPreset<DateRangeValue>) {
  if (props.disabled || props.readonly) {
    return;
  }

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
      :disabled="disabled || readonly"
      class="focus-visible:ring-ring text-foreground-secondary hover:bg-surface-hover hover:text-foreground rounded-base disabled:opacity-disabled px-2 py-1.5 text-left text-sm whitespace-nowrap transition-colors focus-visible:ring-2 focus-visible:outline-hidden disabled:cursor-not-allowed"
      @click="onSelect(preset)"
    >
      {{ preset.label }}
    </button>
  </div>
</template>
