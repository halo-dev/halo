<script lang="ts" setup generic="T extends SegmentedControlValue">
import { RadioGroupItem, RadioGroupRoot } from "reka-ui";
import {
  computed,
  nextTick,
  onBeforeUnmount,
  onMounted,
  shallowRef,
  watch,
  type CSSProperties,
  type ComponentPublicInstance,
} from "vue";
import { useComponentsI18n } from "../../locales";
import { VBadge } from "../badge";
import { vTooltip } from "../tooltip";
import { formatBadgeCount } from "./count";
import type {
  SegmentedControlItemAlign,
  SegmentedControlOption,
  SegmentedControlOrientation,
  SegmentedControlSize,
  SegmentedControlValue,
} from "./types";

const props = withDefaults(
  defineProps<{
    modelValue: T;
    options: readonly SegmentedControlOption<T>[];
    orientation?: SegmentedControlOrientation;
    size?: SegmentedControlSize;
    /**
     * Align the content inside each item. Defaults to `center` for horizontal
     * controls and `start` for vertical controls.
     */
    itemAlign?: SegmentedControlItemAlign;
    /**
     * Track inset in pixels. Defaults to a size-specific value (2/3/4/4/4
     * for xs/sm/md/lg/xl) while keeping the control's outer height unchanged.
     */
    trackPadding?: number;
    block?: boolean;
    disabled?: boolean;
    ariaLabel?: string;
  }>(),
  {
    orientation: "horizontal",
    size: "md",
    itemAlign: undefined,
    trackPadding: undefined,
    block: false,
    disabled: false,
    ariaLabel: undefined,
  }
);

const { locale: componentsLocale } = useComponentsI18n();

const emit = defineEmits<{
  (event: "update:modelValue", value: T): void;
  (event: "change", value: T): void;
}>();

const itemRefs = new Map<T, HTMLElement>();
const indicatorStyle = shallowRef<CSSProperties>({ opacity: 0 });
const indicatorReady = shallowRef(false);

let resizeObserver: ResizeObserver | undefined;
let readyFrame: number | undefined;
let isUnmounted = false;

const resolvedItemAlign = computed<SegmentedControlItemAlign>(() => {
  return (
    props.itemAlign ?? (props.orientation === "vertical" ? "start" : "center")
  );
});

const classes = computed(() => {
  return [
    `segmented-control-${props.size}`,
    `segmented-control-item-align-${resolvedItemAlign.value}`,
    {
      "is-block": props.block,
      "is-disabled": props.disabled,
      "is-indicator-ready": indicatorReady.value,
      "is-vertical": props.orientation === "vertical",
    },
  ];
});

const rootStyle = computed<CSSProperties | undefined>(() => {
  const padding = props.trackPadding;

  if (padding === undefined || !Number.isFinite(padding)) {
    return undefined;
  }

  return {
    "--v-segmented-control-track-padding": `${Math.max(0, padding)}px`,
  } as CSSProperties;
});

function updateIndicator() {
  if (isUnmounted) {
    return;
  }

  const selected = itemRefs.get(props.modelValue);
  const root = selected?.closest<HTMLElement>(".segmented-control");

  if (
    !selected ||
    !root ||
    selected.offsetWidth === 0 ||
    selected.offsetHeight === 0
  ) {
    indicatorStyle.value = { opacity: 0 };
    return;
  }

  indicatorStyle.value = {
    width: `${selected.offsetWidth}px`,
    height: `${selected.offsetHeight}px`,
    transform: `translate3d(${selected.offsetLeft}px, ${selected.offsetTop}px, 0)`,
    opacity: 1,
  };

  if (!indicatorReady.value && typeof requestAnimationFrame === "function") {
    if (readyFrame !== undefined) {
      cancelAnimationFrame(readyFrame);
    }
    readyFrame = requestAnimationFrame(() => {
      indicatorReady.value = true;
      readyFrame = undefined;
    });
  }
}

function scheduleIndicatorUpdate() {
  void nextTick(updateIndicator);
}

function setItemRef(
  value: T,
  element: Element | ComponentPublicInstance | null
) {
  const previous = itemRefs.get(value);

  if (previous && previous !== element) {
    resizeObserver?.unobserve(previous);
  }

  if (element instanceof HTMLElement) {
    itemRefs.set(value, element);
    resizeObserver?.observe(element);
  } else {
    itemRefs.delete(value);
  }
}

function handleUpdate(value: unknown) {
  const next = value as T;

  if (next === props.modelValue) {
    return;
  }

  emit("update:modelValue", next);
  emit("change", next);
}

function hasVisibleLabel(option: SegmentedControlOption<T>) {
  return Boolean(option.label);
}

const formattedBadges = computed(() => {
  const locale = componentsLocale.value;

  return new Map(
    props.options.map((option) => [
      option.value,
      formatBadgeCount(option.badge, locale),
    ])
  );
});

function getBadge(option: SegmentedControlOption<T>) {
  return formattedBadges.value.get(option.value);
}

