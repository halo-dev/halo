<script lang="ts" setup>
import { ref, watchEffect } from "vue";
import MingcuteInformationLine from "~icons/mingcute/information-line";

const modelValue = defineModel<string | number | undefined>({
  default: "",
});

const props = withDefaults(
  defineProps<{
    type?: string;
    label?: string;
    help?: boolean;
    placeholder?: string;
    tooltip?: string;
    autoFocus?: boolean;
  }>(),
  {
    type: "text",
    label: undefined,
    help: undefined,
    placeholder: undefined,
    tooltip: undefined,
    autoFocus: false,
  }
);

const emit = defineEmits<{
  (event: "focus"): void;
}>();

const inputRef = ref<HTMLInputElement>();

watchEffect(() => {
  if (inputRef.value) {
    if (props.autoFocus) {
      setTimeout(() => {
        inputRef.value?.focus();
      }, 100);
    }
  }
});
</script>

<template>
  <div class="group relative h-11 w-full" :class="{ 'mt-2': !!label }">
    <label
      v-if="label"
      class="bg-surface absolute -top-2 left-2 inline-block rounded-md px-1 text-xs text-gray-500 group-focus-within:text-gray-900"
    >
      {{ label }}
    </label>
    <input
      ref="inputRef"
      v-model.lazy.trim="modelValue"
      :type="type"
      class="focus:!ring-ring bg-surface text-foreground ring-input placeholder:text-foreground-subtle block size-full rounded-md px-3 text-sm ring-1 transition-all focus:!ring-1"
      :placeholder="placeholder"
      @focus="emit('focus')"
    />
    <MingcuteInformationLine
      v-if="tooltip"
      v-tooltip="tooltip"
      class="hover:text-primary-strong absolute top-1/2 right-2 size-4 -translate-y-1/2 text-gray-500 transition-colors"
    />
    <span v-if="help" class="line-clamp-1 text-xs text-gray-500">
      {{ help }}
    </span>
  </div>
</template>
