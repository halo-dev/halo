<script lang="ts" setup>
import {
  computed,
  defineComponent,
  markRaw,
  nextTick,
  provide,
  ref,
  shallowReactive,
  watch,
} from "vue";
import {
  IconArrowLeft,
  IconArrowRight,
  IconClose,
  IconFilter3Line,
} from "../../icons/icons";
import { useComponentsI18n } from "../../locales";
import { VBadge } from "../badge";
import { VButton } from "../button";
import { VPopover } from "../popover";
import { filterBarKey, type FilterBarEntry } from "./bar";
import FilterOptions from "./FilterOptions.vue";
import { getFilterTriggerClasses } from "./trigger";
import type {
  FilterBarMode,
  FilterBarSpacing,
  FilterDropdownOption,
  FilterDropdownOptionSlotProps,
} from "./types";

const spacingSize: Record<FilterBarSpacing, number> = {
  xs: 2,
  sm: 4,
  md: 8,
  lg: 12,
};

const props = withDefaults(
  defineProps<{
    /**
     * Label of the unified filter panel trigger.
     */
    label?: string;
    /**
     * Width of the filter panel.
     */
    panelWidth?: string;
    /**
     * Layout mode of the filter bar.
     */
    mode?: FilterBarMode;
    /**
     * Whether inline filters collapse into a unified panel on narrow screens.
     * Only applies to the `toolbar` mode.
     */
    collapsible?: boolean;
    /**
     * Spacing between the filters. The scale is smaller than `VSpace` because
     * filter triggers already have horizontal padding.
     */
    spacing?: FilterBarSpacing;
    /**
     * Accessible label of the clear button.
     */
    clearLabel?: string;
    /**
     * Whether filters outside the bar are active. Useful when a page has
     * filters that are not `VFilterDropdown` instances but should share the
     * same clear button and unified filter count. When `externalFilterCount`
     * is not provided, an active external filter counts as one.
     */
    hasExternalFilters?: boolean;
    /**
     * Number of active filters outside the bar. Included in the unified
     * filter count alongside active filters registered in the bar.
     */
    externalFilterCount?: number;
  }>(),
  {
    label: undefined,
    panelWidth: "22rem",
    mode: "toolbar",
    collapsible: true,
    spacing: "sm",
    clearLabel: undefined,
    hasExternalFilters: false,
    externalFilterCount: undefined,
  }
);

defineSlots<{
  default?: () => unknown;
  clear?: (props: {
    clear: () => void;
    hasFilters: boolean;
    clearDisabled: boolean;
  }) => unknown;
}>();

const emit = defineEmits<{
  (event: "clear"): void;
}>();

const { t } = useComponentsI18n();

const filtersLabel = computed(() => props.label ?? t("filter.filters"));
const clearLabelText = computed(() => props.clearLabel ?? t("filter.reset"));
const gap = computed(() => spacingSize[props.spacing]);
const isToolbar = computed(() => props.mode === "toolbar");

const entries = shallowReactive(new Map<symbol, FilterBarEntry>());
const entryList = computed(() =>
  Array.from(entries.entries()).map(([id, entry]) => ({ id, entry }))
);

const resolvedExternalFilterCount = computed(() =>
  Math.max(0, props.externalFilterCount ?? (props.hasExternalFilters ? 1 : 0))
);
const hasExternalActiveFilters = computed(
  () => props.hasExternalFilters || resolvedExternalFilterCount.value > 0
);
const hasFilters = computed(
  () =>
    hasExternalActiveFilters.value ||
    entryList.value.some(({ entry }) => entry.isActive())
);
const panelEntryList = computed(() =>
  entryList.value.filter(({ entry }) =>
    Boolean(entry.getOptions || entry.renderPanel)
  )
);
const hasPanelEntries = computed(() => panelEntryList.value.length > 0);
const activeCount = computed(
  () =>
    resolvedExternalFilterCount.value +
    panelEntryList.value.filter(({ entry }) => entry.isActive()).length
);
const hasClearableFilters = computed(() =>
  entryList.value.some(
    ({ entry }) => entry.isActive() && (entry.getCanClear?.() ?? true)
  )
);
const clearDisabled = computed(
  () =>
    hasFilters.value &&
    !hasExternalActiveFilters.value &&
    !hasClearableFilters.value
);

