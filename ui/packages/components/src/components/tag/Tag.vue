<script lang="ts" setup>
import type { CSSProperties } from "vue";
import {
  computed,
  onBeforeUnmount,
  onMounted,
  onUpdated,
  ref,
  watch,
} from "vue";
import { IconClose } from "../../icons/icons";
import { useComponentsI18n } from "../../locales";
import { getContrastColor } from "../../utils/color";
import { warnDeprecatedProp } from "../../utils/deprecated";
import { vTooltip } from "../tooltip";
import type { TagColor, TagSize, TagTheme, TagVariant } from "./types";

type TagStyle = CSSProperties & Record<`--${string}`, string>;

const tagColors = new Set<TagColor>([
  "default",
  "primary",
  "neutral",
  "secondary",
  "danger",
  "success",
  "warning",
  "info",
]);

function isTagColor(value: string): value is TagColor {
  return tagColors.has(value as TagColor);
}

const props = withDefaults(
  defineProps<{
    /**
     * Semantic color, or a custom background color for backward compatibility.
     * Use `customColor` for new custom colors.
     */
    color?: TagColor | (string & {});
    /**
     * @deprecated Use `color` instead. Kept for compatibility until 2.31.
     */
    theme?: TagTheme;
    size?: TagSize;
    variant?: TagVariant;
    /**
     * Show a small status dot before the tag content.
     */
    dot?: boolean;
    rounded?: boolean;
    closable?: boolean;
    disabled?: boolean;
    clickable?: boolean;
    checkable?: boolean;
    checked?: boolean;
    defaultChecked?: boolean;
    maxWidth?: string;
    /**
     * Explicit tooltip content. When omitted, the full label is shown in a
     * tooltip only if it is truncated.
     */
    title?: string;
    /**
     * Custom background color. The foreground color is derived from its
     * WCAG contrast, falling back to the CSS `contrast-color()` function.
     */
    customColor?: string;
    /**
     * @deprecated Use the native `style` attribute or the `color` prop instead.
     */
    styles?: CSSProperties;
  }>(),
  {
    color: undefined,
    theme: undefined,
    size: "md",
    variant: undefined,
    dot: false,
    rounded: false,
    closable: false,
    disabled: false,
    clickable: false,
    checkable: false,
    checked: undefined,
    defaultChecked: false,
    maxWidth: "12rem",
    customColor: undefined,
    title: undefined,
    styles: () => {
      return {};
    },
  }
);

const emit = defineEmits<{
  (event: "close", mouseEvent: MouseEvent): void;
  (event: "click", mouseEvent: MouseEvent): void;
  (event: "update:checked", checked: boolean): void;
  (event: "change", checked: boolean): void;
}>();

if (props.theme !== undefined) {
  warnDeprecatedProp("VTag", 'the "theme" prop', 'Use "color" instead.');
}
if (Object.keys(props.styles).length > 0) {
  warnDeprecatedProp(
    "VTag",
    'the "styles" prop',
    'Use the native "style" attribute instead.'
  );
}
if (props.color === "secondary") {
  warnDeprecatedProp(
    "VTag",
    'color="secondary"',
    'Use color="neutral" instead.'
  );
}
if (props.color === "default") {
  warnDeprecatedProp("VTag", 'color="default"', 'Use color="neutral" instead.');
}

const { t } = useComponentsI18n();

const rootRef = ref<HTMLElement>();
const labelRef = ref<HTMLElement>();

const innerChecked = ref(props.defaultChecked);

const requestedColor = computed<TagColor>(() => {
  if (props.color && isTagColor(props.color)) {
    return props.color;
  }
  return props.theme ?? "neutral";
});

const resolvedColor = computed<TagColor>(() => {
  const color = requestedColor.value;
  return color === "default" || color === "secondary" ? "neutral" : color;
});

const resolvedCustomColor = computed(() => {
  if (props.customColor) {
    return props.customColor;
  }
  if (props.color && !isTagColor(props.color)) {
    return props.color;
  }
  return undefined;
});

