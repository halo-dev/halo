<script lang="ts" setup>
import type { CSSProperties } from "vue";
import { computed } from "vue";
import { warnDeprecatedProp } from "../../utils/deprecated";
import type { SemanticColor } from "../color";
import { vTooltip } from "../tooltip";
import type { StatusDotColor, StatusDotSize, StatusDotState } from "./types";

const props = withDefaults(
  defineProps<{
    /**
     * Semantic color of the dot. Takes precedence over `state`.
     */
    color?: StatusDotColor;
    /**
     * @deprecated Use `color` instead. Kept for compatibility until 2.31.
     */
    state?: StatusDotState;
    /**
     * Custom CSS color for the dot. Overrides `color` and `state`.
     */
    customColor?: string;
    animate?: boolean;
    text?: string;
    size?: StatusDotSize;
    /**
     * Text used as the accessible name, and as the tooltip content.
     *
     * It is only rendered into the DOM when there is no visible text, to avoid
     * announcing the same thing twice.
     */
    label?: string;
    title?: string;
  }>(),
  {
    color: undefined,
    state: undefined,
    customColor: undefined,
    animate: false,
    text: undefined,
    size: "md",
    label: undefined,
    title: undefined,
  }
);

if (props.state !== undefined) {
  warnDeprecatedProp("VStatusDot", 'the "state" prop', 'Use "color" instead.');
}
if (props.color === "error" || props.state === "error") {
  warnDeprecatedProp(
    "VStatusDot",
    'color="error"',
    'Use color="danger" instead.'
  );
}
if (props.color === "default" || props.state === "default") {
  warnDeprecatedProp(
    "VStatusDot",
    'color="default"',
    'Use color="neutral" instead.'
  );
}

const resolvedColor = computed<SemanticColor>(() => {
  const color = props.color ?? props.state ?? "success";

  if (color === "default") {
    return "neutral";
  }

  if (color === "error") {
    return "danger";
  }

  return color;
});

const classes = computed(() => {
  return [
    props.customColor
      ? "status-dot-custom"
      : `status-dot-${resolvedColor.value}`,
    `status-dot-${props.size}`,
    { "status-dot-animate": props.animate },
  ];
});

const style = computed((): CSSProperties | undefined => {
  if (!props.customColor) {
    return undefined;
  }

  return {
    "--status-dot-color": props.customColor,
  } as CSSProperties;
});
</script>

<template>
  <div
    v-tooltip="label"
    class="status-dot-wrapper"
    :class="classes"
    :style="style"
    :title="title"
  >
    <span class="status-dot-body" aria-hidden="true"></span>
    <span v-if="text || $slots.text" class="status-dot-text">
      <slot name="text">{{ text }}</slot>
    </span>
    <span v-else-if="label" class="status-dot-label">{{ label }}</span>
  </div>
</template>

<style>
@reference "../../styles/tailwind.css";

.status-dot-wrapper {
  --status-dot-color: var(--ui-color-foreground-subtle);

  @apply inline-flex items-center gap-2;

  .status-dot-body {
    @apply relative inline-flex size-2 flex-none items-center justify-center rounded-full;

    background-color: var(--status-dot-color);
  }

  &.status-dot-sm .status-dot-body {
    @apply size-1.5;
  }

  .status-dot-text {
    @apply text-foreground-muted text-xs whitespace-nowrap;
  }

  .status-dot-label {
    position: absolute;
    width: 1px;
    height: 1px;
    padding: 0;
    margin: -1px;
    overflow: hidden;
    clip: rect(0, 0, 0, 0);
    white-space: nowrap;
    border-width: 0;
  }

  &.status-dot-animate .status-dot-body::after {
    content: "";

    @apply absolute inset-0 rounded-full;

    background-color: var(--status-dot-color);
    opacity: 0.75;
    animation: status-dot-ping 1s cubic-bezier(0, 0, 0.2, 1) infinite;
  }

  &.status-dot-neutral {
    --status-dot-color: var(--ui-color-foreground-subtle);
  }

  &.status-dot-primary {
    --status-dot-color: var(--ui-color-primary);
  }

  &.status-dot-success {
    --status-dot-color: var(--ui-color-success);
  }

  &.status-dot-warning {
    --status-dot-color: var(--ui-color-warning);
  }

  &.status-dot-info {
    --status-dot-color: var(--ui-color-info);
  }

  &.status-dot-danger {
    --status-dot-color: var(--ui-color-danger);
  }
}

@keyframes status-dot-ping {
  75%,
  100% {
    transform: scale(2);
    opacity: 0;
  }
}

@media (prefers-reduced-motion: reduce) {
  .status-dot-wrapper.status-dot-animate .status-dot-body::after {
    animation: none;
  }
}
</style>
