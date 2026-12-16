<script lang="ts" setup>
import { computed, h, inject, onBeforeUnmount, onMounted } from "vue";
import { IconArrowDown } from "../../icons/icons";
import DateRangePickerDropdown from "../date-picker/DateRangePickerDropdown.vue";
import type {
  DatePickerPreset,
  DateRangePickerDropdownMode,
  DateRangeValue,
} from "../date-picker/types";
import type { VPopoverPlacement } from "../popover";
import { filterBarKey } from "./bar";
import FilterDateRangeOptions from "./FilterDateRangeOptions.vue";
import { filterTriggerValueClasses, getFilterTriggerClasses } from "./trigger";
import type { FilterDropdownVariant } from "./types";

const props = withDefaults(
  defineProps<{
    /**
     * Text displayed on the trigger, for example "Created at".
     */
    label: string;
    modelValue?: DateRangeValue;
    /**
     * `date-range` closes automatically after a complete range is selected.
     * `datetime-range` commits with the confirm button.
     */
    mode?: DateRangePickerDropdownMode;
    /**
     * Style of the trigger button. Ignored when the dropdown is rendered
     * inside a `VFilterBar`, which always uses the compact filter style.
     */
    variant?: FilterDropdownVariant;
    presets?: DatePickerPreset<DateRangeValue>[];
    disabled?: boolean;
    readonly?: boolean;
    placement?: VPopoverPlacement;
    panelWidth?: string;
    rangeSeparator?: string;
    confirmLabel?: string;
    clearLabel?: string;
    hourCycle?: 12 | 24;
    startTimeLabel?: string;
    endTimeLabel?: string;
    locale?: string;
  }>(),
  {
    modelValue: undefined,
    mode: "date-range",
    variant: "default",
    presets: undefined,
    disabled: false,
    readonly: false,
    placement: "bottom-start",
    panelWidth: undefined,
    rangeSeparator: " ~ ",
    confirmLabel: undefined,
    clearLabel: undefined,
    hourCycle: 24,
    startTimeLabel: undefined,
    endTimeLabel: undefined,
    locale: undefined,
  }
);

const emit = defineEmits<{
  (event: "update:modelValue", value?: DateRangeValue): void;
}>();

const bar = inject(filterBarKey, null);
const barEntryId = Symbol("filter-date-range-dropdown");

const isActive = computed(
  () => !!props.modelValue?.start || !!props.modelValue?.end
);

const displayRange = computed(() => {
  const value = props.modelValue;

  if (!value?.start && !value?.end) {
    return "";
  }

  const formatValue = (part?: string) => {
    if (!part) {
      return "…";
    }

    return props.mode === "datetime-range" ? part.replace("T", " ") : part;
  };

  return `${formatValue(value.start)}${props.rangeSeparator}${formatValue(
    value.end
  )}`;
});

function clear() {
  if (props.disabled || props.readonly) {
    return;
  }

  emit("update:modelValue", undefined);
}

function onUpdate(value?: DateRangeValue) {
  if (props.disabled || props.readonly) {
    return;
  }

  emit("update:modelValue", value);
}

const triggerVariant = computed(() => (bar ? "inline" : props.variant));

function renderPanel() {
  return h(FilterDateRangeOptions, {
    modelValue: props.modelValue,
    mode: props.mode,
    presets: props.presets,
    disabled: props.disabled,
    readonly: props.readonly,
    confirmLabel: props.confirmLabel,
    clearLabel: props.clearLabel,
    hourCycle: props.hourCycle,
    startTimeLabel: props.startTimeLabel,
    endTimeLabel: props.endTimeLabel,
    locale: props.locale,
    "onUpdate:modelValue": onUpdate,
  });
}

onMounted(() => {
  bar?.register(barEntryId, {
    getLabel: () => props.label,
    isActive: () => isActive.value,
    isDisabled: () => props.disabled,
    getSummary: () => displayRange.value,
    clear,
    getCanClear: () => !props.disabled && !props.readonly,
    getPanelWidth: () => props.panelWidth ?? "42rem",
    renderPanel,
  });
});

onBeforeUnmount(() => {
  bar?.unregister(barEntryId);
});

defineExpose({
  clear,
});
</script>

<template>
  <DateRangePickerDropdown
    :model-value="modelValue"
    :mode="mode"
    :disabled="disabled"
    :readonly="readonly"
    :placement="placement"
    :panel-width="panelWidth"
    :panel-label="label"
    :presets="presets"
    :confirm-label="confirmLabel"
    :clear-label="clearLabel"
    :hour-cycle="hourCycle"
    :start-time-label="startTimeLabel"
    :end-time-label="endTimeLabel"
    :locale="locale"
    @update:model-value="onUpdate"
  >
    <template #trigger="{ open }">
      <button
        type="button"
        :class="
          getFilterTriggerClasses({
            selected: isActive,
            open,
            variant: triggerVariant,
          })
        "
        :disabled="disabled"
        aria-haspopup="dialog"
        :aria-expanded="open"
      >
        <span class="flex min-w-0 items-center gap-1.5">
          <span class="text-foreground-muted shrink-0 font-normal">{{
            label
          }}</span>
          <span
            v-if="isActive"
            data-filter-trigger-value
            :class="filterTriggerValueClasses"
          >
            {{ displayRange }}
          </span>
        </span>
        <span>
          <IconArrowDown />
        </span>
      </button>
    </template>
  </DateRangePickerDropdown>
</template>
