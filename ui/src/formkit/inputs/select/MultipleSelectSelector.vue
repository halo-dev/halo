<script setup lang="ts">
import { computed, nextTick, ref } from "vue";
import MultipleOverflow from "./MultipleOverflow.vue";
import MultipleOverflowItem from "./MultipleOverflowItem.vue";
import MultipleSelect from "./MultipleSelect.vue";
import MultipleSelectSearchInput from "./MultipleSelectSearchInput.vue";
import type { SelectOption } from "./types";

const props = withDefaults(
  defineProps<{
    sortable: boolean;
    placeholder?: string;
    label?: string;
    selectedOptions: SelectOption[];
    searchable: boolean;
    keyword?: string;
  }>(),
  {
    placeholder: "Select...",
    label: undefined,
    keyword: "",
  }
);

const emit = defineEmits<{
  (event: "search", value: string): void;
  (event: "blur", value: FocusEvent): void;
  (event: "deleteItem", index: number, option?: SelectOption): void;
  (event: "sort", value: SelectOption[]): void;
}>();

const inputRef = ref();
const isCombinationInput = ref(false);

const handleSearch = (value: string) => {
  emit("search", value);
};

const handleCompositionEnd = () => {
  nextTick(() => {
    isCombinationInput.value = false;
  });
};

const handleSearchInputBackspace = () => {
  // If the input is in composition mode, do not delete the selected item
  if (isCombinationInput.value) {
    return;
  }
  if (!props.keyword && props.selectedOptions.length > 0) {
    emit("deleteItem", props.selectedOptions.length - 1);
  }
};

const showPlaceholder = computed(() => {
  return (
    !props.selectedOptions.length && !props.keyword && !isCombinationInput.value
  );
});

const handleFocusout = (event: FocusEvent) => {
  if (event.relatedTarget) {
    const target = event.relatedTarget as HTMLElement;
    if (target && target.closest(".select-item")) {
      event.stopPropagation();
    }
  }
};
</script>
<template>
  <MultipleOverflow
    class="cursor-text"
    :class="{
      '!cursor-pointer': !searchable,
    }"
  >
    <MultipleSelect
      :selected-options="selectedOptions"
      :sortable="sortable"
      @delete-item="(index, option) => emit('deleteItem', index, option)"
      @sort="(options) => emit('sort', options)"
    />
    <template #input>
      <MultipleOverflowItem>
        <MultipleSelectSearchInput
          ref="inputRef"
          :searchable="searchable"
          :aria-label="label"
          :model-value="keyword"
          @search="handleSearch"
          @compositionstart="isCombinationInput = true"
          @compositionend="handleCompositionEnd"
          @keydown.backspace="handleSearchInputBackspace"
          @focusout="handleFocusout"
        ></MultipleSelectSearchInput>

        <span
          v-if="showPlaceholder"
          class="pointer-events-none absolute inset-y-0 left-0 w-full truncate text-sm"
        >
          <span class="text-foreground-muted w-full">
            {{ placeholder }}
          </span>
        </span>
      </MultipleOverflowItem>
    </template>
  </MultipleOverflow>
</template>
