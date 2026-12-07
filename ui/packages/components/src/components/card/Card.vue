<script lang="ts" setup>
import type { CSSProperties } from "vue";
import { computed } from "vue";

type CardVariant = "outline" | "soft";

const props = withDefaults(
  defineProps<{
    title?: string;
    bodyClass?: string | string[];
    bodyStyle?: CSSProperties;
    flush?: boolean;
    fullHeight?: boolean;
    scrollable?: boolean;
    overflow?: "hidden" | "visible";
    /**
     * Visual surface treatment. `soft` is intended for secondary surfaces
     * nested inside another card or panel.
     */
    variant?: CardVariant;
    hoverable?: boolean;
    /**
     * Overrides the variant's default shadow.
     */
    shadow?: "always" | "hover" | "never";
    as?: string;
  }>(),
  {
    title: undefined,
    bodyClass: undefined,
    bodyStyle: undefined,
    flush: false,
    fullHeight: false,
    scrollable: false,
    overflow: "hidden",
    variant: "outline",
    hoverable: false,
    shadow: undefined,
    as: "div",
  }
);

const resolvedShadow = computed(
  () => props.shadow ?? (props.variant === "soft" ? "never" : "always")
);

const wrapperClasses = computed(() => ({
  "card-full-height": props.fullHeight,
  "card-overflow-visible": props.overflow === "visible",
  "card-soft": props.variant === "soft",
  "card-hoverable": props.hoverable && resolvedShadow.value !== "never",
  "card-soft-hoverable": props.variant === "soft" && props.hoverable,
  [`card-shadow-${resolvedShadow.value}`]: true,
}));

const bodyClasses = computed(() => [
  props.bodyClass,
  {
    "card-body-flush": props.flush,
    "card-body-scrollable": props.scrollable,
  },
]);
</script>

<template>
  <component :is="as" :class="wrapperClasses" class="card-wrapper">
    <div
      v-if="title || $slots.title || $slots.header || $slots.actions"
      class="card-header"
    >
      <slot name="header">
        <h3 v-if="title || $slots.title" class="card-header-title">
          <slot name="title">{{ title }}</slot>
        </h3>
        <div v-if="$slots.actions" class="card-header-actions">
          <slot name="actions" />
        </div>
      </slot>
    </div>
    <div v-if="$slots.toolbar" class="card-toolbar">
      <slot name="toolbar" />
    </div>
    <div :class="bodyClasses" :style="bodyStyle" class="card-body">
      <slot />
    </div>
    <div v-if="$slots.footer" class="card-footer">
      <slot name="footer" />
    </div>
  </component>
</template>
<style>
@reference "../../styles/tailwind.css";

.card-wrapper {
  --v-card-border-color: var(--ui-color-border);
  --v-card-border-color-hover: var(--ui-color-border-strong);
  --v-card-padding-x: 16px;
  --v-card-padding-y: 12px;
  --v-card-toolbar-bg: var(--ui-color-surface-subtle);

  /* `rounded-base` is the same token the flush tab bar uses for its top
     corners, so the card radius and the tab bar radius cannot drift apart. */
  @apply rounded-base bg-surface box-border flex flex-col shadow-xs ring-1 ring-[color:var(--v-card-border-color)];

  &.card-soft {
    --v-card-toolbar-bg: var(--ui-color-surface-muted);
    @apply bg-surface-subtle ring-0;
  }

  /* Only the card's own outer corners are rounded; an interior edge stays
     square. A radius on an interior edge clips the first or last row for no
     visual gain: a selected row's left indicator under a toolbar would get a
     rounded end. */
  > :first-child {
    border-top-left-radius: inherit;
    border-top-right-radius: inherit;
  }

  > :last-child {
    border-bottom-left-radius: inherit;
    border-bottom-right-radius: inherit;
  }

  &.card-shadow-hover {
    @apply shadow-none transition-shadow;

    &:hover {
      @apply shadow-md;
    }
  }

  &.card-shadow-never {
    @apply shadow-none;
  }

  &.card-hoverable {
    transition:
      background-color 0.15s ease,
      box-shadow 0.15s ease;

    &:hover {
      @apply shadow-md;
      --tw-ring-color: var(--v-card-border-color-hover);
    }
  }

  &.card-soft.card-soft-hoverable {
    transition:
      background-color 0.15s ease,
      box-shadow 0.15s ease;

    &:hover {
      @apply bg-surface-hover;
    }
  }

  &.card-full-height {
    height: 100%;

    .card-body {
      flex: 1 1 auto;
      min-height: 0;
    }
  }

  &.card-overflow-visible .card-body {
    overflow: visible;
  }

  /* The toolbar, body and footer clip so full-bleed children (opaque panels,
     tables) cannot paint over the card corners; the clip follows the corner
     radius they inherit. `clip` applies the same clip as `hidden` without
     turning the region into a scroll container. The header does not clip: the
     only full-bleed child used there is a `VTabbar` with the `flush` variant,
     which carries the top corners itself. */
  .card-header {
    @apply flex justify-between;
    border-bottom: 1px solid var(--v-card-border-color);

    .card-header-title {
      @apply text-foreground min-w-0 flex-1 self-center truncate text-base font-medium;
      padding: var(--v-card-padding-y) var(--v-card-padding-x);
    }

    .card-header-actions {
      @apply ml-auto flex flex-none items-center gap-2 self-center;
      padding-right: var(--v-card-padding-x);
    }
  }

  .card-toolbar {
    @apply block w-full px-4 py-3;
    background: var(--v-card-toolbar-bg);
    overflow: clip;
    border-bottom: 1px solid var(--v-card-border-color);
  }

  .card-body {
    overflow: clip;
    padding: var(--v-card-padding-y) var(--v-card-padding-x);

    &.card-body-flush {
      padding: 0;
    }

    &.card-body-scrollable {
      overflow: auto;
    }
  }

  .card-footer {
    overflow: clip;
    padding: var(--v-card-padding-y) var(--v-card-padding-x);
    border-top: 1px solid var(--v-card-border-color);
  }
}
</style>
