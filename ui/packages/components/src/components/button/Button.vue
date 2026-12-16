<template>
  <component
    :is="as"
    v-tooltip="label"
    :aria-busy="loading ? 'true' : undefined"
    :aria-disabled="!isNativeButton && disabled ? 'true' : undefined"
    :aria-label="label"
    :class="classes()"
    :disabled="isNativeButton ? disabled : undefined"
    :tabindex="!isNativeButton && disabled ? -1 : undefined"
    :type="isNativeButton ? nativeType : undefined"
    class="btn"
    @click="handleClick"
    @keydown="handleKeydown"
  >
    <span v-if="$slots.icon || loading" aria-hidden="true" class="btn-icon">
      <svg
        v-if="loading"
        aria-hidden="true"
        class="animate-spin"
        fill="none"
        viewBox="0 0 24 24"
        xmlns="http://www.w3.org/2000/svg"
      >
        <circle
          class="opacity-25"
          cx="12"
          cy="12"
          r="10"
          stroke="currentColor"
          stroke-width="4"
        ></circle>
        <path
          class="opacity-75"
          d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4zm2 5.291A7.962 7.962 0 014 12H0c0 3.042 1.135 5.824 3 7.938l3-2.647z"
          fill="currentColor"
        ></path>
      </svg>
      <slot v-else name="icon" />
    </span>
    <span v-if="$slots.default" class="btn-content">
      <slot />
    </span>
  </component>
</template>

<script lang="ts" setup>
import { computed, inject, useAttrs, useSlots, type Component } from "vue";
import type { RouteLocationRaw } from "vue-router";
import { routerKey } from "vue-router";
import { warnDeprecatedProp } from "../../utils/deprecated";
import { vTooltip } from "../tooltip";
import type {
  ButtonColor,
  ButtonNativeType,
  ButtonShape,
  ButtonSize,
  ButtonType,
  ButtonVariant,
} from "./types";

const props = withDefaults(
  defineProps<{
    /** Semantic color of the button. Takes precedence over `type`. */
    color?: ButtonColor;
    /**
     * @deprecated Use `color` instead. Kept for compatibility until 2.31.
     */
    type?: ButtonType;
    /** Visual weight of the button. */
    variant?: ButtonVariant;
    size?: ButtonSize;
    /**
     * @deprecated Use `shape="circle"` instead.
     */
    circle?: boolean;
    shape?: ButtonShape;
    /**
     * @deprecated Use `variant="ghost"` instead.
     */
    ghost?: boolean;
    /** Accessible name of the button, also used as the tooltip content. */
    label?: string;
    /** Element or component to render as, for example `"a"`. */
    as?: string | Component;
    /** Native `type` attribute of the rendered `<button>`. */
    nativeType?: ButtonNativeType;
    block?: boolean;
    disabled?: boolean;
    loading?: boolean;
    /** Route to navigate to, only applies to native buttons. */
    route?: RouteLocationRaw | undefined;
  }>(),
  {
    color: undefined,
    type: undefined,
    variant: undefined,
    size: "md",
    circle: false,
    shape: "default",
    ghost: false,
    label: undefined,
    as: "button",
    nativeType: "button",
    block: false,
    disabled: false,
    loading: false,
    route: undefined,
  }
);

const router = inject(routerKey, undefined);
const slots = useSlots();
const attrs = useAttrs();
const emit = defineEmits<{
  (event: "click", mouseEvent: MouseEvent): void;
}>();

if (props.type !== undefined) {
  warnDeprecatedProp("VButton", 'the "type" prop', 'Use "color" instead.');
}
if (props.circle) {
  warnDeprecatedProp(
    "VButton",
    'the "circle" prop',
    'Use shape="circle" instead.'
  );
}
if (props.ghost) {
  warnDeprecatedProp(
    "VButton",
    'the "ghost" prop',
    'Use variant="ghost" instead.'
  );
}
if (props.color === "secondary" || props.type === "secondary") {
  warnDeprecatedProp(
    "VButton",
    'color="secondary"',
    'Use color="neutral" instead.'
  );
}
if (props.color === "default" || props.type === "default") {
  warnDeprecatedProp(
    "VButton",
    'color="default"',
    'Use color="neutral" instead.'
  );
}

const isNativeButton = computed(() => props.as === "button");
const isInactive = computed(() => props.disabled || props.loading);

const requestedColor = computed<ButtonColor | "neutral">(
  () => props.color ?? props.type ?? "neutral"
);

const resolvedColor = computed<ButtonColor | "neutral">(() => {
  if (requestedColor.value === "default") {
    return "neutral";
  }

  if (requestedColor.value === "secondary") {
    return "neutral";
  }

  return requestedColor.value;
});

