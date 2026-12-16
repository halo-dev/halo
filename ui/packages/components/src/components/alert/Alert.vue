<script lang="ts" setup>
import type { FunctionalComponent, Raw, SVGAttributes } from "vue";
import { computed, markRaw } from "vue";
import {
  IconCheckboxCircle,
  IconClose,
  IconCloseCircle,
  IconErrorWarning,
  IconInformation,
} from "../../icons/icons";
import { useComponentsI18n } from "../../locales";
import { warnDeprecatedProp } from "../../utils/deprecated";
import type { SemanticColor } from "../color";
import type {
  AlertColor,
  AlertLive,
  AlertRole,
  AlertType,
  AlertVariant,
} from "./types";

const TypeIcons: Record<
  SemanticColor,
  Raw<FunctionalComponent<SVGAttributes>>
> = {
  primary: markRaw(IconInformation),
  neutral: markRaw(IconInformation),
  danger: markRaw(IconCloseCircle),
  success: markRaw(IconCheckboxCircle),
  warning: markRaw(IconErrorWarning),
  info: markRaw(IconInformation),
};

const props = withDefaults(
  defineProps<{
    /** Semantic color of the alert. Takes precedence over `type`. */
    color?: AlertColor;
    /**
     * @deprecated Use `color` instead. Kept for compatibility until 2.31.
     */
    type?: AlertType;
    title?: string;
    description?: string;
    /** Visual weight of the alert. */
    variant?: AlertVariant;
    closable?: boolean;
    /**
     * ARIA role of the alert. Defaults to `alert` for `danger` and `warning`,
     * and `status` for other colors. Set to `none` to disable the live region.
     */
    role?: AlertRole | (string & {});
    /**
     * ARIA live politeness. Defaults to `assertive` for `alert`, `polite` for
     * `status`, and `off` for `none`. Set to `off` to disable announcements.
     */
    live?: AlertLive;
  }>(),
  {
    color: undefined,
    type: undefined,
    title: "",
    description: "",
    variant: "soft",
    closable: true,
    role: undefined,
    live: undefined,
  }
);

const emit = defineEmits<{
  (event: "close"): void;
}>();

if (props.type !== undefined) {
  warnDeprecatedProp("VAlert", 'the "type" prop', 'Use "color" instead.');
}
if (props.color === "error" || props.type === "error") {
  warnDeprecatedProp("VAlert", 'color="error"', 'Use color="danger" instead.');
}
if (props.color === "default" || props.type === "default") {
  warnDeprecatedProp(
    "VAlert",
    'color="default"',
    'Use color="neutral" instead.'
  );
}

const { t } = useComponentsI18n();

const resolvedColor = computed<SemanticColor>(() => {
  const color = props.color ?? props.type ?? "neutral";

  if (color === "default") {
    return "neutral";
  }

  if (color === "error") {
    return "danger";
  }

  return color;
});

const resolvedRole = computed(() => {
  if (props.role !== undefined) {
    return props.role;
  }

  return resolvedColor.value === "danger" || resolvedColor.value === "warning"
    ? "alert"
    : "status";
});

const resolvedLive = computed<AlertLive>(() => {
  if (props.live !== undefined) {
    return props.live;
  }

  if (resolvedRole.value === "alert") {
    return "assertive";
  }

  if (resolvedRole.value === "none") {
    return "off";
  }

  return "polite";
});

const classes = computed(() => {
  return [`alert-${resolvedColor.value}`, `alert-${props.variant}`];
});

const handleClose = () => {
  emit("close");
};
</script>

<template>
  <div
    :class="classes"
    class="alert-wrapper"
    :role="resolvedRole"
    :aria-live="resolvedLive"
  >
    <div aria-hidden="true" class="alert-icon">
      <slot name="icon">
        <component :is="TypeIcons[resolvedColor]" />
      </slot>
    </div>
    <div class="alert-content">
      <div v-if="title || $slots.title" class="alert-title">
        <slot name="title">
          {{ title }}
        </slot>
      </div>
      <div v-if="description || $slots.description" class="alert-description">
        <slot name="description">
          {{ description }}
        </slot>
      </div>
      <div v-if="$slots.actions" class="alert-actions">
        <slot name="actions" />
      </div>
    </div>
    <button
      v-if="closable"
      :aria-label="t('common.close')"
      class="alert-close"
      type="button"
      @click="handleClose"
    >
      <IconClose aria-hidden="true" />
    </button>
  </div>
</template>

<style scoped>
@reference "../../styles/tailwind.css";

