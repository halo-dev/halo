<script lang="ts" setup>
import { computed, ref, watch } from "vue";
import { useComponentsI18n } from "../../locales";
import DateRangePickerPanel from "../date-picker/DateRangePickerPanel.vue";
import DateTimeRangePickerPanel from "../date-picker/DateTimeRangePickerPanel.vue";
import type {
  DatePickerPreset,
  DateRangePickerDropdownMode,
  DateRangeValue,
} from "../date-picker/types";

const props = withDefaults(
  defineProps<{
    modelValue?: DateRangeValue;
    mode?: DateRangePickerDropdownMode;
    presets?: DatePickerPreset<DateRangeValue>[];
    disabled?: boolean;
    readonly?: boolean;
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
    presets: undefined,
    disabled: false,
    readonly: false,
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

const { t } = useComponentsI18n();

const confirmLabelText = computed(
  () => props.confirmLabel ?? t("common.confirm")
);
const clearLabelText = computed(() => props.clearLabel ?? t("common.clear"));
const startTimeLabelText = computed(
  () => props.startTimeLabel ?? t("date_picker.start")
);
const endTimeLabelText = computed(
  () => props.endTimeLabel ?? t("date_picker.end")
);

function cloneValue(value?: DateRangeValue): DateRangeValue | undefined {
  return value ? { ...value } : undefined;
}

const draft = ref<DateRangeValue | undefined>(cloneValue(props.modelValue));
const isLocked = computed(() => props.disabled || props.readonly);

watch(
  () => props.modelValue,
  (value) => {
    draft.value = cloneValue(value);
  }
);

const hasPartialDraft = computed(() => {
  const start = !!draft.value?.start;
  const end = !!draft.value?.end;
  return (start && !end) || (!start && end);
});

function onPanelUpdate(value?: DateRangeValue) {
  if (isLocked.value) {
    return;
  }

  draft.value = value;

  if (props.mode === "date-range" && value?.start && value?.end) {
    emit("update:modelValue", value);
  }
}

function onDraftClear() {
  if (isLocked.value) {
    return;
  }

  draft.value = undefined;
}

function onConfirm() {
  if (isLocked.value || hasPartialDraft.value) {
    return;
  }

  emit("update:modelValue", draft.value);
}

const footerButtonClasses =
  "rounded-base py-1 text-sm text-foreground-muted transition-colors hover:text-foreground focus-visible:outline-hidden focus-visible:ring-2 focus-visible:ring-ring disabled:cursor-not-allowed disabled:opacity-disabled";
</script>

<template>
  <div class="flex flex-col">
    <DateRangePickerPanel
      v-if="mode === 'date-range'"
      :model-value="draft"
      :locale="locale"
      :presets="presets"
      :disabled="disabled"
      :readonly="readonly"
      @update:model-value="onPanelUpdate"
    />
    <DateTimeRangePickerPanel
      v-else
      :model-value="draft"
      :locale="locale"
      :presets="presets"
      default-start-time="00:00"
      default-end-time="23:59"
      :hour-cycle="hourCycle"
      :start-time-label="startTimeLabelText"
      :end-time-label="endTimeLabelText"
      :disabled="disabled"
      :readonly="readonly"
      @update:model-value="onPanelUpdate"
    />
    <div
      v-if="mode === 'datetime-range'"
      class="border-border flex items-center justify-between gap-2 border-t px-3 py-2"
    >
      <button
        type="button"
        :class="footerButtonClasses"
        :disabled="isLocked"
        @click="onDraftClear"
      >
        {{ clearLabelText }}
      </button>
      <button
        type="button"
        class="bg-primary hover:bg-primary-hover focus-visible:ring-ring text-primary-foreground rounded-base disabled:opacity-disabled px-3 py-1.5 text-sm font-medium transition-colors focus-visible:ring-2 focus-visible:outline-hidden disabled:cursor-not-allowed"
        :disabled="isLocked || hasPartialDraft"
        @click="onConfirm"
      >
        {{ confirmLabelText }}
      </button>
    </div>
  </div>
</template>
