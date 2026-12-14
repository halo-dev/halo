<script lang="ts" setup>
import { ComboboxInput } from "reka-ui";
import { nextTick, ref, watch } from "vue";

const props = withDefaults(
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

const inputMirrorRef = ref<HTMLSpanElement | null>(null);
const searchInputContainerRef = ref<HTMLSpanElement | null>(null);

watch(
  () => props.modelValue,
  () => {
    nextTick(() => {
      if (searchInputContainerRef.value && inputMirrorRef.value) {
        searchInputContainerRef.value.style.width =
          inputMirrorRef.value.offsetWidth + 10 + "px";
      }
    });
  },
  {
    immediate: true,
  }
);

const handleSearch = (value: string) => {
  emit("search", value);
};
</script>

<template>
  <div class="relative max-w-full cursor-text">
    <span ref="searchInputContainerRef" class="relative flex max-w-full">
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
      <span
        ref="inputMirrorRef"
        class="invisible absolute start-0 end-auto m-0 border-none p-0 text-base whitespace-pre outline-hidden"
        aria-hidden="true"
      >
        {{ modelValue }}
        &nbsp;
      </span>
    </span>
  </div>
</template>
