<script lang="ts" setup>
import {
  computed,
  inject,
  nextTick,
  onBeforeUnmount,
  onMounted,
  ref,
  watch,
} from "vue";
import { IconArrowDown } from "../../icons/icons";
import { useComponentsI18n } from "../../locales";
import { VPopover, type VPopoverPlacement } from "../popover";
import { filterBarKey } from "./bar";
import FilterOptions from "./FilterOptions.vue";
import { filterDropdownGroupKey } from "./group";
import { getFilterTriggerClasses } from "./trigger";
import type {
  FilterDropdownGroup,
  FilterDropdownItem,
  FilterDropdownOption,
  FilterDropdownOptionSlotProps,
  FilterDropdownValue,
  FilterDropdownVariant,
} from "./types";

const props = withDefaults(
  defineProps<{
    /**
     * Text displayed on the trigger, for example "Author".
     */
    label: string;
    /**
     * The selected value.
     */
    modelValue?: FilterDropdownValue;
    /**
     * Options rendered in the panel. Items can be options or groups.
     */
    options?: FilterDropdownItem[];
    /**
     * Optional title displayed at the top of the panel.
     */
    title?: string;
    /**
     * Whether to display a search input.
     */
    searchable?: boolean;
    /**
     * When enabled, options are not filtered locally. The `search` event is
     * emitted with the debounced keyword so the options can be loaded remotely.
     */
    remoteSearch?: boolean;
    /**
     * Placeholder of the search input.
     */
    searchPlaceholder?: string;
    /**
     * Text displayed when there are no options.
     */
    emptyText?: string;
    /**
     * Delay in milliseconds before emitting the `search` event.
     */
    searchDelay?: number;
    /**
     * Whether options are being loaded. Used together with `hasMore`.
     */
    loading?: boolean;
    /**
     * Whether more options can be loaded. When true, the `load-more` event is
     * emitted as the user scrolls near the bottom of the panel.
     */
    hasMore?: boolean;
    /**
     * Whether the trigger is disabled.
     */
    disabled?: boolean;
    /**
     * Whether to display a clear option at the top of the panel. Selecting it
     * clears the current value.
     */
    showClearOption?: boolean;
    /**
     * Label of the clear option.
     */
    clearLabel?: string;
    /**
     * Label of the selected value. Useful when the selected option is not in
     * the current options, for example when options are loaded remotely.
     */
    selectedLabel?: string;
    /**
     * Accessible label of the trigger. The visible text is used by default.
     */
    ariaLabel?: string;
    /**
     * Placement of the panel.
     */
    placement?: VPopoverPlacement;
    /**
     * Width of the panel, for example "20rem". By default the panel width is
     * sized by its content, between 12rem and 20rem.
     */
    panelWidth?: string;
    /**
     * Style of the trigger button.
     */
    variant?: FilterDropdownVariant;
    /**
     * Whether selecting the active option again clears the selection.
     */
    deselectable?: boolean;
  }>(),
  {
    modelValue: undefined,
    options: () => [],
    title: undefined,
    searchable: false,
    remoteSearch: false,
    searchPlaceholder: undefined,
    emptyText: undefined,
    searchDelay: 300,
    loading: false,
    hasMore: false,
    disabled: false,
    showClearOption: false,
    clearLabel: undefined,
    selectedLabel: undefined,
    ariaLabel: undefined,
    placement: "bottom-start",
    panelWidth: undefined,
    variant: "default",
    deselectable: true,
  }
);

const emit = defineEmits<{
  (event: "update:modelValue", value: FilterDropdownValue | undefined): void;
  (event: "select", option: FilterDropdownOption | undefined): void;
  (event: "search", keyword: string): void;
  (event: "load-more"): void;
}>();

const slots = defineSlots<{
  trigger?: (props: {
    selectedOption?: FilterDropdownOption;
    label: string;
    isSelected: boolean;
  }) => unknown;
  option?: (props: FilterDropdownOptionSlotProps) => unknown;
  empty?: () => unknown;
  loading?: () => unknown;
}>();

const { t } = useComponentsI18n();

const clearLabelText = computed(() => props.clearLabel ?? t("filter.all"));

