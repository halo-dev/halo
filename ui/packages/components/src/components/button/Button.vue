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
  ButtonShape,
  ButtonSize,
  ButtonType,
  ButtonVariant,
} from "./types";

const props = withDefaults(
  defineProps<{
    /** Semantic color of the button. */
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
    type: "default",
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
    `btn-${props.type}`,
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
  min-height: var(--btn-height, theme("spacing.9"));
  padding-left: var(--btn-padding-x, theme("spacing.3"));
  padding-right: var(--btn-padding-x, theme("spacing.3"));
  font-size: var(--btn-font-size, theme("fontSize.sm"));
  font-weight: 500;
  gap: var(--btn-gap, theme("spacing.2"));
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
    height: var(--btn-icon-size, theme("spacing.4"));
    width: var(--btn-icon-size, theme("spacing.4"));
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
  --btn-height: theme("spacing.6");
  --btn-padding-x: theme("spacing.2");
  --btn-font-size: theme("fontSize.xs");
  --btn-icon-size: theme("spacing.3");
  --btn-gap: theme("spacing[1.5]");
}

.btn-sm {
  --btn-height: theme("spacing.8");
  --btn-padding-x: theme("spacing[2.5]");
  --btn-font-size: theme("fontSize.sm");
  --btn-icon-size: theme("spacing.4");
  --btn-gap: theme("spacing[1.5]");
}

.btn-md {
  --btn-height: theme("spacing.9");
  --btn-padding-x: theme("spacing.3");
  --btn-font-size: theme("fontSize.sm");
  --btn-icon-size: theme("spacing.4");
  --btn-gap: theme("spacing.2");
}

.btn-lg {
  --btn-height: theme("spacing.11");
  --btn-padding-x: theme("spacing.4");
  --btn-font-size: theme("fontSize.base");
  --btn-icon-size: 18px;
  --btn-gap: theme("spacing.2");
}

.btn-icon-only {
  width: var(--btn-height, theme("spacing.9"));
  padding-left: 0;
  padding-right: 0;
  gap: 0;
}

.btn-circle {
  width: var(--btn-height, theme("spacing.9"));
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