const resolvedVariant = computed<TagVariant>(() => {
  if (props.variant) {
    return props.variant;
  }

  if (resolvedCustomColor.value) {
    return "solid";
  }

  return requestedColor.value === "default" ||
    requestedColor.value === "neutral"
    ? "outline"
    : "solid";
});

let warnedInvalidColor = false;

watch(
  () => props.color,
  (color) => {
    if (
      !import.meta.env.DEV ||
      !color ||
      isTagColor(color) ||
      typeof CSS === "undefined" ||
      typeof CSS.supports !== "function" ||
      CSS.supports("color", color)
    ) {
      return;
    }

    if (warnedInvalidColor) {
      return;
    }

    warnedInvalidColor = true;
    console.warn(
      `[VTag] "${color}" is not a semantic color or a valid CSS color. Use customColor for custom colors.`
    );
  },
  { immediate: true }
);

const isChecked = computed(() => {
  return props.checked ?? innerChecked.value;
});
const isInteractive = computed(() => {
  return props.clickable || props.checkable;
});
const usesSplitTrigger = computed(() => {
  return props.closable && isInteractive.value;
});

const classes = computed(() => {
  const hasCustomColor = Boolean(resolvedCustomColor.value);

  return [
    ...(hasCustomColor ? [] : [`tag-${resolvedColor.value}`]),
    `tag-${props.size}`,
    {
      "tag-outline":
        resolvedVariant.value === "outline" && !resolvedCustomColor.value,
      "tag-soft":
        resolvedVariant.value === "soft" && !resolvedCustomColor.value,
      "tag-solid":
        resolvedVariant.value === "solid" && !resolvedCustomColor.value,
      "tag-rounded": props.rounded,
      "tag-interactive": isInteractive.value && !props.disabled,
      "tag-checked": props.checkable && isChecked.value,
      "tag-disabled": props.disabled,
      "tag-custom": hasCustomColor,
    },
  ];
});

const rootStyle = computed<TagStyle>(() => {
  const style: TagStyle = {
    ...(props.styles as TagStyle),
    "--tag-max-width": props.maxWidth,
  };

  if (resolvedCustomColor.value) {
    style["--tag-custom-bg"] = resolvedCustomColor.value;
    const foreground = getContrastColor(resolvedCustomColor.value);
    if (foreground) {
      style["--tag-custom-fg"] = foreground;
    }
  }

  return style;
});

const labelText = ref("");
const isTruncated = ref(false);

let resizeObserver: ResizeObserver | undefined;

function updateTruncation() {
  const label = labelRef.value;
  if (!label) {
    return;
  }

  labelText.value = label.textContent?.trim() ?? "";
  isTruncated.value = label.scrollWidth > label.clientWidth + 1;
}

onMounted(() => {
  updateTruncation();

  if (typeof ResizeObserver === "undefined" || !labelRef.value) {
    return;
  }

  resizeObserver = new ResizeObserver(updateTruncation);
  resizeObserver.observe(labelRef.value);

  if (rootRef.value) {
    resizeObserver.observe(rootRef.value);
  }
});

onUpdated(updateTruncation);

onBeforeUnmount(() => {
  resizeObserver?.disconnect();
});

const tooltipContent = computed(() => {
  if (props.title) {
    return props.title;
  }
  return isTruncated.value ? labelText.value : undefined;
});

function activate(event: MouseEvent) {
  if (props.disabled) {
    event.preventDefault();
    return;
  }

  if (props.checkable) {
    toggleChecked();
  }

  emit("click", event);
}

function toggleChecked() {
  if (props.disabled) {
    return;
  }

  const next = !isChecked.value;

  if (props.checked === undefined) {
    innerChecked.value = next;
  }

  emit("update:checked", next);
  emit("change", next);
}

function handleClose(event: MouseEvent) {
  if (props.disabled) {
    return;
  }

  emit("close", event);
}

