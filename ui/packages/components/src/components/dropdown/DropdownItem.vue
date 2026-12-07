<script lang="ts" setup>
import { DropdownMenuItem } from "reka-ui";
import { computed, inject } from "vue";
import {
  dropdownRootContextKey,
  useDropdownMenuScope,
  useDropdownSubTriggerScope,
} from "./scope";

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
const isSubmenuTrigger = useDropdownSubTriggerScope();
const dropdown = inject(dropdownRootContextKey, null);

const itemRole = computed(() => {
  if (!inMenu) {
    return "button";
  }

  return props.checkable && !isSubmenuTrigger ? "menuitemradio" : "menuitem";
});

function onClick(event: MouseEvent) {
  if (props.disabled) {
    return;
  }

  emit("click", event);

  if (inMenu && !isSubmenuTrigger) {
    dropdown?.notifySelection();
  }
}
</script>

<template>
  <DropdownMenuItem
    v-if="inMenu && !isSubmenuTrigger"
    v-bind="$attrs"
    as-child
    :disabled="disabled"
  >
    <div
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
    >
      <div class="flex items-center gap-3">
        <slot name="prefix-icon" />

        <slot />
      </div>

      <slot name="suffix-icon"></slot>
    </div>
  </DropdownMenuItem>

  <div
    v-else-if="inMenu"
    v-bind="$attrs"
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
  >
    <div class="flex items-center gap-3">
      <slot name="prefix-icon" />

      <slot />
    </div>

    <slot name="suffix-icon"></slot>
  </div>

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
    @apply text-foreground-secondary hover:bg-surface-hover hover:text-foreground;

    &[data-highlighted] {
      @apply bg-surface-hover text-foreground;
    }

    &.dropdown-item-wrapper--default--selected {
      @apply bg-surface-selected text-foreground;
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
