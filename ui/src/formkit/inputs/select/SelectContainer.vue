<script lang="ts" setup>
import { IconArrowDownLine, IconCloseCircle } from "@halo-dev/components";
import { useEventListener } from "@vueuse/core";
import {
  ComboboxAnchor,
  ComboboxContent,
  ComboboxPortal,
  ComboboxRoot,
} from "reka-ui";
import { computed, nextTick, onMounted, ref, watch, type PropType } from "vue";
import MultipleSelectSelector from "./MultipleSelectSelector.vue";
import SelectDropdownContainer from "./SelectDropdownContainer.vue";
import SelectSelector from "./SelectSelector.vue";
import type { SelectOption } from "./types";

const props = defineProps({
  multiple: {
    type: Boolean,
    default: false,
  },
  allowCreate: {
    type: Boolean,
    default: false,
  },
  maxCount: {
    type: Number,
    default: NaN,
  },
  sortable: {
    type: Boolean,
    default: true,
  },
  placeholder: {
    type: String,
    default: "",
  },
  label: {
    type: String,
    default: undefined,
  },
  options: {
    type: Array as PropType<SelectOption[]>,
    required: false,
    default: () => [],
  },
  loading: {
    type: Boolean,
    default: false,
  },
  nextLoading: {
    type: Boolean,
    default: false,
  },
  selected: {
    type: Array as PropType<SelectOption[]>,
    required: false,
    default: () => [],
  },
  remote: {
    type: Boolean,
    default: false,
  },
  clearable: {
    type: Boolean,
    default: false,
  },
  searchable: {
    type: Boolean,
    default: false,
  },
  autoSelect: {
    type: Boolean,
    default: true,
  },
  disabled: {
    type: Boolean,
    default: false,
  },
});

const emit = defineEmits<{
  (event: "update", value: SelectOption[]): void;
  (event: "search", value: string, e?: Event): void;
  (event: "loadMore"): void;
}>();

const selectContainerRef = ref<HTMLElement>();
const searchKeyword = ref<string>("");
const isDropdownVisible = ref<boolean>(false);
const hasSuffix = ref<boolean>(false);
const selectedOptions = computed({
  get: () => [...props.selected],
  set: (value) => {
    emit("update", value);
  },
});
const comboboxValue = computed<SelectOption | SelectOption[] | null>(() =>
  props.multiple ? selectedOptions.value : (selectedOptions.value[0] ?? null)
);
const comboboxMax = computed(() =>
  Number.isNaN(props.maxCount) ? 0 : props.maxCount
);
const hasClearable = computed(
  () =>
    props.clearable && (selectedOptions.value.length > 0 || searchKeyword.value)
);
// The suffix is rendered as a sibling section, so the popover has to know
// about it to span the whole field instead of only the select area.
const popoverContentClass = computed(() => [
  "v-popover-content z-[10000] w-[var(--reka-combobox-trigger-width)] max-w-[calc(100vw-2rem)] !pointer-events-auto",
  "border-border bg-surface-elevated text-foreground rounded-md border p-0 shadow-lg outline-hidden overflow-hidden",
  { "select-dropdown-with-suffix": hasSuffix.value },
]);

const syncSuffix = () => {
  hasSuffix.value = !!selectContainerRef.value
    ?.closest(".formkit-inner")
    ?.querySelector("[data-select-suffix]");
};

const focusInput = () => {
  selectContainerRef.value?.querySelector<HTMLInputElement>("input")?.focus();
};

onMounted(syncSuffix);

watch(isDropdownVisible, (visible) => {
  if (visible) {
    syncSuffix();
  }
});

const handleOpenChange = (open: boolean) => {
  if (props.disabled && open) {
    return;
  }
  isDropdownVisible.value = open;
  if (open) {
    syncSuffix();
  }
};

const openDropdown = () => {
  isDropdownVisible.value = true;
  nextTick(focusInput);
};

const handleContainerClick = (event: Event) => {
  if (props.disabled) {
    return;
  }

  const target = event.target;
  if (
    isDropdownVisible.value &&
    props.searchable &&
    target instanceof Element &&
    target.closest("input")
  ) {
    focusInput();
    return;
  }

  if (isDropdownVisible.value) {
    isDropdownVisible.value = false;
    return;
  }
  openDropdown();
};

const handleComboboxUpdate = (value: unknown) => {
  if (props.disabled) {
    return;
  }

  let nextOptions: SelectOption[];
  if (Array.isArray(value)) {
    nextOptions = value as SelectOption[];
  } else if (value && typeof value === "object") {
    nextOptions = [value as SelectOption];
  } else {
    nextOptions = [];
  }

  selectedOptions.value = props.multiple
    ? nextOptions
    : nextOptions.slice(0, 1);
  clearSearch();
  nextTick(focusInput);
};

const handleDeleteSelectItem = (index: number) => {
  if (props.disabled) {
    return;
  }
  selectedOptions.value.splice(index, 1);
  selectedOptions.value = [...selectedOptions.value];
};

