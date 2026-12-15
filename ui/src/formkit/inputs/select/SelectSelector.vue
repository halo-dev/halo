<script setup lang="ts">
import { computed, nextTick, ref } from "vue";
import SelectSearchInput from "./SelectSearchInput.vue";
import type { SelectOption } from "./types";

const props = withDefaults(
  defineProps<{
    placeholder?: string;
    label?: string;
    selectedOptions: SelectOption[];
    isDropdownVisible: boolean;
    searchable: boolean;
    keyword?: string;
  }>(),
  {
    placeholder: undefined,
    label: undefined,
    keyword: "",
  }
);

const emit = defineEmits<{
  (event: "search", value: string, e?: Event): void;
}>();

const selectLabel = computed(() => {
  if (props.selectedOptions && props.selectedOptions.length > 0) {
    return props.selectedOptions[0].label.toString();
  }
  return undefined;
});

const isComposing = ref(false);

const handleCompositionEnd = () => {
  nextTick(() => {
    isComposing.value = false;
  });
};

const showPlaceholder = computed(() => {
  return !props.keyword && !isComposing.value;
});
</script>

<template>
  <SelectSearchInput
    :searchable="searchable"
    :aria-label="label"
    :model-value="keyword"
    @search="(value, event) => emit('search', value, event)"
    @compositionstart="isComposing = true"
    @compositionend="handleCompositionEnd"
  >
    <template #placeholder>
      <span
        v-if="showPlaceholder"
        :class="{
          'text-foreground-muted': isDropdownVisible || !selectLabel,
        }"
      >
        {{ selectLabel || placeholder }}
      </span>
    </template>
  </SelectSearchInput>
</template>
