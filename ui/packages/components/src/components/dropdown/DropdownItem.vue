<script lang="ts" setup>
import { DropdownMenuItem } from "reka-ui";
import { computed, inject, ref } from "vue";
import { dropdownRootContextKey, useDropdownMenuScope } from "./scope";

const props = withDefaults(
  defineProps<{
    selected?: boolean;
    disabled?: boolean;
    type?: "default" | "danger";
    /**
     * Whether the item represents one option in a set, such as a sort order.
     * This renders `role="menuitemradio"` and exposes `aria-checked`.
     */
    checkable?: boolean;
  }>(),
  {
    selected: false,
    disabled: false,
    type: "default",
    checkable: false,
  }
);

const emit = defineEmits<{
  (event: "click", e: MouseEvent): void;
}>();

defineOptions({ name: "VDropdownItem", inheritAttrs: false });

const inMenu = useDropdownMenuScope();
const dropdown = inject(dropdownRootContextKey, null);
const itemRef = ref<HTMLElement | null>(null);

const itemRole = computed(() => {
  if (!inMenu) {
    return "button";
  }

  return props.checkable ? "menuitemradio" : "menuitem";
});

function isNestedTrigger(element: Element | null) {
  return inMenu && element?.getAttribute("aria-haspopup") === "menu";
}

function onClick(event: MouseEvent) {
  if (props.disabled) {
    return;
  }

  emit("click", event);

  if (inMenu && !isNestedTrigger(event.currentTarget as Element)) {
    dropdown?.notifySelection();
  }
}

function onSelect(event: Event) {
  if (isNestedTrigger(itemRef.value)) {
    event.preventDefault();
  }
}

/**
 * A nested dropdown trigger is both a menu item of the parent menu and the
 * trigger of the child menu. Reka registers handlers for both roles on the
 * same element, so handle Enter/Space once here to avoid toggling the child
 * twice.
 */
function onNestedTriggerKeydown(event: KeyboardEvent) {
  if (!isNestedTrigger(event.currentTarget as Element) || props.disabled) {
    return;
  }

  if (!["Enter", " ", "ArrowRight"].includes(event.key)) {
    return;
  }

  const element = event.currentTarget as HTMLElement | null;

  if (!element) {
    return;
  }

  event.preventDefault();
  event.stopImmediatePropagation();

  if (
    event.key !== "ArrowRight" ||
    element.getAttribute("aria-expanded") !== "true"
  ) {
    element.click();
  }
}
</script>

<template>
  <DropdownMenuItem
    v-if="inMenu"
    v-bind="$attrs"
    as-child
    :disabled="disabled"
    @select="onSelect"
  >
    <div
      ref="itemRef"
      :aria-checked="checkable ? selected : undefined"
      :aria-disabled="disabled ? 'true' : undefined"
      class="dropdown-item-wrapper"
      :class="[
        `dropdown-item-wrapper--${type}`,
        { [`dropdown-item-wrapper--${type}--selected`]: selected },
        { 'dropdown-item-wrapper--disabled': disabled },
      ]"
      :role="itemRole"
      tabindex="-1"
      @click="onClick"
      @keydown.capture="onNestedTriggerKeydown"
    >
      <div class="flex items-center gap-3">
        <slot name="prefix-icon" />

        <slot />
      </div>

      <slot name="suffix-icon"></slot>
    </div>
  </DropdownMenuItem>

  <button
    v-else
    v-bind="$attrs"
    :aria-disabled="disabled ? 'true' : undefined"
    class="dropdown-item-wrapper text-left"
    :class="[
      `dropdown-item-wrapper--${type}`,
      { [`dropdown-item-wrapper--${type}--selected`]: selected },
      { 'dropdown-item-wrapper--disabled': disabled },
    ]"
    :disabled="disabled"
    :role="itemRole"
    :tabindex="disabled ? -1 : 0"
    type="button"
    @click="onClick"
  >
    <div class="flex items-center gap-3">
      <slot name="prefix-icon" />

      <slot />
    </div>

    <slot name="suffix-icon"></slot>
  </button>
</template>

<style>
@reference "../../styles/tailwind.css";

.dropdown-item-wrapper {
  @apply flex w-full min-w-52 cursor-pointer items-center justify-between gap-1 rounded-sm py-0 text-sm transition-colors;

  min-height: var(--ui-control-height-md);
  padding-inline: var(--ui-control-padding-x-md);
  font-size: var(--ui-control-font-size-md);
  line-height: var(--ui-control-line-height-md);

  &:focus-visible {
    @apply ring-ring ring-2 outline-hidden ring-inset;
  }

  &.dropdown-item-wrapper--default {
    @apply text-foreground-secondary hover:bg-surface-muted hover:text-foreground;

    &[data-highlighted] {
      @apply bg-surface-muted text-foreground;
    }

    &.dropdown-item-wrapper--default--selected {
      @apply bg-surface-muted text-foreground;
    }
  }

  &.dropdown-item-wrapper--danger {
    @apply text-danger-strong hover:bg-danger-soft;

    &[data-highlighted] {
      @apply bg-danger-soft;
    }

    &.dropdown-item-wrapper--danger--selected {
      @apply bg-danger-soft;
    }
  }

  &.dropdown-item-wrapper--disabled {
    @apply cursor-not-allowed opacity-70;
  }
}
</style>
