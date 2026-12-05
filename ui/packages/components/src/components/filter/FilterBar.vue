<script lang="ts" setup>
import {
  computed,
  nextTick,
  onBeforeUnmount,
  onMounted,
  provide,
  ref,
  shallowReactive,
  shallowRef,
  watch,
} from "vue";
import {
  IconArrowLeft,
  IconArrowRight,
  IconClose,
  IconFilter3Line,
} from "../../icons/icons";
import { useComponentsI18n } from "../../locales";
import { VPopover } from "../popover";
import { filterBarKey, type FilterBarEntry } from "./bar";
import FilterOptions from "./FilterOptions.vue";
import { getFilterTriggerClasses } from "./trigger";
import type {
  FilterDropdownOption,
  FilterDropdownOptionSlotProps,
} from "./types";

const props = withDefaults(
  defineProps<{
    /**
     * Label of the persistent filter panel trigger.
     */
    label?: string;
    /**
     * Width of the filter panel.
     */
    panelWidth?: string;
    /**
     * Label of the row that lists active filters.
     */
    appliedLabel?: string;
    /**
     * Whether active filters are listed below the filter bar.
     */
    showActiveChips?: boolean;
  }>(),
  {
    label: undefined,
    panelWidth: "22rem",
    appliedLabel: undefined,
    showActiveChips: true,
  }
);

defineSlots<{
  default?: () => unknown;
  start?: () => unknown;
}>();

const emit = defineEmits<{
  (event: "clear-all"): void;
}>();

const { t } = useComponentsI18n();

const filtersLabel = computed(() => props.label ?? t("filter.filters"));
const appliedLabelText = computed(
  () => props.appliedLabel ?? t("filter.applied")
);

const entries = shallowReactive(new Map<symbol, FilterBarEntry>());
const entryList = computed(() =>
  Array.from(entries.entries()).map(([id, entry]) => ({ id, entry }))
);

const clipRef = ref<HTMLElement>();
const panelTriggerRef = ref<HTMLButtonElement>();
const overflowedIds = shallowRef(new Set<symbol>());
const entryRowRefs = new Map<symbol, HTMLElement>();

const hasFilters = computed(() =>
  entryList.value.some(({ entry }) => entry.isActive())
);
const activeCount = computed(
  () => entryList.value.filter(({ entry }) => entry.isActive()).length
);
const activeEntries = computed(() =>
  entryList.value.filter(({ entry }) => entry.isActive())
);

const isOpen = ref(false);
const activeEntryId = ref<symbol>();
const activeEntry = computed(() =>
  activeEntryId.value ? entries.get(activeEntryId.value) : undefined
);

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

function isOverflowed(id: symbol) {
  return overflowedIds.value.has(id);
}

let resizeObserver: ResizeObserver | undefined;
let measureFrame: number | undefined;
const observedTriggers = new Map<symbol, HTMLElement>();

function observeTrigger(id: symbol, trigger: HTMLElement | undefined) {
  const current = observedTriggers.get(id);

  if (current === trigger) {
    return;
  }

  if (current) {
    resizeObserver?.unobserve(current);
    observedTriggers.delete(id);
  }

  if (trigger && resizeObserver) {
    resizeObserver.observe(trigger);
    observedTriggers.set(id, trigger);
  }
}

function syncObservedTriggers() {
  entryList.value.forEach(({ id, entry }) => {
    observeTrigger(id, entry.getTrigger());
  });

  observedTriggers.forEach((trigger, id) => {
    if (!entries.has(id)) {
      resizeObserver?.unobserve(trigger);
      observedTriggers.delete(id);
    }
  });
}

function setsEqual(left: Set<symbol>, right: Set<symbol>) {
  if (left.size !== right.size) {
    return false;
  }

  return Array.from(left).every((item) => right.has(item));
}

function measure() {
  const clip = clipRef.value;

  if (!clip?.isConnected) {
    return;
  }

  const clipRect = clip.getBoundingClientRect();

  if (clipRect.width === 0 || clipRect.height === 0) {
    return;
  }

  const next = new Set<symbol>();

  entryList.value.forEach(({ id, entry }) => {
    const trigger = entry.getTrigger();

    if (!trigger?.isConnected) {
      return;
    }

    const triggerRect = trigger.getBoundingClientRect();

    if (triggerRect.width === 0 || triggerRect.height === 0) {
      return;
    }

    const clipped =
      triggerRect.top - clipRect.top > 1 ||
      triggerRect.bottom - clipRect.bottom > 1 ||
      triggerRect.right - clipRect.right > 1 ||
      clipRect.left - triggerRect.left > 1;

    if (clipped) {
      next.add(id);
    }
  });

  if (!setsEqual(overflowedIds.value, next)) {
    overflowedIds.value = next;
  }
}