const group = inject(filterDropdownGroupKey, null);
const bar = inject(filterBarKey, null);
const groupEntryId = Symbol("filter-dropdown");
const barEntryId = Symbol("filter-dropdown-bar");

const popover = ref<InstanceType<typeof VPopover>>();
const triggerRef = ref<HTMLButtonElement>();

const isOpen = ref(false);

const triggerClasses = computed(() =>
  getFilterTriggerClasses({
    selected: props.modelValue !== undefined,
    open: isOpen.value,
    variant: bar ? "inline" : props.variant,
  })
);

const isOverflowed = computed(() => bar?.isOverflowed(barEntryId) ?? false);

function isGroup(item: FilterDropdownItem): item is FilterDropdownGroup {
  return Array.isArray((item as FilterDropdownGroup).options);
}

function findOptionByValue(
  items: FilterDropdownItem[],
  value: FilterDropdownValue
): FilterDropdownOption | undefined {
  for (const item of items) {
    if (isGroup(item)) {
      const found = findOptionByValue(item.options, value);
      if (found) {
        return found;
      }
      continue;
    }

    if (item.value === value) {
      return item;
    }

    if (item.children?.length) {
      const found = findOptionByValue(item.children, value);
      if (found) {
        return found;
      }
    }
  }

  return undefined;
}

const selectedOption = computed<FilterDropdownOption | undefined>(() => {
  if (props.modelValue === undefined) {
    return undefined;
  }

  const option = findOptionByValue(props.options, props.modelValue);

  if (option) {
    return option;
  }

  return {
    label: props.selectedLabel ?? String(props.modelValue),
    value: props.modelValue,
  };
});

const selectedValueLabel = computed(() => selectedOption.value?.label);

const triggerAriaLabel = computed(() => {
  if (!bar) {
    return props.ariaLabel;
  }

  const value = selectedValueLabel.value ?? t("filter.all");

  return `${props.label}：${value}。${t("filter.open")}`;
});

function show() {
  popover.value?.show();
}

function hide() {
  popover.value?.hide();
}

function openInBar() {
  bar?.openEntry(barEntryId);
}

function clearSelection() {
  if (props.modelValue === undefined) {
    return;
  }

  emit("update:modelValue", undefined);
  emit("select", undefined);
}

function selectValue(value: FilterDropdownValue | undefined) {
  if (value === undefined || value === props.modelValue) {
    clearSelection();
    return;
  }

  emit("update:modelValue", value);
  emit("select", findOptionByValue(props.options, value));
}

let suppressEscapeKeyup = false;

function hideAndRestoreFocus() {
  hide();
  nextTick(() => triggerRef.value?.focus());
}

function onOptionsClose(reason: "select" | "escape" | "tab") {
  if (reason === "escape") {
    suppressEscapeKeyup = true;
  }

  hideAndRestoreFocus();
}

function onOpenChange(value: boolean) {
  isOpen.value = value;
}

function onTriggerKeydown(event: KeyboardEvent) {
  if (event.key === "Escape") {
    suppressEscapeKeyup = false;
  }
}

function onTriggerKeyup(event: KeyboardEvent) {
  if (!suppressEscapeKeyup) {
    return;
  }

  suppressEscapeKeyup = false;

  if (event.key === "Escape") {
    event.stopPropagation();
  }
}

watch(
  () => props.modelValue,
  () => {
    bar?.requestMeasure();
  }
);

watch(isOverflowed, (overflowed) => {
  if (overflowed && isOpen.value) {
    hide();
  }
});

onMounted(() => {
  group?.register(groupEntryId, {
    isActive: () => props.modelValue !== undefined,
    clear: clearSelection,
  });

  bar?.register(barEntryId, {
    getLabel: () => props.label,
    isActive: () => props.modelValue !== undefined,
    getSummary: () => selectedValueLabel.value,
    clear: clearSelection,
    getTrigger: () => triggerRef.value,
    getOptions: () => props.options,
    getValue: () => props.modelValue,
    getShowClearOption: () => props.showClearOption,
    getClearLabel: () => props.clearLabel,
    isSearchable: () => props.searchable,
    isRemoteSearch: () => props.remoteSearch,
    getSearchPlaceholder: () => props.searchPlaceholder,
    getEmptyText: () => props.emptyText,
    getLoading: () => props.loading,
    getHasMore: () => props.hasMore,
    getSearchDelay: () => props.searchDelay,
    getOptionSlot: () =>
      slots.option as
        | ((props: FilterDropdownOptionSlotProps) => unknown)
        | undefined,
    select: selectValue,
    search: (keyword) => emit("search", keyword),
    loadMore: () => emit("load-more"),
  });
});