const isOpen = ref(false);
const activeEntryId = ref<symbol>();
const activeEntry = computed(() =>
  activeEntryId.value ? entries.get(activeEntryId.value) : undefined
);
const activeEntryDisabled = computed(
  () => activeEntry.value?.isDisabled?.() ?? false
);
const entryRowRefs = new Map<symbol, HTMLElement>();

watch(hasPanelEntries, (hasEntries) => {
  if (!hasEntries) {
    isOpen.value = false;
    activeEntryId.value = undefined;
  }
});

watch(activeEntryDisabled, (disabled) => {
  if (disabled) {
    activeEntryId.value = undefined;
  }
});

const panelTriggerClasses = computed(() =>
  getFilterTriggerClasses({
    selected: hasFilters.value,
    open: isOpen.value,
    variant: "outline",
  })
);

const panelTriggerAriaLabel = computed(() =>
  activeCount.value
    ? t("filter.active_count", {
        count: activeCount.value,
      })
    : filtersLabel.value
);

const inlineClasses = computed(() =>
  props.collapsible
    ? "hidden min-w-0 flex-nowrap items-center lg:flex!"
    : "flex min-w-0 flex-nowrap items-center"
);

provide(filterBarKey, {
  register(id, entry) {
    entries.set(id, entry);
  },
  unregister(id) {
    entries.delete(id);

    if (activeEntryId.value === id) {
      activeEntryId.value = undefined;
    }

    entryRowRefs.delete(id);
  },
});

function setEntryRowRef(id: symbol, element: unknown) {
  if (element instanceof HTMLElement) {
    entryRowRefs.set(id, element);
  } else {
    entryRowRefs.delete(id);
  }
}

function returnToEntryList(id = activeEntryId.value) {
  activeEntryId.value = undefined;

  if (!id) {
    return;
  }

  nextTick(() => {
    entryRowRefs.get(id)?.focus();
  });
}

function onOpenChange(value: boolean) {
  isOpen.value = value;

  if (!value) {
    activeEntryId.value = undefined;
  }
}

function clearEntries() {
  entries.forEach((entry) => {
    if (entry.getCanClear?.() ?? true) {
      entry.clear();
    }
  });
}

function clearAll() {
  if (clearDisabled.value) {
    return;
  }

  clearEntries();
  emit("clear");
}

function onPanelSelect(option: FilterDropdownOption | undefined) {
  const entry = activeEntry.value;

  if (!entry?.select || entry.isDisabled?.()) {
    return;
  }

  if (option === undefined) {
    if (!(entry.getCanClear?.() ?? true)) {
      return;
    }

    entry.clear();
  } else {
    entry.select(option.value);
  }

  returnToEntryList();
}

function onPanelClear() {
  const entry = activeEntry.value;

  if (!entry || !(entry.getCanClear?.() ?? true)) {
    return;
  }

  entry.clear();
}

function openEntry(id: symbol, entry: FilterBarEntry) {
  if (entry.isDisabled?.()) {
    return;
  }

  activeEntryId.value = id;
}

function onPanelSearch(keyword: string) {
  const entry = activeEntry.value;

  if (!entry || entry.isDisabled?.()) {
    return;
  }

  entry.search?.(keyword);
}

function onPanelLoadMore() {
  const entry = activeEntry.value;

  if (!entry || entry.isDisabled?.()) {
    return;
  }

  entry.loadMore?.();
}

function onOptionsClose(reason: "select" | "escape" | "tab") {
  if (reason === "escape") {
    returnToEntryList();
  }
}

function createOptionRenderer(entry: FilterBarEntry) {
  const slot = entry.getOptionSlot?.();

  if (!slot) {
    return undefined;
  }

  return (slotProps: FilterDropdownOptionSlotProps) => slot(slotProps);
}

const activeOptionRenderer = computed(() => {
  if (!activeEntry.value) {
    return undefined;
  }

  return createOptionRenderer(activeEntry.value);
});