.alert-wrapper {
  --v-alert-accent: var(--ui-color-neutral);
  --v-alert-accent-soft: var(--ui-color-surface-muted);
  --v-alert-accent-strong: oklch(
    from var(--ui-color-neutral)
      clamp(
        var(--ui-strong-lightness-min, 0),
        l,
        var(--ui-strong-lightness-max, 0.58)
      )
      c h
  );
  --v-alert-icon-color: var(--ui-color-foreground-muted);
  --v-alert-border-color: var(--ui-color-border);
  --v-alert-close-color: var(--ui-color-foreground-muted);
  --v-alert-close-hover-bg: var(--ui-color-surface-hover);
  --v-alert-close-hover-color: var(--ui-color-foreground);

  @apply rounded-base box-border flex items-start gap-2.5 px-4 py-3 text-sm;
  background: var(--v-alert-accent-soft);
  color: var(--ui-color-foreground);

  .alert-icon {
    @apply flex h-5 w-4 flex-none items-center justify-center;
    color: var(--v-alert-icon-color);

    svg {
      @apply h-4 w-4;
    }
  }

  .alert-content {
    @apply min-w-0 flex-1;
  }

  .alert-title {
    @apply break-words;
    font-weight: 550;
    letter-spacing: -0.005em;
    color: var(--ui-color-foreground);
  }

  .alert-description {
    @apply mt-0.5 leading-5 break-words;
    color: var(--ui-color-foreground-secondary);
  }

  .alert-actions {
    @apply mt-2.5 flex flex-wrap items-center gap-2;
  }

  .alert-close {
    @apply focus-visible:ring-ring rounded-base -mt-0.5 -mr-1.5 flex h-6 w-6 flex-none cursor-pointer items-center justify-center transition-colors focus-visible:ring-2 focus-visible:outline-hidden;
    color: var(--v-alert-close-color);

    &:hover {
      background: var(--v-alert-close-hover-bg);
      color: var(--v-alert-close-hover-color);
    }

    svg {
      @apply h-3.5 w-3.5;
    }
  }

  &.alert-primary {
    --v-alert-accent: var(--ui-color-primary);
    --v-alert-accent-soft: color-mix(
      in oklab,
      var(--ui-color-primary) 12%,
      transparent
    );
    --v-alert-accent-strong: oklch(
      from var(--ui-color-primary)
        clamp(
          var(--ui-strong-lightness-min, 0),
          l,
          var(--ui-strong-lightness-max, 0.58)
        )
        c h
    );
  }

  &.alert-success {
    --v-alert-accent: var(--ui-color-success);
    --v-alert-accent-soft: color-mix(
      in oklab,
      var(--ui-color-success) 12%,
      transparent
    );
    --v-alert-accent-strong: oklch(
      from var(--ui-color-success)
        clamp(
          var(--ui-strong-lightness-min, 0),
          l,
          var(--ui-strong-lightness-max, 0.58)
        )
        c h
    );
  }

  &.alert-info {
    --v-alert-accent: var(--ui-color-info);
    --v-alert-accent-soft: color-mix(
      in oklab,
      var(--ui-color-info) 12%,
      transparent
    );
    --v-alert-accent-strong: oklch(
      from var(--ui-color-info)
        clamp(
          var(--ui-strong-lightness-min, 0),
          l,
          var(--ui-strong-lightness-max, 0.58)
        )
        c h
    );
  }

  &.alert-warning {
    --v-alert-accent: var(--ui-color-warning);
    --v-alert-accent-soft: color-mix(
      in oklab,
      var(--ui-color-warning) 12%,
      transparent
    );
    --v-alert-accent-strong: oklch(
      from var(--ui-color-warning)
        clamp(
          var(--ui-strong-lightness-min, 0),
          l,
          var(--ui-strong-lightness-max, 0.58)
        )
        c h
    );
  }

  &.alert-danger {
    --v-alert-accent: var(--ui-color-danger);
    --v-alert-accent-soft: color-mix(
      in oklab,
      var(--ui-color-danger) 12%,
      transparent
    );
    --v-alert-accent-strong: oklch(
      from var(--ui-color-danger)
        clamp(
          var(--ui-strong-lightness-min, 0),
          l,
          var(--ui-strong-lightness-max, 0.58)
        )
        c h
    );
  }

  &:not(.alert-neutral) {
    --v-alert-border-color: color-mix(
      in oklab,
      var(--v-alert-accent) 28%,
      var(--ui-color-border)
    );
    --v-alert-icon-color: var(--v-alert-accent-strong);
  }

  &.alert-outline {
    @apply px-3 py-2.5;
    border: 1px solid var(--v-alert-border-color);
    background: var(--ui-color-surface);
  }

  &.alert-neutral.alert-outline {
    background: var(--ui-color-surface-subtle);
  }
}
</style>
