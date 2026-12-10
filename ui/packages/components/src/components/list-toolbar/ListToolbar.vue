<script lang="ts" setup>
import { computed, ref, watchEffect } from "vue";
import { IconMore, IconRefreshLine } from "../../icons/icons";
import { useComponentsI18n } from "../../locales";
import { VButton } from "../button";
import { VDropdown, VDropdownItem } from "../dropdown";
import { VFilterBar } from "../filter";
import type { ListToolbarAction } from "./types";

const props = withDefaults(
  defineProps<{
    /**
     * Whether to render the select-all control.
     */
    selectable?: boolean;
    /**
     * Number of selected items. Used to derive the select-all state and decide
     * whether the batch actions slot should replace the search slot.
     */
    selectedCount?: number;
    /**
     * Number of selectable items currently rendered.
     */
    itemCount?: number;
    /**
     * Whether to render the built-in refresh button. Ignored when the actions
     * slot is provided.
     */
    refreshable?: boolean;
    /**
     * Whether the current refresh request is running.
     */
    refreshing?: boolean;
    /**
     * Common batch actions rendered as buttons on wide screens and collected
     * into a menu on narrow screens. Ignored when the `batchActions` slot is
     * provided.
     */
    batchActions?: ListToolbarAction[];
    /**
     * Whether inline filters collapse into the unified filter panel on narrow
     * screens. Only applies when the `filters` slot is provided.
     */
    filterCollapsible?: boolean;
    /**
     * Label of the unified filter panel trigger.
     */
    filterLabel?: string;
    /**
     * Width of the unified filter panel.
     */
    filterPanelWidth?: string;
    /**
     * Accessible label of the select-all checkbox.
     */
    selectAllLabel?: string;
    /**
     * Accessible label of the refresh button.
     */
    refreshLabel?: string;
  }>(),
  {
    selectable: false,
    selectedCount: 0,
    itemCount: 0,
    refreshable: true,
    refreshing: false,
    batchActions: () => [],
    filterCollapsible: true,
    filterLabel: undefined,
    filterPanelWidth: undefined,
    selectAllLabel: undefined,
    refreshLabel: undefined,
  }
);

const emit = defineEmits<{
  (event: "select-all-change", checked: boolean): void;
  (event: "refresh"): void;
  (event: "clear-filters"): void;
}>();

const slots = defineSlots<{
  selection?: (props: {
    checked: boolean;
    indeterminate: boolean;
    selectAll: (checked: boolean) => void;
  }) => unknown;
  search?: () => unknown;
  batchActions?: () => unknown;
  filters?: () => unknown;
  actions?: () => unknown;
}>();

const { t } = useComponentsI18n();

const selectAllInput = ref<HTMLInputElement>();

const allSelected = computed(
  () => props.itemCount > 0 && props.selectedCount >= props.itemCount
);
const partiallySelected = computed(
  () => props.selectedCount > 0 && !allSelected.value
);
const showBatchActions = computed(
  () =>
    props.selectedCount > 0 &&
    (Boolean(slots.batchActions) || props.batchActions.length > 0)
);

const selectAllLabelText = computed(
  () => props.selectAllLabel ?? t("list_toolbar.select_all")
);
const refreshLabelText = computed(
  () => props.refreshLabel ?? t("list_toolbar.refresh")
);
const moreActionsLabel = computed(() => t("entity.more_actions"));

watchEffect(() => {
  if (selectAllInput.value) {
    selectAllInput.value.indeterminate = partiallySelected.value;
  }
});

function setSelectAll(checked: boolean) {
  emit("select-all-change", checked);
}

function onSelectAllChange(event: Event) {
  setSelectAll((event.target as HTMLInputElement).checked);
}
</script>

<template>
  <div data-list-toolbar class="flex min-w-0 flex-nowrap items-center gap-4">
    <div
      v-if="selectable"
      data-list-toolbar-selection
      class="flex shrink-0 items-center"
    >
      <slot
        name="selection"
        :checked="allSelected"
        :indeterminate="partiallySelected"
        :select-all="setSelectAll"
      >
        <input
          ref="selectAllInput"
          type="checkbox"
          :checked="allSelected"
          :aria-label="selectAllLabelText"
          @change="onSelectAllChange"
        />
      </slot>
    </div>
    <div class="flex min-w-0 flex-1 items-center">
      <slot v-if="showBatchActions" name="batchActions">
        <div class="flex min-w-0 items-center">
          <div class="hidden items-center gap-2 xl:flex!">
            <VButton
              v-for="(action, index) in batchActions"
              :key="index"
              :color="action.color"
              @click="action.onClick"
            >
              {{ action.label }}
            </VButton>
          </div>
          <div class="xl:hidden!">
            <VDropdown placement="bottom-end" :distance="4">
              <VButton
                :label="moreActionsLabel"
                variant="ghost"
                size="sm"
                shape="circle"
              >
                <template #icon>
                  <IconMore />
                </template>
              </VButton>
              <template #popper>
                <VDropdownItem
                  v-for="(action, index) in batchActions"
                  :key="index"
                  :type="action.color === 'danger' ? 'danger' : 'default'"
                  @click="action.onClick"
                >
                  {{ action.label }}
                </VDropdownItem>
              </template>
            </VDropdown>
          </div>
        </div>
      </slot>
      <slot v-else name="search" />
    </div>
    <div class="flex shrink-0 items-center gap-1 sm:gap-2!">
      <VFilterBar
        v-if="$slots.filters"
        :label="filterLabel"
        :panel-width="filterPanelWidth"
        :collapsible="filterCollapsible"
        @clear="emit('clear-filters')"
      >
        <slot name="filters" />
      </VFilterBar>
      <slot name="actions">
        <VButton
          v-if="refreshable"
          :label="refreshLabelText"
          variant="ghost"
          size="sm"
          class="group"
          @click="emit('refresh')"
        >
          <template #icon>
            <IconRefreshLine
              class="text-foreground-secondary group-hover:text-foreground transition-colors"
              :class="{ 'animate-spin': refreshing }"
            />
          </template>
        </VButton>
      </slot>
    </div>
  </div>
</template>
