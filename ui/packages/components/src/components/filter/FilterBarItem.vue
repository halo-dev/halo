<script lang="ts" setup>
import { useSlots } from "vue";
import type { FilterBarEntry } from "./bar";
import { useFilterBarEntry } from "./useFilterBarEntry";

const props = withDefaults(
  defineProps<{
    /**
     * Label displayed in the unified filter panel.
     */
    label: string;
    /**
     * Whether the custom filter currently has a value.
     */
    active?: boolean;
    /**
     * Text displayed next to the label in the unified filter panel.
     */
    summary?: string;
    /**
     * Width of the unified panel when this filter is open.
     */
    panelWidth?: string;
  }>(),
  {
    active: false,
    summary: undefined,
    panelWidth: undefined,
  }
);

const emit = defineEmits<{
  (event: "clear"): void;
}>();

defineSlots<{
  default?: () => unknown;
  panel?: (props: { close: () => void }) => unknown;
}>();

const slots = useSlots();
const panelSlot = slots.panel;

const entry: FilterBarEntry = {
  getLabel: () => props.label,
  isActive: () => props.active,
  getSummary: () => props.summary,
  clear: () => emit("clear"),
  getPanelWidth: () => props.panelWidth,
};

if (panelSlot) {
  entry.renderPanel = ({ close }) => panelSlot({ close });
}

useFilterBarEntry(entry);
</script>

<template>
  <slot />
</template>
