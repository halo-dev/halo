<script lang="ts" setup>
import { computed, useSlots } from "vue";
import type { BadgeColor, BadgeSize, BadgeVariant } from "./types";

const props = withDefaults(
  defineProps<{
    color?: BadgeColor;
    variant?: BadgeVariant;
    size?: BadgeSize;
    /**
     * Numeric count or short text. Numeric values above `max` are rendered as
     * `${max}+`.
     */
    count?: number | string;
    max?: number;
    showZero?: boolean;
    /**
     * Render a dot without a count. Ignored when the `content` slot is used.
     */
    dot?: boolean;
    rounded?: boolean;
    /**
     * Add a surface-colored ring around the badge. Useful for overlays.
     */
    ring?: boolean;
    /**
     * Accessible name. When omitted, count badges expose their own text and
     * dot/content badges are treated as decorative.
     */
    label?: string;
  }>(),
  {
    color: "neutral",
    variant: "soft",
    size: "sm",
    count: undefined,
    max: 99,
    showZero: false,
    dot: false,
    rounded: false,
    ring: false,
    label: undefined,
  }
);

const slots = useSlots();

const hasTarget = computed(() => Boolean(slots.default));
const hasContent = computed(() => Boolean(slots.content));

const isDotOnly = computed(() => {
  return !hasContent.value && props.dot;
});

const hasCount = computed(() => {
  return (
    !hasContent.value &&
    !props.dot &&
    props.count !== undefined &&
    props.count !== ""
  );
});

const isVisible = computed(() => {
  if (hasContent.value || isDotOnly.value) {
    return true;
  }

  if (!hasCount.value) {
    return false;
  }

  return props.count !== 0 || props.showZero;
});

const isTruncated = computed(() => {
  return (
    hasCount.value &&
    typeof props.count === "number" &&
    Number.isFinite(props.count) &&
    props.count > props.max
  );
});

const displayCount = computed(() => {
  return isTruncated.value ? `${props.max}+` : String(props.count);
});

const classes = computed(() => {
  return [
    `badge--${props.color}`,
    `badge--${props.variant}`,
    `badge--${props.size}`,
    {
      "badge--dot-only": isDotOnly.value,
      "badge--count": hasCount.value,
      "badge--content": hasContent.value,
      "badge--rounded": props.rounded,
      "badge--ring": props.ring,
    },
  ];
});

const indicatorAttrs = computed(() => {
  if (props.label) {
    return {
      role: "img",
      "aria-label": props.label,
    };
  }

  if (isDotOnly.value || hasContent.value) {
    return {
      "aria-hidden": true,
    };
  }

  return {};
});
</script>

<template>
  <span class="badge-wrapper" :class="{ 'badge-wrapper--overlay': hasTarget }">
    <slot v-if="hasTarget" />
    <span
      v-if="isVisible"
      v-bind="indicatorAttrs"
      class="badge-indicator"
      :class="classes"
    >
      <span v-if="hasContent" class="badge-content">
        <slot name="content" />
      </span>
      <template v-else-if="hasCount">
        <template v-if="isTruncated">
          <span aria-hidden="true">{{ displayCount }}</span>
          <span class="badge-sr-only">{{ count }}</span>
        </template>
        <template v-else>{{ displayCount }}</template>
      </template>
    </span>
  </span>
</template>

<style>
@reference "../../styles/tailwind.css";

.badge-wrapper {
  position: relative;
  display: inline-flex;
  flex: none;
  vertical-align: middle;
}

.badge-wrapper--overlay > .badge-indicator {
  position: absolute;
  top: 0;
  right: 0;
  z-index: 1;
  transform: translate(50%, -50%);
  pointer-events: none;
}