function requestMeasure() {
  if (typeof window === "undefined") {
    return;
  }

  if (measureFrame !== undefined) {
    window.cancelAnimationFrame(measureFrame);
  }

  measureFrame = window.requestAnimationFrame(() => {
    measureFrame = undefined;
    measure();
  });
}

provide(filterBarKey, {
  register(id, entry) {
    entries.set(id, entry);
    nextTick(() => {
      observeTrigger(id, entry.getTrigger());
    });
    requestMeasure();
  },
  unregister(id) {
    entries.delete(id);
    const trigger = observedTriggers.get(id);

    if (trigger) {
      resizeObserver?.unobserve(trigger);
      observedTriggers.delete(id);
    }

    if (activeEntryId.value === id) {
      activeEntryId.value = undefined;
    }

    entryRowRefs.delete(id);
    requestMeasure();
  },
  isOverflowed,
  requestMeasure,
  openEntry,
});

function openEntry(id: symbol) {
  activeEntryId.value = id;
  isOpen.value = true;
}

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

function clearEntry(entry: FilterBarEntry) {
  entry.clear();
  nextTick(() => panelTriggerRef.value?.focus());
}

function onOpenChange(value: boolean) {
  isOpen.value = value;

  if (!value) {
    activeEntryId.value = undefined;
  }
}

function clearEntries() {
  entries.forEach((entry) => entry.clear());
}

function clearAll() {
  clearEntries();
  emit("clear-all");
}

function onPanelSelect(option: FilterDropdownOption | undefined) {
  const entry = activeEntry.value;

  if (!entry) {
    return;
  }

  if (option === undefined) {
    entry.clear();
  } else {
    entry.select(option.value);
  }

  returnToEntryList();
}

function onOptionsClose(reason: "select" | "escape" | "tab") {
  if (reason === "escape") {
    returnToEntryList();
  }
}

