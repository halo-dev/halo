<script lang="ts" setup>
import {
  computed,
  inject,
  nextTick,
  onBeforeUnmount,
  onMounted,
  ref,
} from "vue";
import { IconArrowDown } from "../../icons/icons";
import { useComponentsI18n } from "../../locales";
import { VPopover, type VPopoverPlacement } from "../popover";
import { filterBarKey } from "./bar";
import FilterOptions from "./FilterOptions.vue";
import { filterTriggerValueClasses, getFilterTriggerClasses } from "./trigger";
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
     * Style of the trigger button. Ignored when the dropdown is rendered
     * inside a `VFilterBar`, which always uses the compact filter style.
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

const bar = inject(filterBarKey, null);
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

  const value = selectedValueLabel.value;

  return value
    ? t("filter.trigger_aria", {
        label: props.label,
        value,
        action: t("filter.open"),
      })
    : t("filter.trigger_aria_empty", {
        label: props.label,
        action: t("filter.open"),
      });
});

function show() {
  if (props.disabled) {
    return;
  }

  popover.value?.show();
}

function hide() {
  popover.value?.hide();
}

function clearSelection() {
  if (props.disabled || props.modelValue === undefined) {
    return;
  }

  emit("update:modelValue", undefined);
  emit("select", undefined);
}

function selectValue(value: FilterDropdownValue | undefined) {
  if (props.disabled) {
    return;
  }

  if (value === undefined || value === props.modelValue) {
    clearSelection();
    return;
  }

  emit("update:modelValue", value);
  emit("select", findOptionByValue(props.options, value));
}

function onOptionsUpdate(value: FilterDropdownValue | undefined) {
  if (props.disabled) {
    return;
  }

  emit("update:modelValue", value);
}

function onOptionsSelect(option: FilterDropdownOption | undefined) {
  if (props.disabled) {
    return;
  }

  emit("select", option);
}

function onOptionsSearch(keyword: string) {
  if (props.disabled) {
    return;
  }

  emit("search", keyword);
}

function onOptionsLoadMore() {
  if (props.disabled) {
    return;
  }

  emit("load-more");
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

onMounted(() => {
  bar?.register(barEntryId, {
    getLabel: () => props.label,
    isActive: () => props.modelValue !== undefined,
    isDisabled: () => props.disabled,
    getSummary: () => selectedValueLabel.value,
    clear: clearSelection,
    getCanClear: () => !props.disabled,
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
    getDeselectable: () => props.deselectable,
    getPanelWidth: () => props.panelWidth,
    getOptionSlot: () =>
      slots.option as
        | ((props: FilterDropdownOptionSlotProps) => unknown)
        | undefined,
    select: selectValue,
    search: (keyword) => {
      if (!props.disabled) {
        emit("search", keyword);
      }
    },
    loadMore: () => {
      if (!props.disabled) {
        emit("load-more");
      }
    },
  });
});

onBeforeUnmount(() => {
  bar?.unregister(barEntryId);
});

defineExpose({
  show,
  hide,
});
</script>

<template>
  <VPopover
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
      :class="triggerClasses"
      :disabled="disabled"
      :aria-label="triggerAriaLabel"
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
        <template v-if="!selectedOption">
          <span class="truncate">
            {{ label }}
          </span>
          <span class="shrink-0">
            <IconArrowDown />
          </span>
        </template>
        <template v-else>
          <span class="flex min-w-0 items-center gap-1.5">
            <span class="text-foreground-muted shrink-0 font-normal">{{
              label
            }}</span>
            <span data-filter-trigger-value :class="filterTriggerValueClasses">
              {{ selectedOption.label }}
            </span>
          </span>
          <span class="shrink-0">
            <IconArrowDown />
          </span>
        </template>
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
          @update:model-value="onOptionsUpdate"
          @select="onOptionsSelect"
          @search="onOptionsSearch"
          @load-more="onOptionsLoadMore"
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
