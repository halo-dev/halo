<script lang="ts" setup>
import type { CalendarDate, DateValue } from "@internationalized/date";
import {
  CalendarCell,
  CalendarCellTrigger,
  CalendarGrid,
  CalendarGridBody,
  CalendarGridHead,
  CalendarGridRow,
  CalendarHeadCell,
  CalendarHeader,
  CalendarHeading,
  CalendarNext,
  CalendarPrev,
  CalendarRoot,
} from "reka-ui";
import { computed, shallowRef, watch } from "vue";
import { IconArrowLeft, IconArrowRight } from "../../icons/icons";
import { useComponentsI18n } from "../../locales";
import {
  parseDateString,
  resolveDefaultPickerDate,
  toCalendarDateValue,
  toDateKey,
} from "./date-utils";
import type { DatePickerCommonProps } from "./types";

const props = withDefaults(
  defineProps<DatePickerCommonProps & { modelValue?: CalendarDate }>(),
  {
    modelValue: undefined,
    locale: undefined,
    weekStartsOn: undefined,
    numberOfMonths: 1,
    fixedWeeks: true,
    minValue: undefined,
    maxValue: undefined,
    isDateDisabled: undefined,
    defaultPickerValue: undefined,
    disabled: false,
    readonly: false,
  }
);

const { locale: componentsLocale, t } = useComponentsI18n();

const resolvedLocale = computed(() => props.locale ?? componentsLocale.value);

const calendarLabelText = computed(
  () => props.calendarLabel ?? t("date_picker.calendar")
);

const emit = defineEmits<{
  (event: "update:modelValue", value?: CalendarDate): void;
}>();

const minDate = computed(() => parseDateString(props.minValue));
const maxDate = computed(() => parseDateString(props.maxValue));

const placeholder = shallowRef<CalendarDate>(
  props.modelValue ??
    resolveDefaultPickerDate(undefined, props.defaultPickerValue)
);

watch(
  () => props.modelValue,
  (value) => {
    if (value) {
      placeholder.value = value;
    }
  }
);

function onPlaceholderUpdate(value: DateValue) {
  placeholder.value = toCalendarDateValue(value) as CalendarDate;
}

const dateDisabled = computed(() => {
  if (!props.isDateDisabled) {
    return undefined;
  }

  return (date: DateValue) => props.isDateDisabled?.(toDateKey(date)) ?? false;
});

function onUpdate(value: DateValue | undefined) {
  if (props.disabled || props.readonly) {
    return;
  }

  emit("update:modelValue", toCalendarDateValue(value));
}

const navButtonClasses =
  "inline-flex h-control-sm w-control-sm items-center justify-center rounded-base text-foreground-muted transition-colors hover:bg-surface-hover hover:text-foreground focus-visible:outline-hidden focus-visible:ring-2 focus-visible:ring-ring disabled:cursor-not-allowed disabled:opacity-disabled";
const dayClasses = computed(() => [
  "inline-flex h-control-md w-control-md items-center justify-center whitespace-nowrap rounded-md text-sm font-normal text-foreground-secondary transition-colors focus-visible:outline-hidden focus-visible:ring-2 focus-visible:ring-ring data-[today]:font-semibold data-[outside-view]:text-foreground-subtle data-[disabled]:pointer-events-none data-[disabled]:text-foreground-subtle data-[unavailable]:text-foreground-subtle data-[selected]:bg-primary data-[selected]:text-primary-foreground",
  props.readonly
    ? "cursor-default data-[selected]:hover:bg-primary"
    : "hover:bg-surface-hover data-[selected]:hover:bg-primary",
]);
</script>

<template>
  <CalendarRoot
    v-slot="{ grid, weekDays }"
    :model-value="modelValue"
    :placeholder="placeholder"
    :locale="resolvedLocale"
    :week-starts-on="weekStartsOn"
    :number-of-months="numberOfMonths"
    :fixed-weeks="fixedWeeks"
    :min-value="minDate"
    :max-value="maxDate"
    :is-date-disabled="dateDisabled"
    :disabled="disabled"
    :readonly="readonly"
    :prevent-deselect="true"
    :initial-focus="true"
    :calendar-label="calendarLabelText"
    class="select-none"
    @update:model-value="onUpdate"
    @update:placeholder="onPlaceholderUpdate"
  >
    <CalendarHeader class="mb-2 flex items-center justify-between">
      <CalendarPrev
        :aria-label="t('common.previous')"
        :class="navButtonClasses"
      >
        <IconArrowLeft />
      </CalendarPrev>
      <CalendarHeading class="text-foreground text-sm font-medium" />
      <CalendarNext :aria-label="t('common.next')" :class="navButtonClasses">
        <IconArrowRight />
      </CalendarNext>
    </CalendarHeader>
    <div class="flex gap-4">
      <div
        v-for="(month, monthIndex) in grid"
        :key="month.value.toString()"
        :class="[
          monthIndex > 0 ? 'hidden sm:block!' : '',
          readonly && !disabled
            ? 'rounded-base bg-surface-muted/50 -m-1 p-1'
            : '',
        ]"
      >
        <CalendarGrid class="w-full border-collapse">
          <CalendarGridHead>
            <CalendarGridRow>
              <CalendarHeadCell
                v-for="day in weekDays"
                :key="day"
                class="text-foreground-subtle h-control-md w-control-md text-center text-xs font-normal"
              >
                {{ day }}
              </CalendarHeadCell>
            </CalendarGridRow>
          </CalendarGridHead>
          <CalendarGridBody>
            <CalendarGridRow
              v-for="week in month.rows"
              :key="week[0].toString()"
            >
              <CalendarCell
                v-for="day in week"
                :key="day.toString()"
                :date="day"
                class="p-0 text-center text-sm"
              >
                <CalendarCellTrigger
                  :day="day"
                  :month="month.value"
                  :class="dayClasses"
                />
              </CalendarCell>
            </CalendarGridRow>
          </CalendarGridBody>
        </CalendarGrid>
      </div>
    </div>
  </CalendarRoot>
</template>