const resolvedShape = computed<ButtonShape>(() =>
  props.circle ? "circle" : props.shape
);

const resolvedVariant = computed<ButtonVariant>(() => {
  if (props.ghost) {
    return "ghost";
  }

  if (props.variant) {
    return props.variant;
  }

  return requestedColor.value === "neutral" ||
    requestedColor.value === "default"
    ? "outline"
    : "solid";
});

let warnedMissingAccessibleName = false;

function iconOnly() {
  return !slots.default && !!(slots.icon || props.loading);
}

function classes() {
  const isIconOnly = iconOnly();

  if (
    import.meta.env.DEV &&
    isIconOnly &&
    !warnedMissingAccessibleName &&
    !props.label &&
    !attrs["aria-label"] &&
    !attrs["aria-labelledby"]
  ) {
    warnedMissingAccessibleName = true;
    console.warn(
      "[VButton] An icon-only button must have an accessible name. Add `label`, `aria-label` or `aria-labelledby`."
    );
  }

  return [
    `btn-${props.size}`,
    `btn-${resolvedColor.value}`,
    { "btn-circle": resolvedShape.value === "circle" },
    { "btn-round": resolvedShape.value === "round" },
    { "btn-icon-only": isIconOnly },
    { "btn-block": props.block },
    { "btn-loading": props.loading },
    { "btn-outline": resolvedVariant.value === "outline" },
    { "btn-solid": resolvedVariant.value === "solid" },
    { "btn-ghost": resolvedVariant.value === "ghost" },
    { "btn-soft": resolvedVariant.value === "soft" },
  ];
}

function handleClick(event: MouseEvent) {
  if (isInactive.value) {
    event.preventDefault();
    event.stopPropagation();
    return;
  }
  if (props.route && isNativeButton.value) {
    router?.push(props.route);
  }
  emit("click", event);
}

function handleKeydown(event: KeyboardEvent) {
  if (isNativeButton.value || !isInactive.value) {
    return;
  }
  if (event.key !== "Enter" && event.key !== " ") {
    return;
  }
  event.preventDefault();
  event.stopPropagation();
}
</script>

<style>
@reference "../../styles/tailwind.css";

.btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  cursor: pointer;
  user-select: none;
  appearance: none;
  border-radius: var(--ui-radius);
  transition: all 150ms cubic-bezier(0.4, 0, 0.2, 1);
  text-align: center;
  text-decoration: none;
  white-space: nowrap;
  vertical-align: middle;
  outline-width: 0;
  border-style: none;
  min-height: var(--btn-height, var(--ui-control-height-md));
  padding-left: var(--btn-padding-x, var(--ui-control-padding-x-md));
  padding-right: var(--btn-padding-x, var(--ui-control-padding-x-md));
  font-size: var(--btn-font-size, var(--ui-control-font-size-md));
  line-height: var(--btn-line-height, var(--ui-control-line-height-md));
  font-weight: 500;
  gap: var(--btn-gap, var(--ui-control-gap-md));
  background-color: var(--btn-bg, transparent) !important;
  color: var(--btn-color, inherit);
  border: var(--btn-border, 1px solid var(--ui-color-input));

  &:hover {
    opacity: 0.9;
    background-color: var(
      --btn-hover-bg,
      var(--ui-color-surface-hover)
    ) !important;
  }

  &:focus-visible {
    outline: 2px solid var(--ui-color-ring);
    outline-offset: 2px;
  }

  &:not(:disabled):not([aria-disabled="true"]):not(.btn-loading):active {
    opacity: 1;
    background-color: var(
      --btn-active-bg,
      var(--ui-color-surface-pressed)
    ) !important;
  }

  &:disabled,
  &[aria-disabled="true"] {
    opacity: 0.5;
    cursor: not-allowed;
  }

  &.btn-loading {
    cursor: not-allowed;

    &:hover,
    &:active {
      opacity: 1;
    }
  }

  &.btn-block {
    width: 100%;
  }

  .btn-icon {
    height: var(--btn-icon-size, var(--ui-control-icon-size-md));
    width: var(--btn-icon-size, var(--ui-control-icon-size-md));
    color: var(--btn-icon-color, currentColor);
    display: inline-flex;
    align-items: center;
    justify-content: center;

    > * {
      height: 100%;
      width: 100%;
    }
  }

  &:not(.btn-icon-only) .btn-icon {
    height: 1.15em;
    width: 1.15em;
  }

  &.btn-round {
    border-radius: 9999px;
  }
}

