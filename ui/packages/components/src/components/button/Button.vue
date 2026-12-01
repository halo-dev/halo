<template>
  <component
    :is="as"
    v-tooltip="label"
    :aria-busy="loading ? 'true' : undefined"
    :aria-disabled="!isNativeButton && disabled ? 'true' : undefined"
    :aria-label="label"
    :class="classes()"
    :disabled="isNativeButton ? disabled : undefined"
    :type="isNativeButton ? 'button' : undefined"
    class="btn"
    @click="handleClick"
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
import { vTooltip } from "../tooltip";
import type {
  ButtonColor,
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
    block?: boolean;
    disabled?: boolean;
    loading?: boolean;
    /** Route to navigate to, only applies to native buttons. */
    route?: RouteLocationRaw | undefined;
  }>(),
  {
    color: undefined,
    type: undefined,
    variant: "solid",
    size: "md",
    circle: false,
    shape: "default",
    ghost: false,
    label: undefined,
    as: "button",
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
  (event: "click"): void;
}>();

const isNativeButton = computed(() => props.as === "button");

const resolvedColor = computed<ButtonColor>(
  () => props.color ?? props.type ?? "default"
);

const resolvedShape = computed<ButtonShape>(() =>
  props.circle ? "circle" : props.shape
);

const resolvedVariant = computed<ButtonVariant>(() =>
  props.ghost ? "ghost" : props.variant
);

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
    { "btn-ghost": resolvedVariant.value === "ghost" },
    { "btn-soft": resolvedVariant.value === "soft" },
  ];
}

function handleClick(event: MouseEvent) {
  if (props.disabled || props.loading) {
    event.preventDefault();
    return;
  }
  if (props.route && isNativeButton.value) {
    router?.push(props.route);
  }
  emit("click");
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
      var(--ui-color-surface-muted)
    ) !important;
  }

  &:focus-visible {
    outline: 2px solid var(--ui-color-ring);
    outline-offset: 2px;
  }

  &:not(:disabled):not([aria-disabled="true"]):not(.btn-loading):active {
    opacity: 1;
    background-color: var(--btn-active-bg, var(--ui-color-border)) !important;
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

.btn-default {
  --btn-bg: transparent;
  --btn-color: inherit;
  --btn-border: 1px solid var(--ui-color-input);
  --btn-hover-bg: var(--ui-color-surface-muted);
  --btn-active-bg: var(--ui-color-border);
  --btn-icon-color: var(--ui-color-secondary);
}

.btn-primary {
  --btn-bg: var(--ui-color-primary);
  --btn-color: var(--ui-color-primary-foreground);
  --btn-border: none;
  --btn-hover-bg: var(--ui-color-primary);
  --btn-active-bg: var(--ui-color-primary);
  --btn-icon-color: var(--ui-color-primary-foreground);
}

.btn-secondary {
  --btn-bg: var(--ui-color-secondary);
  --btn-color: var(--ui-color-secondary-foreground);
  --btn-border: none;
  --btn-hover-bg: var(--ui-color-secondary);
  --btn-active-bg: var(--ui-color-secondary);
  --btn-icon-color: var(--ui-color-secondary-foreground);
}

.btn-danger {
  --btn-bg: var(--ui-color-danger);
  --btn-color: var(--ui-color-danger-foreground);
  --btn-border: none;
  --btn-hover-bg: var(--ui-color-danger);
  --btn-active-bg: var(--ui-color-danger);
  --btn-icon-color: var(--ui-color-danger-foreground);
}

.btn-ghost {
  background-color: transparent !important;
  border: none;
}

.btn-ghost.btn-default {
  --btn-color: inherit;
  --btn-hover-bg: var(--ui-color-surface-muted);
  --btn-active-bg: var(--ui-color-border);
  --btn-icon-color: var(--ui-color-secondary);
}

.btn-ghost.btn-primary {
  --btn-color: var(--ui-color-primary-strong);
  --btn-hover-bg: color-mix(in oklab, var(--ui-color-primary) 10%, transparent);
  --btn-active-bg: color-mix(
    in oklab,
    var(--ui-color-primary) 15%,
    transparent
  );
  --btn-icon-color: var(--ui-color-primary-strong);
}

.btn-ghost.btn-secondary {
  --btn-color: var(--ui-color-secondary);
  --btn-hover-bg: color-mix(
    in oklab,
    var(--ui-color-secondary) 10%,
    transparent
  );
  --btn-active-bg: color-mix(
    in oklab,
    var(--ui-color-secondary) 15%,
    transparent
  );
  --btn-icon-color: var(--ui-color-secondary);
}

.btn-ghost.btn-danger {
  --btn-color: var(--ui-color-danger);
  --btn-hover-bg: color-mix(in oklab, var(--ui-color-danger) 10%, transparent);
  --btn-active-bg: color-mix(in oklab, var(--ui-color-danger) 15%, transparent);
  --btn-icon-color: var(--ui-color-danger);
}

.btn-soft.btn-default {
  --btn-bg: var(--ui-color-surface-muted);
  --btn-color: var(--ui-color-secondary);
  --btn-border: none;
  --btn-hover-bg: var(--ui-color-border);
  --btn-active-bg: var(--ui-color-border-strong);
  --btn-icon-color: var(--ui-color-secondary);
}

.btn-soft.btn-primary {
  --btn-bg: var(--ui-color-primary-soft);
  --btn-color: var(--ui-color-primary-strong);
  --btn-border: none;
  --btn-hover-bg: color-mix(in oklab, var(--ui-color-primary) 15%, transparent);
  --btn-active-bg: color-mix(
    in oklab,
    var(--ui-color-primary) 20%,
    transparent
  );
  --btn-icon-color: var(--ui-color-primary-strong);
}

.btn-soft.btn-secondary {
  --btn-bg: color-mix(in oklab, var(--ui-color-secondary) 10%, transparent);
  --btn-color: var(--ui-color-secondary);
  --btn-border: none;
  --btn-hover-bg: color-mix(
    in oklab,
    var(--ui-color-secondary) 15%,
    transparent
  );
  --btn-active-bg: color-mix(
    in oklab,
    var(--ui-color-secondary) 20%,
    transparent
  );
  --btn-icon-color: var(--ui-color-secondary);
}

.btn-soft.btn-danger {
  --btn-bg: color-mix(in oklab, var(--ui-color-danger) 10%, transparent);
  --btn-color: var(--ui-color-danger);
  --btn-border: none;
  --btn-hover-bg: color-mix(in oklab, var(--ui-color-danger) 15%, transparent);
  --btn-active-bg: color-mix(in oklab, var(--ui-color-danger) 20%, transparent);
  --btn-icon-color: var(--ui-color-danger);
}
</style>
