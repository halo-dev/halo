<script lang="ts" setup>
import { computed } from "vue";
import Empty from "./Empty.svg";
import type { EmptyLive, EmptyRole, EmptySize } from "./types";

const props = withDefaults(
  defineProps<{
    title?: string;
    message?: string;
    image?: string;
    /**
     * Accessible description of the image. Empty by default because the
     * built-in illustration is decorative.
     */
    imageAlt?: string;
    size?: EmptySize;
    /**
     * Whether the illustration is rendered. Turn it off for compact,
     * text-only empty states such as select dropdowns.
     */
    showImage?: boolean;
    /**
     * ARIA role of the empty state. Defaults to `status` for backwards
     * compatibility. Set to `none` to turn off status announcements.
     */
    role?: EmptyRole | (string & {});
    /**
     * ARIA live politeness. Defaults to `polite` for `status`, `assertive` for
     * `alert`, and `off` for `none`. Set to `off` to disable announcements.
     */
    live?: EmptyLive;
  }>(),
  {
    title: undefined,
    message: undefined,
    image: undefined,
    imageAlt: "",
    size: "md",
    showImage: true,
    role: "status",
    live: undefined,
  }
);

const resolvedLive = computed<EmptyLive>(() => {
  if (props.live !== undefined) {
    return props.live;
  }

  if (props.role === "alert") {
    return "assertive";
  }

  if (props.role === "none") {
    return "off";
  }

  return "polite";
});
</script>
<template>
  <div
    class="empty-wrapper"
    :class="`empty-size-${size}`"
    :role="role"
    :aria-live="resolvedLive"
  >
    <div v-if="showImage" class="empty-image">
      <slot name="image">
        <img :src="image || Empty" :alt="imageAlt" />
      </slot>
    </div>
    <div v-if="title || $slots.title" class="empty-title">
      <slot name="title">
        {{ title }}
      </slot>
    </div>
    <div v-if="message || $slots.message" class="empty-message">
      <slot name="message">
        {{ message }}
      </slot>
    </div>
    <div v-if="$slots.actions" class="empty-actions">
      <slot name="actions"></slot>
    </div>
  </div>
</template>
<style>
@reference "../../styles/tailwind.css";

.empty-wrapper {
  --v-empty-image-size: 112px;
  --v-empty-spacing-y: 40px;
  --v-empty-padding-x: 40px;

  @apply flex flex-col items-center justify-center;

  margin-block: var(--v-empty-spacing-y);
  padding-inline: var(--v-empty-padding-x);

  &.empty-size-sm {
    --v-empty-image-size: 56px;
    --v-empty-spacing-y: 16px;
    --v-empty-padding-x: 16px;
  }

  .empty-image {
    @apply flex items-center justify-center;

    width: var(--v-empty-image-size);
    height: var(--v-empty-image-size);

    img {
      @apply block max-h-full max-w-full object-contain;
    }
  }

  .empty-title {
    @apply text-foreground text-center text-sm font-medium;

    &:not(:first-child) {
      @apply mt-3;
    }
  }

  .empty-message {
    @apply text-foreground-muted mt-1.5 text-center text-xs;

    &:first-child {
      @apply mt-0;
    }
  }

  .empty-actions {
    @apply flex flex-row flex-wrap items-center justify-center;

    &:not(:first-child) {
      @apply mt-5;
    }
  }
}
</style>