.btn-xs {
  --btn-height: var(--ui-control-height-xs);
  --btn-padding-x: var(--ui-control-padding-x-xs);
  --btn-font-size: var(--ui-control-font-size-xs);
  --btn-line-height: var(--ui-control-line-height-xs);
  --btn-icon-size: var(--ui-control-icon-size-xs);
  --btn-gap: var(--ui-control-gap-xs);
}

.btn-sm {
  --btn-height: var(--ui-control-height-sm);
  --btn-padding-x: var(--ui-control-padding-x-sm);
  --btn-font-size: var(--ui-control-font-size-sm);
  --btn-line-height: var(--ui-control-line-height-sm);
  --btn-icon-size: var(--ui-control-icon-size-sm);
  --btn-gap: var(--ui-control-gap-sm);
}

.btn-md {
  --btn-height: var(--ui-control-height-md);
  --btn-padding-x: var(--ui-control-padding-x-md);
  --btn-font-size: var(--ui-control-font-size-md);
  --btn-line-height: var(--ui-control-line-height-md);
  --btn-icon-size: var(--ui-control-icon-size-md);
  --btn-gap: var(--ui-control-gap-md);
}

.btn-lg {
  --btn-height: var(--ui-control-height-lg);
  --btn-padding-x: var(--ui-control-padding-x-lg);
  --btn-font-size: var(--ui-control-font-size-lg);
  --btn-line-height: var(--ui-control-line-height-lg);
  --btn-icon-size: var(--ui-control-icon-size-lg);
  --btn-gap: var(--ui-control-gap-lg);
}

.btn-xl {
  --btn-height: var(--ui-control-height-xl);
  --btn-padding-x: var(--ui-control-padding-x-xl);
  --btn-font-size: var(--ui-control-font-size-xl);
  --btn-line-height: var(--ui-control-line-height-xl);
  --btn-icon-size: var(--ui-control-icon-size-xl);
  --btn-gap: var(--ui-control-gap-xl);
}

.btn-icon-only {
  width: var(--btn-height, var(--ui-control-height-md));
  padding-left: 0;
  padding-right: 0;
  gap: 0;
}

.btn-circle {
  width: var(--btn-height, var(--ui-control-height-md));
  padding: 0;
  border-radius: 9999px;
}

.btn-neutral,
.btn-secondary {
  --btn-solid-bg: var(--ui-color-neutral);
  --btn-solid-fg: var(--ui-color-neutral-foreground);
  --btn-accent: var(--ui-color-neutral);
  --btn-outline-border: var(--ui-color-input);
  --btn-outline-fg: var(--ui-color-foreground);
  --btn-soft-bg: var(--ui-color-surface-muted);
  --btn-soft-fg: var(--ui-color-foreground-secondary);
  --btn-ghost-fg: var(--ui-color-foreground);
}

.btn-primary {
  --btn-solid-bg: var(--ui-color-primary);
  --btn-solid-fg: var(--ui-color-primary-foreground);
  --btn-accent: var(--ui-color-primary);
  --btn-outline-border: var(--ui-color-primary);
  --btn-strong-fg: oklch(
    from var(--ui-color-primary)
      clamp(
        var(--ui-strong-lightness-min, 0),
        l,
        var(--ui-strong-lightness-max, 0.58)
      )
      c h
  );
  --btn-outline-fg: var(--btn-strong-fg);
  --btn-soft-bg: color-mix(in oklab, var(--ui-color-primary) 12%, transparent);
  --btn-soft-fg: var(--btn-strong-fg);
  --btn-ghost-fg: var(--btn-strong-fg);
}

.btn-danger {
  --btn-solid-bg: var(--ui-color-danger);
  --btn-solid-fg: var(--ui-color-danger-foreground);
  --btn-accent: var(--ui-color-danger);
  --btn-outline-border: var(--ui-color-danger);
  --btn-strong-fg: oklch(
    from var(--ui-color-danger)
      clamp(
        var(--ui-strong-lightness-min, 0),
        l,
        var(--ui-strong-lightness-max, 0.58)
      )
      c h
  );
  --btn-outline-fg: var(--btn-strong-fg);
  --btn-soft-bg: color-mix(in oklab, var(--ui-color-danger) 12%, transparent);
  --btn-soft-fg: var(--btn-strong-fg);
  --btn-ghost-fg: var(--btn-strong-fg);
}

