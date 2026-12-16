<script lang="ts" setup>
import { TimeFieldInput, TimeFieldRoot, type TimeValue } from "reka-ui";
import { computed } from "vue";
import { useComponentsI18n } from "../../locales";
import { formatTimeString, resolveTime } from "./date-utils";

const props = withDefaults(
  defineProps<{
    modelValue?: string;
    locale?: string;
    hourCycle?: 12 | 24;
    disabled?: boolean;
    readonly?: boolean;
  }>(),
  {
    modelValue: undefined,
    locale: undefined,
    hourCycle: 24,
    disabled: false,
    readonly: false,
  }
);

const emit = defineEmits<{
  (event: "update:modelValue", value?: string): void;
}>();

const { locale: componentsLocale } = useComponentsI18n();

const resolvedLocale = computed(() => props.locale ?? componentsLocale.value);

const timeValue = computed(() => resolveTime(props.modelValue));

function onUpdate(value?: TimeValue) {
  if (props.disabled || props.readonly) {
    return;
  }

  emit("update:modelValue", formatTimeString(value));
}

const segmentClasses =
  "inline-flex min-w-5 items-center justify-center rounded-base px-0.5 text-center outline-hidden transition-colors focus:bg-primary/10 data-[disabled]:text-foreground-subtle";
</script>

<template>
  <div
    class="focus-within:border-ring focus-within:ring-ring/30 border-input inline-flex h-[var(--ui-control-height-md)] items-center rounded-md border px-[var(--ui-control-padding-x-md)] text-[length:var(--ui-control-font-size-md)] leading-[var(--ui-control-line-height-md)] transition-colors focus-within:ring-2"
    :class="
      disabled
        ? 'bg-surface-subtle cursor-not-allowed opacity-60'
        : readonly
          ? 'bg-surface-muted/50 cursor-default'
          : 'bg-surface'
    "
  >
    <TimeFieldRoot
      v-slot="{ segments }"
      :model-value="timeValue"
      :locale="resolvedLocale"
      :hour-cycle="hourCycle"
      granularity="minute"
      :disabled="disabled"
      :readonly="readonly"
      class="inline-flex items-center"
      @update:model-value="onUpdate"
    >
      <TimeFieldInput
        v-for="(segment, index) in segments"
        :key="`${segment.part}-${index}`"
        :part="segment.part"
        :class="
          segment.part === 'literal'
            ? 'text-foreground-subtle px-0.5'
            : segmentClasses
        "
      >
        {{ segment.value }}
      </TimeFieldInput>
    </TimeFieldRoot>
  </div>
</template>
