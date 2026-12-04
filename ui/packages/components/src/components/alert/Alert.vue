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
import type { AlertColor, AlertType } from "./types";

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
    closable?: boolean;
  }>(),
  {
    color: undefined,
    type: undefined,
    title: "",
    description: "",
    closable: true,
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

const classes = computed(() => {
  return [`alert-${resolvedColor.value}`];
});

const handleClose = () => {
  emit("close");
};
</script>

<template>
  <div :class="classes" class="alert-wrapper">
    <div class="alert-icon">
      <slot name="icon">
        <component :is="TypeIcons[resolvedColor]" aria-hidden="true" />
      </slot>
    </div>
    <div class="alert-content">
      <div v-if="title || $slots.title || closable" class="alert-header">
        <div v-if="title || $slots.title" class="alert-title">
          <slot name="title">
            {{ title }}
          </slot>
        </div>
        <div
          v-if="closable"
          :aria-label="t('common.close')"
          class="alert-close"
          role="button"
          tabindex="0"
          @click="handleClose"
          @keydown.enter.prevent="handleClose"
          @keydown.space.prevent="handleClose"
        >
          <IconClose aria-hidden="true" />
        </div>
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
  </div>
</template>

<style scoped>
@reference "../../styles/tailwind.css";

.alert-wrapper {
  @apply rounded-base box-border flex items-start border;
  padding: 8px 12px;
  border-color: var(--alert-border, var(--ui-color-border));
  background: var(--alert-bg, var(--ui-color-surface-muted));
  color: var(--alert-color, var(--ui-color-foreground-secondary));

  .alert-icon {
    @apply mr-2 flex h-5 flex-shrink-0 items-center text-base;
  }

  .alert-content {
    @apply min-w-0 flex-1;
  }

  .alert-header {
    @apply flex items-start gap-2;

    .alert-title {
      @apply flex-1 text-sm leading-5 font-semibold;
    }

    .alert-close {
      @apply text-foreground-subtle rounded-base ml-auto flex h-5 w-5 flex-shrink-0 cursor-pointer items-center justify-center text-sm;

      &:hover {
        @apply text-foreground-secondary transition-colors;
      }
    }
  }

  .alert-description {
    @apply text-sm leading-5;
  }

  .alert-header + .alert-description {
    @apply mt-0.5;
  }

  .alert-actions {
    @apply mt-2 flex flex-wrap gap-2 border-t pt-2;
  }

  &.alert-neutral {
    --alert-border: var(--ui-color-border);
    --alert-bg: var(--ui-color-surface-muted);
    --alert-color: var(--ui-color-foreground-secondary);
  }

  &.alert-primary {
    --alert-border: color-mix(
      in oklab,
      var(--ui-color-primary) 30%,
      var(--ui-color-surface)
    );
    --alert-bg: var(--ui-color-primary-soft);
    --alert-color: var(--ui-color-primary-strong);
  }

  &.alert-success {
    --alert-border: color-mix(
      in oklab,
      var(--ui-color-success) 30%,
      var(--ui-color-surface)
    );
    --alert-bg: var(--ui-color-success-soft);
    --alert-color: var(--ui-color-success-strong);
  }

  &.alert-info {
    --alert-border: color-mix(
      in oklab,
      var(--ui-color-info) 30%,
      var(--ui-color-surface)
    );
    --alert-bg: var(--ui-color-info-soft);
    --alert-color: var(--ui-color-info-strong);
  }

  &.alert-warning {
    --alert-border: color-mix(
      in oklab,
      var(--ui-color-warning) 30%,
      var(--ui-color-surface)
    );
    --alert-bg: var(--ui-color-warning-soft);
    --alert-color: var(--ui-color-warning-strong);
  }

  &.alert-danger {
    --alert-border: color-mix(
      in oklab,
      var(--ui-color-danger) 30%,
      var(--ui-color-surface)
    );
    --alert-bg: var(--ui-color-danger-soft);
    --alert-color: var(--ui-color-danger-strong);
  }
}
</style>
