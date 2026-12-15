<script setup lang="ts">
import type { Component } from "vue";
import MdiCheck from "~icons/mdi/check";

type ButtonVariant = "toolbar" | "toolbar-label" | "menu" | "segment";

defineProps<{
  label: string;
  icon?: Component;
  disabled?: boolean;
  active?: boolean;
  iconOnly?: boolean;
  hideLabelOnMobile?: boolean;
  variant?: ButtonVariant;
  hasPopup?: boolean;
  expanded?: boolean;
}>();

const variantClasses: Record<ButtonVariant, string> = {
  toolbar: "size-control-md flex-none justify-center p-0",
  "toolbar-label": "h-control-md flex-none justify-center px-2.5 py-0",
  menu: "w-full justify-start px-1.5 py-1 text-left",
  segment:
    "!min-h-[1.875rem] min-w-0 grow shrink basis-0 justify-center rounded-md border border-transparent px-2 py-[0.3125rem] font-medium",
};

const emit = defineEmits<{
  activate: [];
}>();
</script>

<template>
  <button
    type="button"
    class="table-menu-button min-h-control-md disabled:opacity-disabled inline-flex items-center gap-[0.4375rem] rounded-md text-[0.8125rem] leading-[1.125rem] transition-[background-color,color,box-shadow] duration-[150ms,150ms,150ms] focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 disabled:cursor-not-allowed"
    :class="[
      variantClasses[variant ?? 'menu'],
      {
        'table-menu-button-active': active,
        '!basis-auto !px-1': variant === 'segment' && !iconOnly,
        [`table-menu-button-${variant ?? 'menu'}`]: true,
      },
    ]"
    :disabled="disabled"
    :aria-label="label"
    :aria-pressed="active === undefined ? undefined : active"
    :aria-haspopup="hasPopup ? 'true' : undefined"
    :aria-expanded="hasPopup ? expanded : undefined"
    :data-state="active === undefined ? undefined : active ? 'on' : 'off'"
    :data-variant="variant ?? 'menu'"
    :data-icon-only="iconOnly ? 'true' : undefined"
    :title="label"
    @click="emit('activate')"
  >
    <span
      v-if="icon"
      class="table-menu-button-icon-frame inline-flex flex-none items-center justify-center rounded-sm"
      :class="(variant ?? 'menu') === 'menu' ? 'size-7' : 'size-[1.125rem]'"
      aria-hidden="true"
    >
      <component :is="icon" class="size-4 flex-none" />
    </span>
    <span
      class="table-menu-button-label min-w-0 truncate"
      :class="{
        'sr-only': variant === 'toolbar' || iconOnly,
        'max-[480px]:sr-only max-[480px]:m-0 max-[480px]:[clip-path:inset(50%)]':
          hideLabelOnMobile,
      }"
    >
      {{ label }}
    </span>
    <MdiCheck
      v-if="active && variant === 'menu'"
      class="table-menu-button-check ms-auto size-4 flex-none"
      aria-hidden="true"
    />
  </button>
</template>

<style scoped>
.table-menu-button {
  color: var(--ui-color-foreground-secondary);
}

.table-menu-button-segment {
  color: var(--ui-color-foreground-muted);
}

.table-menu-button:hover:not(:disabled) {
  background: var(--ui-color-surface-hover);
  color: var(--ui-color-foreground);
}

.table-menu-button-active {
  background: var(--ui-color-surface-selected);
  color: var(--ui-color-foreground);
}

.table-menu-button-segment:hover:not(:disabled) {
  background: var(--ui-color-surface);
  color: var(--ui-color-foreground);
}

.table-menu-button-segment.table-menu-button-active {
  border-color: var(--ui-color-border);
  background: var(--ui-color-surface-elevated);
  box-shadow:
    var(--ui-shadow-xs),
    0 0 0 1px
      color-mix(in oklab, var(--ui-color-foreground-inverse) 48%, transparent)
      inset;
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

.table-menu-button-menu:hover:not(:disabled) .table-menu-button-icon-frame,
.table-menu-button-menu.table-menu-button-active .table-menu-button-icon-frame {
  background: var(--ui-color-surface-elevated);
}

.table-menu-button:focus-visible {
  outline-color: var(--ui-color-ring);
}

.table-menu-button-menu .table-menu-button-icon-frame {
  background: var(--ui-color-surface-muted);
}

.table-menu-button-check {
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
</style>