function hasBadge(option: SegmentedControlOption<T>) {
  return Boolean(getBadge(option));
}

function getOptionTooltip(option: SegmentedControlOption<T>) {
  const badge = getBadge(option);

  if (badge?.label) {
    return badge.label;
  }

  return hasVisibleLabel(option) ? undefined : option.ariaLabel;
}

watch(
  () => [
    props.modelValue,
    props.options,
    props.orientation,
    props.size,
    props.trackPadding,
    props.block,
  ],
  scheduleIndicatorUpdate,
  { flush: "post" }
);

onMounted(() => {
  if (typeof ResizeObserver !== "undefined") {
    resizeObserver = new ResizeObserver(scheduleIndicatorUpdate);
    itemRefs.forEach((element) => resizeObserver?.observe(element));
  }

  scheduleIndicatorUpdate();
});

onBeforeUnmount(() => {
  isUnmounted = true;
  resizeObserver?.disconnect();
  if (readyFrame !== undefined) {
    cancelAnimationFrame(readyFrame);
  }
});

if (import.meta.env.DEV) {
  watch(
    () => props.options.map((option) => option.value),
    (values) => {
      const seen = new Set<SegmentedControlValue>();
      const duplicates = new Set<SegmentedControlValue>();

      for (const value of values) {
        if (seen.has(value)) {
          duplicates.add(value);
        }
        seen.add(value);
      }

      if (duplicates.size > 0) {
        console.warn(
          `[VSegmentedControl] Duplicate option values: ${Array.from(
            duplicates
          ).join(", ")}`
        );
      }

      for (const option of props.options) {
        if (!option.label && option.icon && !option.ariaLabel) {
          console.warn(
            "[VSegmentedControl] An icon-only option must have an accessible name. Add `ariaLabel`."
          );
        }
      }
    },
    { immediate: true }
  );
}
</script>
<template>
  <RadioGroupRoot
    :aria-label="ariaLabel"
    :class="classes"
    :disabled="disabled"
    :model-value="modelValue ?? null"
    class="segmented-control"
    :orientation="orientation"
    :style="rootStyle"
    @update:model-value="handleUpdate"
  >
    <span
      aria-hidden="true"
      class="segmented-control-indicator"
      :style="indicatorStyle"
    />
    <RadioGroupItem
      v-for="option in options"
      :key="option.value"
      :aria-label="hasVisibleLabel(option) ? undefined : option.ariaLabel"
      :disabled="option.disabled"
      :value="option.value"
      as-child
    >
      <button
        :ref="(element) => setItemRef(option.value, element)"
        v-tooltip="getOptionTooltip(option)"
        :class="{ 'is-icon-only': !hasVisibleLabel(option) }"
        class="segmented-control-item"
        type="button"
      >
        <span
          v-if="option.icon"
          aria-hidden="true"
          class="segmented-control-item-icon"
        >
          <component :is="option.icon" />
        </span>
        <span v-if="option.label" class="segmented-control-item-label">
          {{ option.label }}
        </span>
        <VBadge
          v-if="hasBadge(option)"
          :count="getBadge(option)?.display"
          aria-hidden="true"
          class="segmented-control-item-badge"
          color="neutral"
          rounded
          show-zero
          size="xs"
          variant="soft"
        />
      </button>
    </RadioGroupItem>
  </RadioGroupRoot>
</template>
<style>
@reference "../../styles/tailwind.css";

.segmented-control {
  --v-segmented-control-surface-height: calc(
    var(--ui-control-height-md) + 0.25rem
  );
  --v-segmented-control-track-padding: 0.25rem;
  --v-segmented-control-item-height: max(
    1.5rem,
    calc(
      var(--v-segmented-control-surface-height) - 2 *
        var(--v-segmented-control-track-padding)
    )
  );

  @apply rounded-base bg-surface-muted relative isolate inline-flex w-max items-center gap-0.5;

  padding: var(--v-segmented-control-track-padding);

  .segmented-control-indicator {
    @apply bg-surface pointer-events-none absolute top-0 left-0 z-0 rounded-sm shadow-xs;
  }

  &.is-indicator-ready .segmented-control-indicator {
    @media (prefers-reduced-motion: no-preference) {
      @apply transition-[transform,width,height] duration-200 ease-out;
    }
  }

  &.is-block {
    @apply flex w-full;

    &:not(.is-vertical) .segmented-control-item {
      @apply flex-1;
    }
  }

  &.is-vertical {
    @apply flex-col items-stretch;
  }

  &.is-disabled {
    @apply opacity-60;
  }

  .segmented-control-item {
    @apply focus-visible:ring-ring text-foreground-secondary relative z-10 inline-flex cursor-pointer items-center gap-1.5 rounded-sm font-medium whitespace-nowrap transition-[color,background-color,box-shadow] duration-150 focus-visible:ring-2 focus-visible:outline-hidden focus-visible:ring-inset;

    height: var(--v-segmented-control-item-height);

    &:not([data-disabled]):hover {
      @apply text-foreground;
    }

    &[data-state="checked"] {
      @apply text-foreground;
    }

    &[data-disabled] {
      @apply text-foreground-subtle cursor-not-allowed;
    }
  }

  &.segmented-control-item-align-start .segmented-control-item {
    @apply justify-start;
  }

  &.segmented-control-item-align-center .segmented-control-item {
    @apply justify-center;
  }

  &.segmented-control-item-align-end .segmented-control-item {
    @apply justify-end;
  }

  .segmented-control-item-icon {
    @apply flex shrink-0 items-center justify-center;
  }

  .segmented-control-item-badge {
    @apply flex shrink-0 items-center;

    .badge-indicator {
      @apply bg-surface-fill text-foreground-secondary text-[11px] font-medium;
    }
  }

  .segmented-control-item[data-state="checked"]
    .segmented-control-item-badge
    .badge-indicator {
    @apply bg-primary/10 text-primary-strong;
  }
}