function createOptionRenderer(entry: FilterBarEntry) {
  const slot = entry.getOptionSlot();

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

watch(entryList, () => {
  nextTick(() => {
    syncObservedTriggers();
    requestMeasure();
  });
});

onMounted(() => {
  if (typeof ResizeObserver !== "undefined") {
    resizeObserver = new ResizeObserver(requestMeasure);

    if (clipRef.value) {
      resizeObserver.observe(clipRef.value);
    }
  }

  syncObservedTriggers();
  requestMeasure();

  document.fonts?.ready.then(requestMeasure);
});

onBeforeUnmount(() => {
  if (measureFrame !== undefined) {
    window.cancelAnimationFrame(measureFrame);
  }

  resizeObserver?.disconnect();
  observedTriggers.clear();
});

defineExpose({
  hasFilters,
  activeCount,
  clearAll,
  requestMeasure,
});
</script>

<template>
  <div class="@container flex min-w-0 flex-col gap-2">
    <div
      class="grid min-w-0 grid-cols-[minmax(0,auto)_minmax(0,1fr)_auto] items-center gap-2"
    >
      <div
        v-if="$slots.start"
        class="col-start-1 flex min-w-0 items-center gap-2"
      >
        <slot name="start" />
        <span
          class="bg-border h-4 w-px shrink-0 @max-[680px]:hidden"
          aria-hidden="true"
        />
      </div>
      <div
        ref="clipRef"
        data-filter-bar-clip
        class="col-start-2 flex h-[var(--ui-control-height-md)] min-w-0 flex-wrap content-start items-center gap-1 overflow-hidden"
      >
        <slot />
      </div>
      <VPopover
        :open="isOpen"
        placement="bottom-end"
        :offset="4"
        content-class="!p-0"
        @update:open="onOpenChange"
      >
        <button
          ref="panelTriggerRef"
          type="button"
          data-filter-bar-trigger
          :class="[
            panelTriggerClasses,
            'relative col-start-3 shrink-0 @max-[400px]:w-8 @max-[400px]:justify-center @max-[400px]:px-0',
          ]"
          aria-haspopup="dialog"
          :aria-expanded="isOpen"
          :aria-label="panelTriggerAriaLabel"
        >
          <IconFilter3Line class="h-4 w-4" />
          <span class="ml-1 @max-[400px]:hidden">{{ filtersLabel }}</span>
          <span
            v-if="activeCount"
            class="bg-primary text-primary-foreground @max-[400px]:ring-surface ml-1 flex h-4 min-w-4 items-center justify-center rounded-full px-1 text-[10px] leading-none font-semibold tabular-nums @max-[400px]:absolute @max-[400px]:-top-1 @max-[400px]:right-0 @max-[400px]:m-0 @max-[400px]:ring-2"
            aria-hidden="true"
          >
            {{ activeCount }}
          </span>
        </button>
        <template #content>
          <div
            class="flex max-h-[min(32rem,calc(100vh-4rem))] max-w-[calc(100vw-2rem)] flex-col"
            :style="{ width: panelWidth }"
          >
            <template v-if="!activeEntry">
              <div
                class="border-border flex items-center justify-between gap-3 border-b px-4 py-3"
              >
                <span class="text-foreground text-sm font-semibold">
                  {{ filtersLabel }}
                </span>
                <button
                  type="button"
                  class="text-foreground-muted hover:text-foreground text-xs transition-colors disabled:cursor-not-allowed disabled:opacity-50"
                  :disabled="!hasFilters"
                  @click="clearEntries"
                >
                  {{ t("filter.reset") }}
                </button>
              </div>
              <div class="min-h-0 flex-1 overflow-y-auto p-1.5">
                <button
                  v-for="{ id, entry } in entryList"
                  :key="id"
                  :ref="(element) => setEntryRowRef(id, element)"
                  type="button"
                  class="hover:bg-surface-muted flex w-full items-center justify-between gap-3 rounded-sm px-2.5 py-2.5 text-left transition-colors"
                  @click="activeEntryId = id"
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
                      {{ entry.getSummary() }}
                    </span>
                    <IconArrowRight class="h-4 w-4 shrink-0" />
                  </span>
                </button>
                <div
                  v-if="!entryList.length"
                  class="text-foreground-muted px-3 py-8 text-center text-sm"
                >
                  {{ t("filter.empty") }}
                </div>
              </div>
              <div class="border-border border-t p-2">
                <button
                  type="button"
                  class="bg-surface-muted text-foreground hover:bg-surface-subtle flex h-8 w-full items-center justify-center rounded-md border border-transparent text-sm transition-colors"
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
                  class="text-foreground-muted hover:bg-surface-muted hover:text-foreground flex h-7 w-7 items-center justify-center rounded-sm transition-colors"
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
                  class="text-foreground-muted hover:text-foreground text-xs transition-colors"
                  @click="activeEntry.clear()"
                >
                  {{ t("filter.clear") }}
                </button>
              </div>
              <FilterOptions
                :key="activeEntryId"
                :active="isOpen"
                :label="activeEntry.getLabel()"
                :options="activeEntry.getOptions()"
                :model-value="activeEntry.getValue()"
                :show-clear-option="
                  activeEntry.getShowClearOption() || activeEntry.isActive()
                "
                :clear-label="activeEntry.getClearLabel()"
                :searchable="activeEntry.isSearchable()"
                :remote-search="activeEntry.isRemoteSearch()"
                :search-placeholder="activeEntry.getSearchPlaceholder()"
                :empty-text="activeEntry.getEmptyText()"
                :search-delay="activeEntry.getSearchDelay()"
                :loading="activeEntry.getLoading()"
                :has-more="activeEntry.getHasMore()"
                :close-on-tab="false"
                @select="onPanelSelect"
                @search="activeEntry.search($event)"
                @load-more="activeEntry.loadMore()"
                @close="onOptionsClose"
              >
                <template v-if="activeOptionRenderer" #option="optionProps">
                  <component :is="activeOptionRenderer" v-bind="optionProps" />
                </template>
              </FilterOptions>
            </template>
          </div>
        </template>
      </VPopover>
    </div>
    <div
      v-if="showActiveChips && activeEntries.length"
      class="flex min-w-0 flex-wrap items-center gap-1.5"
      aria-live="polite"
    >
      <span class="text-foreground-muted text-xs @max-[560px]:hidden">
        {{ appliedLabelText }}
      </span>
      <span
        v-for="{ id, entry } in activeEntries"
        :key="id"
        class="border-border bg-surface text-foreground inline-flex h-6 max-w-full items-center overflow-hidden rounded-md border text-xs"
      >
        <button
          type="button"
          class="flex h-full min-w-0 items-center gap-1 pr-1 pl-2"
          :aria-label="`${t('filter.edit')}：${entry.getLabel()} ${entry.getSummary()}`"
          @click="openEntry(id)"
        >
          <span class="text-foreground-muted shrink-0">
            {{ entry.getLabel() }}
          </span>
          <span class="text-foreground truncate">
            {{ entry.getSummary() }}
          </span>
        </button>
        <button
          type="button"
          class="border-border text-foreground-muted hover:bg-surface-muted hover:text-foreground flex h-full w-5 shrink-0 items-center justify-center border-l transition-colors"
          :aria-label="`${t('filter.remove')}：${entry.getLabel()}`"
          @click="clearEntry(entry)"
        >
          <IconClose class="h-3 w-3" />
        </button>
      </span>
      <button
        type="button"
        class="text-foreground-muted hover:text-foreground text-xs underline underline-offset-2 transition-colors"
        @click="clearAll"
      >
        {{ t("filter.clear_all") }}
      </button>
    </div>
  </div>
</template>
