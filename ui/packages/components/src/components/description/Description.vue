<script lang="ts" setup>
import { computed, provide } from "vue";
import type {
  DescriptionAlign,
  DescriptionContext,
  DescriptionLayout,
  DescriptionSize,
} from "./types";
import { descriptionContextKey } from "./types";

const MAX_COLUMNS = 12;

const props = withDefaults(
  defineProps<{
    columns?: number;
    layout?: DescriptionLayout;
    size?: DescriptionSize;
    bordered?: boolean;
    divider?: boolean;
    hover?: boolean;
    title?: string;
    separator?: string;
    emptyText?: string;
    labelWidth?: string | number;
    align?: DescriptionAlign;
  }>(),
  {
    columns: 1,
    layout: "horizontal",
    size: "md",
    bordered: false,
    divider: true,
    hover: true,
    title: undefined,
    separator: ":",
    emptyText: undefined,
    labelWidth: undefined,
    align: undefined,
  }
);

const columns = computed(() =>
  Math.min(Math.max(Math.round(props.columns), 1), MAX_COLUMNS)
);

const context = computed<DescriptionContext>(() => ({
  size: props.size,
  layout: props.layout,
  bordered: props.bordered,
  hover: props.hover,
  divider: props.divider,
  columns: columns.value,
  separator: props.separator,
  emptyText: props.emptyText,
  labelWidth: props.labelWidth,
  align: props.align,
}));

provide(descriptionContextKey, context);

const wrapperClasses = computed(() => ({
  "description-wrapper--grid": columns.value > 1,
  [`description-wrapper--columns-${columns.value}`]: columns.value > 1,
  "description-wrapper--divided":
    props.divider && !props.bordered && columns.value === 1,
  "description-wrapper--grid-divided":
    props.divider && !props.bordered && columns.value > 1,
  "description-wrapper--bordered": props.bordered,
}));
</script>

<template>
  <div class="description">
    <div
      v-if="title || $slots.title || $slots.extra"
      class="description-header"
    >
      <div v-if="title || $slots.title" class="description-title">
        <slot name="title">{{ title }}</slot>
      </div>
      <div v-if="$slots.extra" class="description-extra">
        <slot name="extra" />
      </div>
    </div>
    <dl class="description-wrapper" :class="wrapperClasses">
      <slot />
    </dl>
  </div>
</template>

<style>
@reference "../../styles/tailwind.css";

.description {
  .description-header {
    @apply flex items-center justify-between gap-4 px-4 py-3;

    .description-title {
      @apply text-foreground text-base font-medium;
    }

    .description-extra {
      @apply text-sm;
    }
  }

  .description-wrapper {
    &.description-wrapper--divided {
      @apply divide-border divide-y;
    }

    &.description-wrapper--grid {
      @apply sm:grid!;
    }

    &.description-wrapper--grid-divided {
      @apply overflow-hidden;
    }

    &.description-wrapper--columns-1 {
      grid-template-columns: repeat(1, minmax(0, 1fr));
    }

    &.description-wrapper--columns-2 {
      grid-template-columns: repeat(2, minmax(0, 1fr));
    }

    &.description-wrapper--columns-3 {
      grid-template-columns: repeat(3, minmax(0, 1fr));
    }

    &.description-wrapper--columns-4 {
      grid-template-columns: repeat(4, minmax(0, 1fr));
    }

    &.description-wrapper--columns-5 {
      grid-template-columns: repeat(5, minmax(0, 1fr));
    }

    &.description-wrapper--columns-6 {
      grid-template-columns: repeat(6, minmax(0, 1fr));
    }

    &.description-wrapper--columns-7 {
      grid-template-columns: repeat(7, minmax(0, 1fr));
    }

    &.description-wrapper--columns-8 {
      grid-template-columns: repeat(8, minmax(0, 1fr));
    }

    &.description-wrapper--columns-9 {
      grid-template-columns: repeat(9, minmax(0, 1fr));
    }

    &.description-wrapper--columns-10 {
      grid-template-columns: repeat(10, minmax(0, 1fr));
    }

    &.description-wrapper--columns-11 {
      grid-template-columns: repeat(11, minmax(0, 1fr));
    }

    &.description-wrapper--columns-12 {
      grid-template-columns: repeat(12, minmax(0, 1fr));
    }

    &.description-wrapper--bordered {
      @apply rounded-base relative overflow-hidden;

      &::after {
        @apply border-border pointer-events-none absolute inset-0 border;
        content: "";
        border-radius: inherit;
      }

      > .description-item-wrapper:last-child {
        @apply border-b-0;
      }
    }
  }
}
</style>
