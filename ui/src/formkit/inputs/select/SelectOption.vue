<script lang="ts" setup>
import { VLoading } from "@halo-dev/components";
import { vScroll } from "@vueuse/components";
import type { UseScrollReturn } from "@vueuse/core";
import { ComboboxItem } from "reka-ui";
import { computed, ref } from "vue";
import { isFalse } from "./isFalse";
import SelectOptionItem from "./SelectOptionItem.vue";
import type { SelectOption } from "./types";

const props = defineProps<{
  options: SelectOption[];
  selectedOptions?: SelectOption[];
  multiple: boolean;
  maxCount: number;
  nextLoading: boolean;
}>();

const emit = defineEmits<{ (event: "loadMore"): void }>();

const selectOptionRef = ref<HTMLElement>();

const selectedValues = computed(() =>
  props.selectedOptions?.map((option) => option.value)
);

const reachMaximumLimit = computed(() => {
  if (!props.multiple || isNaN(props.maxCount)) {
    return false;
  }
  if (props.selectedOptions && props.selectedOptions.length >= props.maxCount) {
    return true;
  }
  return false;
});

const isDisabled = (option: SelectOption) => {
  const attrs = option.attrs as Record<string, unknown>;
  return (
    (reachMaximumLimit.value &&
      selectedValues.value &&
      !selectedValues.value.includes(option.value)) ||
    !isFalse(attrs?.disabled as string | boolean | undefined)
  );
};

const isSelected = (option: SelectOption) =>
  !!selectedValues.value?.includes(option.value);

const handleOptionScroll = (state: UseScrollReturn) => {
  if (selectOptionRef.value) {
    const scrollHeight = (selectOptionRef.value as HTMLElement).scrollHeight;
    const clientHeight = (selectOptionRef.value as HTMLElement).clientHeight;
    const scrollPercentage =
      (state.y.value / (scrollHeight - clientHeight)) * 100;
    if (scrollPercentage > 50) {
      emit("loadMore");
    }
  }
};
</script>

<template>
  <div
    ref="selectOptionRef"
    v-scroll="handleOptionScroll"
    class="select max-h-64 overflow-y-auto p-1.5"
  >
    <ComboboxItem
      v-for="option in options"
      :key="option.value"
      :value="option"
      :text-value="option.label"
      :disabled="isDisabled(option)"
      class="select-option-item w-full rounded-sm"
      :class="{
        'selected !bg-primary-soft text-primary-strong': isSelected(option),
        'data-[highlighted]:bg-surface-hover':
          !isDisabled(option) && !isSelected(option),
        'cursor-pointer': !isDisabled(option),
        'cursor-not-allowed opacity-25': isDisabled(option),
      }"
      @mousedown.prevent
    >
      <SelectOptionItem :option="option" />
    </ComboboxItem>
    <div v-if="nextLoading">
      <VLoading></VLoading>
    </div>
  </div>
</template>
<style>
.select-option-item:has(+ .select-option-item:not(.selected))
  + .select-option-item.selected {
  border-end-start-radius: 0;
  border-end-end-radius: 0;
}

.select-option-item.selected + .select-option-item.selected {
  border-start-start-radius: 0;
  border-start-end-radius: 0;
}

.select-option-item.selected:has(+ .select-option-item.selected) {
  border-end-start-radius: 0;
  border-end-end-radius: 0;
}

.select-option-item.selected + .select-option-item:not(.selected) {
  border-start-start-radius: 0;
  border-start-end-radius: 0;
}
</style>