onBeforeUnmount(() => {
  group?.unregister(groupEntryId);
  bar?.unregister(barEntryId);
});

defineExpose({
  show,
  hide,
});
</script>

<template>
  <button
    v-if="bar"
    ref="triggerRef"
    type="button"
    :class="[
      triggerClasses,
      isOverflowed ? 'pointer-events-none invisible' : '',
    ]"
    :disabled="disabled"
    :aria-hidden="isOverflowed || undefined"
    :aria-label="triggerAriaLabel"
    :tabindex="isOverflowed ? -1 : undefined"
    aria-haspopup="dialog"
    @click="openInBar"
  >
    <slot
      name="trigger"
      :selected-option="selectedOption"
      :label="label"
      :is-selected="modelValue !== undefined"
    >
      <span
        v-if="modelValue !== undefined"
        class="bg-primary h-1.5 w-1.5 shrink-0 rounded-full"
        aria-hidden="true"
      />
      <span class="truncate">{{ label }}</span>
      <IconArrowDown class="shrink-0" />
    </slot>
  </button>
  <VPopover
    v-else
    ref="popover"
    :open="isOpen"
    :disabled="disabled"
    :placement="placement"
    :offset="4"
    content-class="!p-0"
    @update:open="onOpenChange"
  >
    <button
      ref="triggerRef"
      type="button"
      :class="[
        triggerClasses,
        isOverflowed ? 'pointer-events-none invisible' : '',
      ]"
      :disabled="disabled"
      :aria-hidden="isOverflowed || undefined"
      :aria-label="triggerAriaLabel"
      :tabindex="isOverflowed ? -1 : undefined"
      aria-haspopup="dialog"
      :aria-expanded="isOpen"
      @keydown.down.prevent="show"
      @keydown="onTriggerKeydown"
      @keyup="onTriggerKeyup"
    >
      <slot
        name="trigger"
        :selected-option="selectedOption"
        :label="label"
        :is-selected="modelValue !== undefined"
      >
        <span v-if="!selectedOption" class="truncate">
          {{ label }}
        </span>
        <span v-else class="flex min-w-0 items-center">
          <span class="shrink-0">{{ label }}：</span>
          <span class="max-w-40 truncate">{{ selectedOption.label }}</span>
        </span>
        <span class="shrink-0">
          <IconArrowDown />
        </span>
      </slot>
    </button>
    <template #content>
      <div
        class="flex flex-col"
        :class="
          panelWidth
            ? 'max-w-[calc(100vw-2rem)]'
            : 'w-max max-w-[min(20rem,calc(100vw-2rem))] min-w-48'
        "
        :style="panelWidth ? { width: panelWidth } : undefined"
      >
        <div
          v-if="title"
          class="border-border text-foreground border-b px-4 pt-3 pb-2 text-sm font-semibold"
        >
          {{ title }}
        </div>
        <FilterOptions
          :active="isOpen"
          :label="label"
          :options="options"
          :model-value="modelValue"
          :show-clear-option="showClearOption"
          :clear-label="clearLabelText"
          :searchable="searchable"
          :remote-search="remoteSearch"
          :search-placeholder="searchPlaceholder"
          :empty-text="emptyText"
          :search-delay="searchDelay"
          :loading="loading"
          :has-more="hasMore"
          :deselectable="deselectable"
          @update:model-value="emit('update:modelValue', $event)"
          @select="emit('select', $event)"
          @search="emit('search', $event)"
          @load-more="emit('load-more')"
          @close="onOptionsClose"
        >
          <template v-if="slots.option" #option="optionProps">
            <slot name="option" v-bind="optionProps" />
          </template>
          <template v-if="slots.empty" #empty>
            <slot name="empty" />
          </template>
          <template v-if="slots.loading" #loading>
            <slot name="loading" />
          </template>
        </FilterOptions>
      </div>
    </template>
  </VPopover>
</template>