.segmented-control-xs {
  --v-segmented-control-surface-height: calc(
    var(--ui-control-height-xs) + 0.25rem
  );
  --v-segmented-control-track-padding: 0.125rem;

  .segmented-control-item {
    padding-inline: var(--ui-control-padding-x-xs);
    font-size: var(--ui-control-font-size-xs);
    line-height: var(--ui-control-line-height-xs);
    gap: var(--ui-control-gap-xs);
  }

  .segmented-control-item.is-icon-only {
    min-inline-size: var(--v-segmented-control-item-height);
    padding-inline: 0;
  }

  .segmented-control-item-icon svg {
    inline-size: var(--ui-control-icon-size-xs);
    block-size: var(--ui-control-icon-size-xs);
  }
}

.segmented-control-md {
  --v-segmented-control-surface-height: calc(
    var(--ui-control-height-md) + 0.25rem
  );
  --v-segmented-control-track-padding: 0.25rem;

  .segmented-control-item {
    padding-inline: var(--ui-control-padding-x-md);
    font-size: var(--ui-control-font-size-md);
    line-height: var(--ui-control-line-height-md);
    gap: var(--ui-control-gap-md);
  }

  .segmented-control-item.is-icon-only {
    min-inline-size: var(--v-segmented-control-item-height);
    padding-inline: 0;
  }

  .segmented-control-item-icon svg {
    inline-size: var(--ui-control-icon-size-md);
    block-size: var(--ui-control-icon-size-md);
  }
}

.segmented-control-sm {
  --v-segmented-control-surface-height: calc(
    var(--ui-control-height-sm) + 0.25rem
  );
  --v-segmented-control-track-padding: 0.1875rem;

  .segmented-control-item {
    padding-inline: var(--ui-control-padding-x-sm);
    font-size: var(--ui-control-font-size-sm);
    line-height: var(--ui-control-line-height-sm);
    gap: var(--ui-control-gap-sm);
  }

  .segmented-control-item.is-icon-only {
    min-inline-size: var(--v-segmented-control-item-height);
    padding-inline: 0;
  }

  .segmented-control-item-icon svg {
    inline-size: var(--ui-control-icon-size-sm);
    block-size: var(--ui-control-icon-size-sm);
  }
}

.segmented-control-lg {
  --v-segmented-control-surface-height: calc(
    var(--ui-control-height-lg) + 0.25rem
  );
  --v-segmented-control-track-padding: 0.25rem;

  .segmented-control-item {
    padding-inline: var(--ui-control-padding-x-lg);
    font-size: var(--ui-control-font-size-lg);
    line-height: var(--ui-control-line-height-lg);
    gap: var(--ui-control-gap-lg);
  }

  .segmented-control-item.is-icon-only {
    min-inline-size: var(--v-segmented-control-item-height);
    padding-inline: 0;
  }

  .segmented-control-item-icon svg {
    inline-size: var(--ui-control-icon-size-lg);
    block-size: var(--ui-control-icon-size-lg);
  }
}

.segmented-control-xl {
  --v-segmented-control-surface-height: calc(
    var(--ui-control-height-xl) + 0.25rem
  );
  --v-segmented-control-track-padding: 0.25rem;

  .segmented-control-item {
    padding-inline: var(--ui-control-padding-x-xl);
    font-size: var(--ui-control-font-size-xl);
    line-height: var(--ui-control-line-height-xl);
    gap: var(--ui-control-gap-xl);
  }

  .segmented-control-item.is-icon-only {
    min-inline-size: var(--v-segmented-control-item-height);
    padding-inline: 0;
  }

  .segmented-control-item-icon svg {
    inline-size: var(--ui-control-icon-size-xl);
    block-size: var(--ui-control-icon-size-xl);
  }
}

@media (prefers-reduced-motion: reduce) {
  .segmented-control .segmented-control-item {
    @apply transition-none;
  }
}
</style>