.badge-indicator {
  --badge-height: 1.25rem;
  --badge-min-width: 1.25rem;
  --badge-padding-x: 0.375rem;
  --badge-font-size: 0.6875rem;
  --badge-icon-size: 0.75rem;
  --badge-dot-size: 8px;

  box-sizing: border-box;
  display: inline-flex;
  flex: none;
  align-items: center;
  justify-content: center;
  min-block-size: var(--badge-height);
  min-inline-size: var(--badge-min-width);
  padding-inline: var(--badge-padding-x);
  border: 1px solid transparent;
  border-radius: var(--ui-radius);
  font-size: var(--badge-font-size);
  font-variant-numeric: tabular-nums;
  font-weight: 500;
  line-height: 1;
  white-space: nowrap;
  vertical-align: middle;

  &.badge--xs {
    --badge-height: 1rem;
    --badge-min-width: 1rem;
    --badge-padding-x: 0.25rem;
    --badge-font-size: 0.625rem;
    --badge-icon-size: 0.625rem;
    --badge-dot-size: 6px;
  }

  &.badge--md {
    --badge-height: 1.5rem;
    --badge-min-width: 1.5rem;
    --badge-padding-x: 0.5rem;
    --badge-font-size: 0.75rem;
    --badge-icon-size: 0.875rem;
    --badge-dot-size: 10px;
  }

  &.badge--rounded {
    border-radius: 9999px;
  }

  &.badge--soft {
    border-color: transparent;
    background: var(--badge-soft);
    color: var(--badge-strong);
  }

  &.badge--solid {
    border-color: var(--badge-solid, var(--badge-color));
    background: var(--badge-solid, var(--badge-color));
    color: var(--badge-fg);
  }

  &.badge--outline {
    border-color: color-mix(
      in oklab,
      var(--badge-color) 38%,
      var(--ui-color-border)
    );
    background: transparent;
    color: var(--badge-strong);
  }

  &.badge--ring {
    box-shadow: 0 0 0 2px var(--badge-ring-color, var(--ui-color-surface));
  }

  &.badge--dot-only {
    inline-size: var(--badge-dot-size);
    block-size: var(--badge-dot-size);
    min-inline-size: 0;
    min-block-size: 0;
    padding: 0;
    border-color: var(--badge-color);
    border-radius: 9999px;
    background: var(--badge-color);
  }

  &.badge--dot-only.badge--outline {
    border-width: 1.5px;
    background: transparent;
  }

  &.badge--content {
    padding-inline: 3px;
  }

  .badge-content {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    inline-size: var(--badge-icon-size);
    block-size: var(--badge-icon-size);

    svg,
    img {
      inline-size: 100%;
      block-size: 100%;
      object-fit: contain;
    }
  }

  .badge-sr-only {
    position: absolute;
    inline-size: 1px;
    block-size: 1px;
    padding: 0;
    margin: -1px;
    overflow: hidden;
    clip: rect(0, 0, 0, 0);
    white-space: nowrap;
    border-width: 0;
  }

  &.badge--neutral {
    --badge-color: var(--ui-color-neutral);
    --badge-fg: var(--ui-color-neutral-foreground);
    --badge-soft: var(--ui-color-surface-muted);
    --badge-strong: var(--ui-color-foreground-secondary);
  }

  &.badge--primary {
    --badge-color: var(--ui-color-primary);
    --badge-fg: var(--ui-color-primary-foreground);
    --badge-solid: oklch(
      from var(--ui-color-primary)
        clamp(
          var(--ui-strong-lightness-min, 0),
          l,
          var(--ui-strong-lightness-max, 0.58)
        )
        c h
    );
    --badge-soft: color-mix(in oklab, var(--ui-color-primary) 12%, transparent);
    --badge-strong: oklch(
      from var(--ui-color-primary)
        clamp(
          var(--ui-strong-lightness-min, 0),
          l,
          var(--ui-strong-lightness-max, 0.58)
        )
        c h
    );
  }

  &.badge--success {
    --badge-color: var(--ui-color-success);
    --badge-fg: var(--ui-color-success-foreground);
    --badge-soft: color-mix(in oklab, var(--ui-color-success) 12%, transparent);
    --badge-strong: oklch(
      from var(--ui-color-success)
        clamp(
          var(--ui-strong-lightness-min, 0),
          l,
          var(--ui-strong-lightness-max, 0.58)
        )
        c h
    );
  }

  &.badge--warning {
    --badge-color: var(--ui-color-warning);
    --badge-fg: var(--ui-color-warning-foreground);
    --badge-soft: color-mix(in oklab, var(--ui-color-warning) 12%, transparent);
    --badge-strong: oklch(
      from var(--ui-color-warning)
        clamp(
          var(--ui-strong-lightness-min, 0),
          l,
          var(--ui-strong-lightness-max, 0.58)
        )
        c h
    );
  }

  &.badge--info {
    --badge-color: var(--ui-color-info);
    --badge-fg: var(--ui-color-info-foreground);
    --badge-soft: color-mix(in oklab, var(--ui-color-info) 12%, transparent);
    --badge-strong: oklch(
      from var(--ui-color-info)
        clamp(
          var(--ui-strong-lightness-min, 0),
          l,
          var(--ui-strong-lightness-max, 0.58)
        )
        c h
    );
  }

  &.badge--danger {
    --badge-color: var(--ui-color-danger);
    --badge-fg: var(--ui-color-danger-foreground);
    --badge-soft: color-mix(in oklab, var(--ui-color-danger) 12%, transparent);
    --badge-strong: oklch(
      from var(--ui-color-danger)
        clamp(
          var(--ui-strong-lightness-min, 0),
          l,
          var(--ui-strong-lightness-max, 0.58)
        )
        c h
    );
  }
}
</style>
