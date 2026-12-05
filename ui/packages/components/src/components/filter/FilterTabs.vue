<script lang="ts" setup>
import { computed } from "vue";
import { useComponentsI18n } from "../../locales";
import type { FilterTabItem } from "./types";

const props = withDefaults(
  defineProps<{
    /**
     * Accessible label of the tab group.
     */
    label?: string;
    /**
     * Tabs rendered in the group.
     */
    items?: FilterTabItem[];
    /**
     * The selected tab value.
     */
    modelValue?: string | number;
  }>(),
  {
    label: undefined,
    items: () => [],
    modelValue: undefined,
  }
);

const emit = defineEmits<{
  (event: "update:modelValue", value: string | number): void;
}>();

const { t } = useComponentsI18n();

const labelText = computed(() => props.label ?? t("filter.filters"));

function select(item: FilterTabItem) {
  if (item.disabled || item.value === props.modelValue) {
    return;
  }

  emit("update:modelValue", item.value);
}
</script>

<template>
  <div
    class="flex min-w-0 [scrollbar-width:none] items-center gap-3.5 overflow-x-auto overscroll-x-contain @max-[560px]:gap-2.5 @max-[400px]:gap-2 [&::-webkit-scrollbar]:hidden"
    role="group"
    :aria-label="labelText"
  >
    <button
      v-for="item in items"
      :key="item.value"
      type="button"
      class="group focus-visible:ring-ring relative inline-flex h-7 shrink-0 cursor-pointer items-center gap-1.5 rounded-sm px-0 text-xs whitespace-nowrap transition-colors focus:outline-hidden focus-visible:ring-2 disabled:cursor-not-allowed disabled:opacity-60 @max-[400px]:text-[11px]"
      :class="
        item.value === modelValue
          ? 'text-foreground font-semibold'
          : 'text-foreground-muted hover:text-foreground'
      "
      :disabled="item.disabled"
      :aria-pressed="item.value === modelValue"
      @click="select(item)"
    >
      <span>{{ item.label }}</span>
      <span
        v-if="item.count !== undefined"
        class="flex h-4 min-w-4 items-center justify-center rounded-full px-1 text-[10px] leading-none font-medium tabular-nums @max-[400px]:h-3.5 @max-[400px]:min-w-3.5 @max-[400px]:px-0.5 @max-[400px]:text-[9px]"
        :class="
          item.value === modelValue
            ? 'bg-primary/10 text-primary'
            : 'bg-surface-muted text-foreground-muted'
        "
      >
        {{ item.count }}
      </span>
      <span
        v-if="item.value === modelValue"
        class="bg-primary absolute inset-x-0 bottom-0 h-0.5 rounded-full"
        aria-hidden="true"
      />
    </button>
  </div>
</template>