function handleKeydown(event: KeyboardEvent) {
  if (!isInteractive.value || props.disabled) {
    return;
  }

  if (event.target !== event.currentTarget) {
    return;
  }

  if (usesSplitTrigger.value && event.currentTarget === rootRef.value) {
    return;
  }

  if (event.key === "Enter" || event.key === " ") {
    event.preventDefault();
    rootRef.value?.click();
  }
}
</script>
<template>
  <div
    ref="rootRef"
    v-tooltip="usesSplitTrigger ? undefined : tooltipContent"
    :aria-disabled="!usesSplitTrigger && disabled ? 'true' : undefined"
    :aria-pressed="!usesSplitTrigger && checkable ? isChecked : undefined"
    :class="classes"
    :role="!usesSplitTrigger && isInteractive ? 'button' : undefined"
    :style="rootStyle"
    :tabindex="!usesSplitTrigger && isInteractive && !disabled ? 0 : undefined"
    class="tag-wrapper"
    @click="activate"
    @keydown="handleKeydown"
  >
    <div
      v-tooltip="usesSplitTrigger ? tooltipContent : undefined"
      :aria-disabled="usesSplitTrigger && disabled ? 'true' : undefined"
      :aria-pressed="usesSplitTrigger && checkable ? isChecked : undefined"
      :class="{ 'tag-trigger': usesSplitTrigger }"
      :role="usesSplitTrigger ? 'button' : undefined"
      :tabindex="usesSplitTrigger && !disabled ? 0 : undefined"
      class="tag-body"
      @keydown="handleKeydown"
    >
      <span v-if="dot" aria-hidden="true" class="tag-dot-indicator" />
      <span
        v-if="$slots.leftIcon"
        aria-hidden="true"
        class="tag-icon tag-left-icon"
      >
        <slot name="leftIcon" />
      </span>
      <span ref="labelRef" class="tag-content tag-label">
        <slot />
      </span>
      <span v-if="$slots.rightIcon" class="tag-icon tag-right-icon">
        <slot name="rightIcon" />
      </span>
    </div>
    <button
      v-if="closable"
      :aria-label="t('common.close')"
      :disabled="disabled"
      class="tag-close"
      type="button"
      @click.stop="handleClose"
    >
      <IconClose aria-hidden="true" />
    </button>
  </div>
</template>
<style>
@reference "../../styles/tailwind.css";