const handleSearch = (value: string, event?: Event) => {
  if (props.disabled) {
    return;
  }
  searchKeyword.value = value;
  if (!isDropdownVisible.value && !!value) {
    openDropdown();
  }
  emit("search", value, event);
};

const clearSearch = () => handleSearch("");

let blockEscapeKeyup = false;

// Close the panel before the surrounding modal sees the same Escape keydown.
useEventListener(
  window,
  "keydown",
  (event: KeyboardEvent) => {
    if (
      event.key !== "Escape" ||
      !isDropdownVisible.value ||
      event.isComposing ||
      event.keyCode === 229
    ) {
      return;
    }
    blockEscapeKeyup = true;
    event.preventDefault();
    event.stopPropagation();
    isDropdownVisible.value = false;
    clearSearch();
    nextTick(focusInput);
  },
  { capture: true }
);

useEventListener(
  window,
  "keyup",
  (event: KeyboardEvent) => {
    if (event.key !== "Escape" || !blockEscapeKeyup) {
      return;
    }
    blockEscapeKeyup = false;
    event.stopPropagation();
  },
  { capture: true }
);

const handleKeyDown = (event: KeyboardEvent) => {
  if (props.disabled) {
    return;
  }
  const target = event.target;
  if (target instanceof Element && target.closest("button")) {
    return;
  }
  if (event.isComposing || event.keyCode === 229) {
    return;
  }
  if (event.key !== "Enter") {
    return;
  }
  event.preventDefault();
  if (!isDropdownVisible.value) {
    openDropdown();
    event.stopPropagation();
  }
};

const clearAllSelectedOptions = () => {
  if (props.disabled || !hasClearable.value) {
    return;
  }

  selectedOptions.value = [];
  clearSearch();
  nextTick(focusInput);
};

const handleSortSelectedOptions = (options: SelectOption[]) => {
  emit("update", options);
};
</script>

<template>
  <ComboboxRoot
    :open="isDropdownVisible"
    :model-value="comboboxValue"
    :multiple="multiple"
    :max="comboboxMax"
    :disabled="disabled"
    by="value"
    :ignore-filter="true"
    :loop="true"
    :reset-search-term-on-blur="false"
    :reset-search-term-on-select="false"
    class="w-full"
    @update:open="handleOpenChange"
    @update:model-value="handleComboboxUpdate"
  >
    <ComboboxAnchor as-child>
      <div
        ref="selectContainerRef"
        class="select-container relative w-full items-center"
        :class="{ 'pointer-events-none opacity-60': disabled }"
        role="group"
        @click="handleContainerClick"
      >
        <!--
          The row keeps the same height as the tag and category triggers, so the
          popover offset is measured from the same edge and the three panels sit
          the same distance below their field.
        -->
        <div
          class="min-h-control-sm relative flex h-full items-center rounded-md ps-3 pe-9 text-sm"
        >
          <component
            :is="multiple ? MultipleSelectSelector : SelectSelector"
            v-bind="{
              placeholder: placeholder,
              label: label,
              isDropdownVisible,
              selectedOptions,
              sortable,
              searchable,
              keyword: searchKeyword,
            }"
            @search="handleSearch"
            @delete-item="handleDeleteSelectItem"
            @keydown="handleKeyDown"
            @sort="handleSortSelectedOptions"
          ></component>
        </div>
        <span
          class="text-foreground-muted absolute inset-y-0 right-2.5 flex items-center"
        >
          <IconArrowDownLine
            class="pointer-events-none"
            :class="{
              'group-focus-within/select:hidden! group-hover/select:hidden!':
                hasClearable,
            }"
          />
          <button
            v-if="hasClearable"
            type="button"
            :aria-label="$t('core.common.buttons.clear')"
            class="focus-visible:ring-ring size-control-xs text-foreground-muted hover:text-foreground-secondary hidden cursor-pointer items-center justify-center rounded-sm transition-colors group-focus-within/select:inline-flex! group-hover/select:inline-flex! focus-visible:ring-2 focus-visible:outline-hidden focus-visible:ring-inset"
            @click.stop="clearAllSelectedOptions"
          >
            <IconCloseCircle class="h-4 w-4" aria-hidden="true" />
          </button>
        </span>
      </div>
    </ComboboxAnchor>
    <ComboboxPortal>
      <ComboboxContent
        position="popper"
        side="bottom"
        align="start"
        :side-offset="10"
        :class="popoverContentClass"
        @escape-key-down="clearSearch"
      >
        <SelectDropdownContainer
          :loading="loading"
          :next-loading="nextLoading"
          :options="options"
          :remote="remote"
          :keyword="searchKeyword"
          :multiple="multiple || false"
          :selected-options="selectedOptions"
          :allow-create="allowCreate"
          :max-count="maxCount"
          @load-more="emit('loadMore')"
        />
      </ComboboxContent>
    </ComboboxPortal>
  </ComboboxRoot>
</template>

<style>
.select-dropdown-with-suffix {
  /* The suffix is 2.5rem wide, including its 1px divider. */
  width: calc(var(--reka-combobox-trigger-width) + 2.5rem) !important;
}
</style>
