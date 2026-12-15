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
  <div
    class="group relative h-[var(--ui-control-height-lg)] w-full"
    :class="{ 'mt-2': !!label }"
  >
    <label
      v-if="label"
      class="bg-surface text-foreground-muted group-focus-within:text-foreground absolute -top-2 left-2 inline-block rounded-md px-1 text-xs"
    >
      {{ label }}
    </label>
    <input
      ref="inputRef"
      v-model.lazy.trim="modelValue"
      :type="type"
      class="focus:border-ring focus:ring-ring/30 bg-surface text-foreground border-input placeholder:text-foreground-muted block size-full rounded-md border border-solid px-[var(--ui-control-padding-x-lg)] text-[length:var(--ui-control-font-size-lg)] leading-[var(--ui-control-line-height-lg)] transition-all focus:ring-2"
      :placeholder="placeholder"
      @focus="emit('focus')"
    />
    <MingcuteInformationLine
      v-if="tooltip"
      v-tooltip="tooltip"
      class="hover:text-primary-strong text-foreground-muted absolute top-1/2 right-2 size-4 -translate-y-1/2 transition-colors"
    />
    <span v-if="help" class="text-foreground-muted line-clamp-1 text-xs">
      {{ help }}
    </span>
  </div>
</template>