const activeOptions = computed(() => activeEntry.value?.getOptions?.() ?? []);

const activePanelWidth = computed(
  () => activeEntry.value?.getPanelWidth?.() ?? props.panelWidth
);

const activePanelComponent = computed(() => {
  const renderPanel = activeEntry.value?.renderPanel;

  if (!renderPanel) {
    return undefined;
  }

  return markRaw(
    defineComponent({
      name: "FilterBarActivePanel",
      setup() {
        return () => renderPanel({ close: () => returnToEntryList() });
      },
    })
  );
});

defineExpose({
  hasFilters,
  activeCount,
  clearDisabled,
  clearAll,
});
</script>

<template>
  <div
    v-if="isToolbar"
    class="flex min-w-0 items-center"
    :style="{ gap: `${gap}px` }"
  >
    <div v-if="hasFilters" data-filter-bar-clear class="flex shrink-0">
      <slot
        name="clear"
        :clear="clearAll"
        :has-filters="hasFilters"
        :clear-disabled="clearDisabled"
      >
        <VButton
          :label="clearLabelText"
          variant="ghost"
          shape="circle"
          size="sm"
          :class="clearDisabled ? '' : 'group'"
          :disabled="clearDisabled"
          @click="clearAll"
        >
          <template #icon>
            <IconClose
              aria-hidden="true"
              class="text-foreground-secondary group-hover:text-foreground transition-colors"
            />
          </template>
        </VButton>
      </slot>
    </div>

    <div
      data-filter-bar-inline
      :class="inlineClasses"
      :style="{ gap: `${gap}px` }"
    >
      <slot />
    </div>

    <VPopover
      v-if="collapsible && hasPanelEntries"
      :open="isOpen"
      placement="bottom-end"
      :offset="4"
      content-class="!p-0"
      @update:open="onOpenChange"
    >
      <button
        type="button"
        data-filter-bar-trigger
        :class="[panelTriggerClasses, 'relative shrink-0 lg:hidden!']"
        style="
          width: var(--ui-control-height-sm);
          justify-content: center;
          padding-inline: 0;
        "
        aria-haspopup="dialog"
        :aria-expanded="isOpen"
        :aria-label="panelTriggerAriaLabel"
      >
        <VBadge
          :count="activeCount"
          aria-hidden="true"
          class="filter-bar-trigger-badge"
          color="primary"
          ring
          rounded
          size="xs"
          variant="solid"
        >
          <IconFilter3Line class="h-4 w-4" />
        </VBadge>
      </button>
      <template #content>
        <div
          class="flex max-h-[min(32rem,calc(100vh-4rem))] max-w-[calc(100vw-2rem)] flex-col"
          :style="{ width: activePanelWidth }"
        >
          <template v-if="!activeEntry">
            <div
              class="border-border flex items-center gap-3 border-b px-4 py-3"
            >
              <span class="text-foreground text-sm font-semibold">
                {{ filtersLabel }}
              </span>
            </div>
            <div class="min-h-0 flex-1 overflow-y-auto p-1.5">
              <button
                v-for="{ id, entry } in panelEntryList"
                :key="id"
                :ref="(element) => setEntryRowRef(id, element)"
                type="button"
                class="hover:enabled:bg-surface-hover disabled:opacity-disabled flex w-full items-center justify-between gap-3 rounded-sm px-2.5 py-2.5 text-left transition-colors disabled:cursor-not-allowed"
                :disabled="entry.isDisabled?.() ?? false"
                @click="openEntry(id, entry)"
              >
                <span
                  class="flex min-w-0 items-center gap-1.5 text-sm"
                  :class="
                    entry.isActive()
                      ? 'text-foreground font-medium'
                      : 'text-foreground-secondary'
                  "
                >
                  <span
                    v-if="entry.isActive()"
                    class="bg-primary h-1.5 w-1.5 shrink-0 rounded-full"
                    aria-hidden="true"
                  />
                  <span class="truncate">{{ entry.getLabel() }}</span>
                </span>
                <span
                  class="flex min-w-0 items-center gap-1.5 text-xs"
                  :class="
                    entry.isActive()
                      ? 'text-foreground'
                      : 'text-foreground-muted'
                  "
                >
                  <span v-if="entry.isActive()" class="max-w-40 truncate">
                    {{ entry.getSummary?.() }}
                  </span>
                  <IconArrowRight class="h-4 w-4 shrink-0" />
                </span>
              </button>
            </div>
            <div class="border-border border-t p-2">
              <button
                type="button"
                class="bg-surface-muted text-foreground hover:bg-surface-hover flex h-8 w-full items-center justify-center rounded-md border border-transparent text-sm transition-colors"
                @click="isOpen = false"
              >
                {{ t("filter.done") }}
              </button>
            </div>
          </template>
          <template v-else>
            <div
              class="border-border flex items-center gap-2 border-b py-2 pr-3 pl-2"
            >
              <button
                type="button"
                class="text-foreground-muted hover:bg-surface-hover hover:text-foreground flex h-7 w-7 items-center justify-center rounded-sm transition-colors"
                :aria-label="t('filter.back')"
                @click="returnToEntryList()"
              >
                <IconArrowLeft class="h-4 w-4" />
              </button>
              <span
                class="text-foreground min-w-0 flex-1 truncate text-sm font-semibold"
              >
                {{ activeEntry.getLabel() }}
              </span>
              <button
                v-if="activeEntry.isActive()"
                type="button"
                class="text-foreground-muted hover:enabled:text-foreground disabled:opacity-disabled text-xs transition-colors disabled:cursor-not-allowed"
                :disabled="!(activeEntry.getCanClear?.() ?? true)"
                @click="onPanelClear"
              >
                {{ t("filter.clear") }}
              </button>
            </div>
            <FilterOptions
              v-if="activeEntry.getOptions"
              :key="activeEntryId"
              :active="isOpen"
              :label="activeEntry.getLabel()"
              :options="activeOptions"
              :model-value="activeEntry.getValue?.()"
              :show-clear-option="
                (activeEntry.getShowClearOption?.() ?? false) ||
                activeEntry.isActive()
              "
              :clear-label="activeEntry.getClearLabel?.()"
              :searchable="activeEntry.isSearchable?.() ?? false"
              :remote-search="activeEntry.isRemoteSearch?.() ?? false"
              :search-placeholder="activeEntry.getSearchPlaceholder?.()"
              :empty-text="activeEntry.getEmptyText?.()"
              :search-delay="activeEntry.getSearchDelay?.()"
              :loading="activeEntry.getLoading?.() ?? false"
              :has-more="activeEntry.getHasMore?.() ?? false"
              :deselectable="activeEntry.getDeselectable?.() ?? true"
              :close-on-tab="false"
              @select="onPanelSelect"
              @search="onPanelSearch"
              @load-more="onPanelLoadMore"
              @close="onOptionsClose"
            >
              <template v-if="activeOptionRenderer" #option="optionProps">
                <component :is="activeOptionRenderer" v-bind="optionProps" />
              </template>
            </FilterOptions>
            <component
              :is="activePanelComponent"
              v-else-if="activePanelComponent"
            />
          </template>
        </div>
      </template>
    </VPopover>
  </div>
  <div
    v-else
    data-filter-bar-inline
    class="flex min-w-0 flex-wrap items-center"
    :style="{ gap: `${gap}px` }"
  >
    <div v-if="hasFilters" data-filter-bar-clear class="flex shrink-0">
      <slot
        name="clear"
        :clear="clearAll"
        :has-filters="hasFilters"
        :clear-disabled="clearDisabled"
      >
        <VButton
          :label="clearLabelText"
          variant="ghost"
          shape="circle"
          size="sm"
          :class="clearDisabled ? '' : 'group'"
          :disabled="clearDisabled"
          @click="clearAll"
        >
          <template #icon>
            <IconClose
              aria-hidden="true"
              class="text-foreground-secondary group-hover:text-foreground transition-colors"
            />
          </template>
        </VButton>
      </slot>
    </div>
    <slot />
  </div>
</template>

<style>
[data-filter-bar-trigger] .filter-bar-trigger-badge {
  position: static;
}
</style>