.btn-success {
  --btn-solid-bg: var(--ui-color-success);
  --btn-solid-fg: var(--ui-color-success-foreground);
  --btn-accent: var(--ui-color-success);
  --btn-outline-border: var(--ui-color-success);
  --btn-strong-fg: oklch(
    from var(--ui-color-success)
      clamp(
        var(--ui-strong-lightness-min, 0),
        l,
        var(--ui-strong-lightness-max, 0.58)
      )
      c h
  );
  --btn-outline-fg: var(--btn-strong-fg);
  --btn-soft-bg: color-mix(in oklab, var(--ui-color-success) 12%, transparent);
  --btn-soft-fg: var(--btn-strong-fg);
  --btn-ghost-fg: var(--btn-strong-fg);
}

.btn-warning {
  --btn-solid-bg: var(--ui-color-warning);
  --btn-solid-fg: var(--ui-color-warning-foreground);
  --btn-accent: var(--ui-color-warning);
  --btn-outline-border: var(--ui-color-warning);
  --btn-strong-fg: oklch(
    from var(--ui-color-warning)
      clamp(
        var(--ui-strong-lightness-min, 0),
        l,
        var(--ui-strong-lightness-max, 0.58)
      )
      c h
  );
  --btn-outline-fg: var(--btn-strong-fg);
  --btn-soft-bg: color-mix(in oklab, var(--ui-color-warning) 12%, transparent);
  --btn-soft-fg: var(--btn-strong-fg);
  --btn-ghost-fg: var(--btn-strong-fg);
}

.btn-info {
  --btn-solid-bg: var(--ui-color-info);
  --btn-solid-fg: var(--ui-color-info-foreground);
  --btn-accent: var(--ui-color-info);
  --btn-outline-border: var(--ui-color-info);
  --btn-strong-fg: oklch(
    from var(--ui-color-info)
      clamp(
        var(--ui-strong-lightness-min, 0),
        l,
        var(--ui-strong-lightness-max, 0.58)
      )
      c h
  );
  --btn-outline-fg: var(--btn-strong-fg);
  --btn-soft-bg: color-mix(in oklab, var(--ui-color-info) 12%, transparent);
  --btn-soft-fg: var(--btn-strong-fg);
  --btn-ghost-fg: var(--btn-strong-fg);
}

.btn-neutral,
.btn-secondary,
.btn-primary,
.btn-danger,
.btn-success,
.btn-warning,
.btn-info {
  --btn-bg: var(--btn-solid-bg);
  --btn-color: var(--btn-solid-fg);
  --btn-border: none;
  --btn-icon-color: var(--btn-solid-fg);
  --btn-hover-bg: color-mix(
    in oklab,
    var(--btn-accent) 90%,
    var(--ui-color-mix)
  );
  --btn-active-bg: color-mix(
    in oklab,
    var(--btn-accent) 82%,
    var(--ui-color-mix)
  );
}

.btn-outline {
  --btn-bg: transparent;
  --btn-color: var(--btn-outline-fg, inherit);
  --btn-border: 1px solid var(--btn-outline-border, var(--ui-color-input));
  --btn-icon-color: var(--btn-outline-fg, inherit);
  --btn-hover-bg: color-mix(in oklab, var(--btn-accent) 10%, transparent);
  --btn-active-bg: color-mix(in oklab, var(--btn-accent) 16%, transparent);
}

.btn-outline.btn-neutral,
.btn-outline.btn-secondary {
  --btn-hover-bg: var(--ui-color-surface-hover);
  --btn-active-bg: var(--ui-color-surface-pressed);
}

.btn-soft {
  --btn-bg: var(--btn-soft-bg);
  --btn-color: var(--btn-soft-fg);
  --btn-border: none;
  --btn-icon-color: var(--btn-soft-fg);
  --btn-hover-bg: color-mix(in oklab, var(--btn-accent) 15%, transparent);
  --btn-active-bg: color-mix(in oklab, var(--btn-accent) 20%, transparent);
}

.btn-soft.btn-neutral,
.btn-soft.btn-secondary {
  --btn-hover-bg: var(--ui-color-surface-hover);
  --btn-active-bg: var(--ui-color-surface-pressed);
}

.btn-ghost {
  background-color: transparent !important;
  border: none;
  --btn-bg: transparent;
  --btn-color: var(--btn-ghost-fg, inherit);
  --btn-icon-color: var(--btn-ghost-fg, inherit);
  --btn-hover-bg: color-mix(in oklab, var(--btn-accent) 10%, transparent);
  --btn-active-bg: color-mix(in oklab, var(--btn-accent) 15%, transparent);
}

.btn-ghost.btn-neutral,
.btn-ghost.btn-secondary {
  --btn-hover-bg: var(--ui-color-surface-hover);
  --btn-active-bg: var(--ui-color-surface-pressed);
}
</style>
