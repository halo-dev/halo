<script lang="ts" setup>
import { ComboboxInput } from "reka-ui";

withDefaults(
  defineProps<{
    searchable: boolean;
    ariaLabel?: string;
    modelValue?: string;
  }>(),
  {
    ariaLabel: undefined,
    modelValue: "",
  }
);

const emit = defineEmits<{
  (event: "search", value: string, e?: Event): void;
  (event: "enter", value: string): void;
}>();

const handleSearch = (value: string) => {
  emit("search", value);
};
</script>

<template>
  <div class="relative w-full cursor-text">
    <span class="relative flex w-full">
      <ComboboxInput
        :model-value="modelValue"
        :readonly="!searchable"
        :aria-label="ariaLabel"
        class="m-0 h-full w-full cursor-auto !appearance-none border-none bg-transparent p-0 ps-0 pe-0 text-base outline-hidden"
        :class="{
          '!cursor-pointer': !searchable,
        }"
        @update:model-value="handleSearch"
      />
    </span>
    <span
      class="pointer-events-none absolute inset-y-0 left-0 w-full truncate text-sm"
    >
      <slot name="placeholder"></slot>
    </span>
  </div>
</template>