.tag-wrapper {
  box-sizing: border-box;
  display: inline-flex;
  flex: none;
  align-items: center;
  justify-content: center;
  min-block-size: var(--ui-tag-height-md);
  min-inline-size: 0;
  max-inline-size: min(var(--tag-max-width, 12rem), 100%);
  padding-inline: var(--ui-tag-padding-x-md);
  border: 1px solid var(--ui-color-input);
  border-radius: var(--ui-radius);
  background: transparent;
  color: inherit;
  font-size: var(--ui-tag-font-size-md);
  font-weight: 500;
  line-height: var(--ui-tag-line-height-md);
  gap: var(--ui-tag-gap-md);
  text-align: center;
  vertical-align: middle;
  white-space: nowrap;
  user-select: none;
  transition:
    background-color 120ms ease,
    border-color 120ms ease,
    color 120ms ease,
    filter 120ms ease;

  &.tag-xs {
    min-block-size: var(--ui-tag-height-xs);
    padding-inline: var(--ui-tag-padding-x-xs);
    font-size: var(--ui-tag-font-size-xs);
    line-height: var(--ui-tag-line-height-xs);
    gap: var(--ui-tag-gap-xs);

    .tag-icon {
      inline-size: var(--ui-tag-icon-size-xs);
      block-size: var(--ui-tag-icon-size-xs);
    }

    .tag-close {
      inline-size: var(--ui-tag-icon-size-xs);
      block-size: var(--ui-tag-icon-size-xs);
    }
  }

  &.tag-sm {
    min-block-size: var(--ui-tag-height-sm);
    padding-inline: var(--ui-tag-padding-x-sm);
    font-size: var(--ui-tag-font-size-sm);
    line-height: var(--ui-tag-line-height-sm);
    gap: var(--ui-tag-gap-sm);

    .tag-icon {
      inline-size: var(--ui-tag-icon-size-sm);
      block-size: var(--ui-tag-icon-size-sm);
    }

    .tag-close {
      inline-size: var(--ui-tag-icon-size-sm);
      block-size: var(--ui-tag-icon-size-sm);
    }
  }

  &.tag-lg {
    min-block-size: var(--ui-tag-height-lg);
    padding-inline: var(--ui-tag-padding-x-lg);
    font-size: var(--ui-tag-font-size-lg);
    line-height: var(--ui-tag-line-height-lg);
    gap: var(--ui-tag-gap-lg);

    .tag-icon {
      inline-size: var(--ui-tag-icon-size-lg);
      block-size: var(--ui-tag-icon-size-lg);
    }

    .tag-close {
      inline-size: var(--ui-tag-icon-size-lg);
      block-size: var(--ui-tag-icon-size-lg);
    }
  }

  &.tag-xl {
    min-block-size: var(--ui-tag-height-xl);
    padding-inline: var(--ui-tag-padding-x-xl);
    font-size: var(--ui-tag-font-size-xl);
    line-height: var(--ui-tag-line-height-xl);
    gap: var(--ui-tag-gap-xl);

    .tag-icon {
      inline-size: var(--ui-tag-icon-size-xl);
      block-size: var(--ui-tag-icon-size-xl);
    }

    .tag-close {
      inline-size: var(--ui-tag-icon-size-xl);
      block-size: var(--ui-tag-icon-size-xl);
    }
  }

  &.tag-xs,
  &.tag-sm,
  &.tag-md,
  &.tag-lg,
  &.tag-xl {
    .tag-icon {
      svg,
      img {
        inline-size: 100%;
        block-size: 100%;
        object-fit: contain;
      }
    }
  }

  &.tag-rounded {
    border-radius: 9999px;
  }

  .tag-body {
    display: contents;
  }

  .tag-body.tag-trigger {
    display: inline-flex;
    flex: 0 1 auto;
    min-inline-size: 0;
    align-items: center;
    justify-content: center;
    gap: inherit;
  }

  .tag-content {
    min-inline-size: 0;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .tag-dot-indicator {
    display: inline-flex;
    flex: none;
    inline-size: 5px;
    block-size: 5px;
    border-radius: 9999px;
    background: var(--tag-dot-color, currentColor);
  }

  &.tag-xs .tag-dot-indicator {
    inline-size: 4px;
    block-size: 4px;
  }

  &.tag-lg .tag-dot-indicator,
  &.tag-xl .tag-dot-indicator {
    inline-size: 6px;
    block-size: 6px;
  }

  .tag-icon {
    display: inline-flex;
    flex: none;
    align-items: center;
    justify-content: center;
    inline-size: var(--ui-tag-icon-size-md);
    block-size: var(--ui-tag-icon-size-md);
  }

  .tag-close {
    display: inline-flex;
    flex: none;
    align-items: center;
    justify-content: center;
    inline-size: var(--ui-tag-icon-size-md);
    block-size: var(--ui-tag-icon-size-md);
    margin-inline-end: -2px;
    padding: 0;
    border: 0;
    border-radius: var(--ui-radius-xs);
    background: transparent;
    color: inherit;
    cursor: pointer;
    opacity: 0.72;

    &:hover {
      opacity: 1;
      background: color-mix(in srgb, currentColor 14%, transparent);
    }

    &:focus-visible {
      outline: 2px solid currentColor;
      outline-offset: 1px;
    }

    &:disabled {
      cursor: not-allowed;
      opacity: 0.5;
    }

    svg {
      inline-size: 10px;
      block-size: 10px;
    }
  }

  &.tag-neutral {
    --tag-dot-color: var(--ui-color-foreground-muted);

    background: var(--ui-color-neutral);
    border-color: var(--ui-color-neutral);
    color: var(--ui-color-neutral-foreground);
  }

  &.tag-primary {
    --tag-dot-color: var(--ui-color-primary);

    background: var(--ui-color-primary);
    border-color: var(--ui-color-primary);
    color: var(--ui-color-primary-foreground);
  }

  &.tag-danger {
    --tag-dot-color: var(--ui-color-danger);

    background: var(--ui-color-danger);
    border-color: var(--ui-color-danger);
    color: var(--ui-color-danger-foreground);
  }

  &.tag-success {
    --tag-dot-color: var(--ui-color-success);

    background: var(--ui-color-success);
    border-color: var(--ui-color-success);
    color: var(--ui-color-success-foreground);
  }

  &.tag-warning {
    --tag-dot-color: var(--ui-color-warning);

    background: var(--ui-color-warning);
    border-color: var(--ui-color-warning);
    color: var(--ui-color-warning-foreground);
  }

  &.tag-info {
    --tag-dot-color: var(--ui-color-info);

    background: var(--ui-color-info);
    border-color: var(--ui-color-info);
    color: var(--ui-color-info-foreground);
  }

  &.tag-outline {
    background: transparent;
    border-color: var(--tag-outline-border, var(--ui-color-input));
    color: var(--tag-outline-color, inherit);
  }

  &.tag-outline.tag-neutral {
    --tag-outline-border: var(--ui-color-input);
    --tag-outline-color: var(--ui-color-foreground);
  }

  &.tag-outline.tag-primary {
    --tag-outline-border: var(--ui-color-primary);
    --tag-outline-color: oklch(
      from var(--ui-color-primary)
        clamp(
          var(--ui-strong-lightness-min, 0),
          l,
          var(--ui-strong-lightness-max, 0.58)
        )
        c h
    );
  }

  &.tag-outline.tag-danger {
    --tag-outline-border: var(--ui-color-danger);
    --tag-outline-color: oklch(
      from var(--ui-color-danger)
        clamp(
          var(--ui-strong-lightness-min, 0),
          l,
          var(--ui-strong-lightness-max, 0.58)
        )
        c h
    );
  }

  &.tag-outline.tag-success {
    --tag-outline-border: var(--ui-color-success);
    --tag-outline-color: oklch(
      from var(--ui-color-success)
        clamp(
          var(--ui-strong-lightness-min, 0),
          l,
          var(--ui-strong-lightness-max, 0.58)
        )
        c h
    );
  }

  &.tag-outline.tag-warning {
    --tag-outline-border: var(--ui-color-warning);
    --tag-outline-color: oklch(
      from var(--ui-color-warning)
        clamp(
          var(--ui-strong-lightness-min, 0),
          l,
          var(--ui-strong-lightness-max, 0.58)
        )
        c h
    );
  }

  &.tag-outline.tag-info {
    --tag-outline-border: var(--ui-color-info);
    --tag-outline-color: oklch(
      from var(--ui-color-info)
        clamp(
          var(--ui-strong-lightness-min, 0),
          l,
          var(--ui-strong-lightness-max, 0.58)
        )
        c h
    );
  }

  &.tag-soft {
    &.tag-neutral {
      background: var(--ui-color-surface-muted);
      border-color: var(--ui-color-surface-muted);
      color: var(--ui-color-foreground-secondary);
    }

    &.tag-primary {
      background: color-mix(in oklab, var(--ui-color-primary) 12%, transparent);
      border-color: color-mix(
        in oklab,
        var(--ui-color-primary) 12%,
        transparent
      );
      color: oklch(
        from var(--ui-color-primary)
          clamp(
            var(--ui-strong-lightness-min, 0),
            l,
            var(--ui-strong-lightness-max, 0.58)
          )
          c h
      );
    }

    &.tag-danger {
      background: color-mix(in oklab, var(--ui-color-danger) 12%, transparent);
      border-color: color-mix(
        in oklab,
        var(--ui-color-danger) 12%,
        transparent
      );
      color: oklch(
        from var(--ui-color-danger)
          clamp(
            var(--ui-strong-lightness-min, 0),
            l,
            var(--ui-strong-lightness-max, 0.58)
          )
          c h
      );
    }

    &.tag-success {
      background: color-mix(in oklab, var(--ui-color-success) 12%, transparent);
      border-color: color-mix(
        in oklab,
        var(--ui-color-success) 12%,
        transparent
      );
      color: oklch(
        from var(--ui-color-success)
          clamp(
            var(--ui-strong-lightness-min, 0),
            l,
            var(--ui-strong-lightness-max, 0.58)
          )
          c h
      );
    }

    &.tag-warning {
      background: color-mix(in oklab, var(--ui-color-warning) 12%, transparent);
      border-color: color-mix(
        in oklab,
        var(--ui-color-warning) 12%,
        transparent
      );
      color: oklch(
        from var(--ui-color-warning)
          clamp(
            var(--ui-strong-lightness-min, 0),
            l,
            var(--ui-strong-lightness-max, 0.58)
          )
          c h
      );
    }

    &.tag-info {
      background: color-mix(in oklab, var(--ui-color-info) 12%, transparent);
      border-color: color-mix(in oklab, var(--ui-color-info) 12%, transparent);
      color: oklch(
        from var(--ui-color-info)
          clamp(
            var(--ui-strong-lightness-min, 0),
            l,
            var(--ui-strong-lightness-max, 0.58)
          )
          c h
      );
    }
  }

  &.tag-checked {
    &.tag-neutral {
      background: var(--ui-color-neutral);
      border-color: var(--ui-color-neutral);
      color: var(--ui-color-neutral-foreground);
    }

    &.tag-primary {
      background: var(--ui-color-primary);
      border-color: var(--ui-color-primary);
      color: var(--ui-color-primary-foreground);
    }

    &.tag-danger {
      background: var(--ui-color-danger);
      border-color: var(--ui-color-danger);
      color: var(--ui-color-danger-foreground);
    }

    &.tag-success {
      background: var(--ui-color-success);
      border-color: var(--ui-color-success);
      color: var(--ui-color-success-foreground);
    }

    &.tag-warning {
      background: var(--ui-color-warning);
      border-color: var(--ui-color-warning);
      color: var(--ui-color-warning-foreground);
    }

    &.tag-info {
      background: var(--ui-color-info);
      border-color: var(--ui-color-info);
      color: var(--ui-color-info-foreground);
    }
  }

  &.tag-custom {
    --tag-dot-color: currentColor;

    background: var(--tag-custom-bg);
    border-color: var(--tag-custom-bg);
    color: var(--tag-custom-fg, contrast-color(var(--tag-custom-bg)));
  }

  &.tag-custom.tag-checked {
    box-shadow: inset 0 0 0 2px
      color-mix(
        in srgb,
        var(--tag-custom-fg, var(--ui-color-foreground-inverse)) 45%,
        transparent
      );
  }

  &.tag-solid,
  &.tag-checked {
    --tag-dot-color: currentColor;
  }

  &.tag-interactive {
    cursor: pointer;

    &:hover {
      filter: brightness(0.96);
    }

    &.tag-neutral:hover {
      background: var(--ui-color-surface-hover);
      border-color: var(--ui-color-foreground-muted);
      filter: none;
    }

    &.tag-custom:hover {
      filter: brightness(0.94);
    }

    &:focus-visible,
    &:has(> .tag-body.tag-trigger:focus-visible) {
      outline: 2px solid var(--ui-color-ring);
      outline-offset: 2px;
    }

    .tag-body.tag-trigger:focus-visible {
      outline: none;
    }
  }

  &.tag-disabled {
    cursor: not-allowed;
    opacity: 0.5;
  }

  &.tag-disabled:hover {
    filter: none;
  }
}
</style>
