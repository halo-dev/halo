<script lang="ts" setup>
import { computed, nextTick, provide, ref, shallowReactive } from "vue";
import {
  IconArrowLeft,
  IconArrowRight,
  IconClose,
  IconFilter3Line,
} from "../../icons/icons";
import { useComponentsI18n } from "../../locales";
import { VButton } from "../button";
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
     * Label of the unified filter panel trigger.
     */
    label?: string;
    /**
     * Width of the filter panel.
     */
    panelWidth?: string;
  }>(),
  {
    label: undefined,
    panelWidth: "22rem",
  }
);

defineSlots<{
  default?: () => unknown;
}>();

const emit = defineEmits<{
  (event: "clear-all"): void;
}>();

const { t } = useComponentsI18n();

const filtersLabel = computed(() => props.label ?? t("filter.filters"));

const entries = shallowReactive(new Map<symbol, FilterBarEntry>());
const entryList = computed(() =>
  Array.from(entries.entries()).map(([id, entry]) => ({ id, entry }))
);

const hasFilters = computed(() =>
  entryList.value.some(({ entry }) => entry.isActive())
);
const activeCount = computed(
  () => entryList.value.filter(({ entry }) => entry.isActive()).length
);

const isOpen = ref(false);
const activeEntryId = ref<symbol>();
const activeEntry = computed(() =>
  activeEntryId.value ? entries.get(activeEntryId.value) : undefined
);
const entryRowRefs = new Map<symbol, HTMLElement>();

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

defineExpose({
  hasFilters,
  activeCount,
  clearAll,
});
</script>

<template>
  <div class="flex min-w-0 items-center gap-1">
    <div v-if="hasFilters" data-filter-bar-clear class="flex shrink-0">
      <VButton
        :label="t('filter.reset')"
        variant="ghost"
        shape="circle"
        size="sm"
        @click="clearAll"
      >
        <template #icon>
          <IconClose />
        </template>
      </VButton>
    </div>

    <div
      data-filter-bar-inline
      class="hidden min-w-0 flex-nowrap items-center gap-1 lg:flex"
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
        type="button"
        data-filter-bar-trigger
        :class="[panelTriggerClasses, 'relative shrink-0 lg:hidden']"
        style="width: 2rem; justify-content: center; padding-inline: 0"
        aria-haspopup="dialog"
        :aria-expanded="isOpen"
        :aria-label="panelTriggerAriaLabel"
      >
        <IconFilter3Line class="h-4 w-4" />
        <span
          v-if="activeCount"
          class="bg-primary text-primary-foreground ring-surface absolute -top-1 right-0 flex h-4 min-w-4 items-center justify-center rounded-full px-1 text-[10px] leading-none font-semibold tabular-nums ring-2"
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
              class="border-border flex items-center gap-3 border-b px-4 py-3"
            >
              <span class="text-foreground text-sm font-semibold">
                {{ filtersLabel }}
              </span>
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
</template>
