<script lang="ts" setup>
import MingcuteCheckCircleLine from "~icons/mingcute/check-circle-line";
import MingcuteCheckLine from "~icons/mingcute/check-line";

const props = withDefaults(
  defineProps<{
    disabled?: boolean;
    isActive?: boolean;
    selectionIndicator?: "leading" | "trailing";
  }>(),
  {
    disabled: false,
    isActive: false,
    selectionIndicator: "trailing",
  }
);

const emit = defineEmits<{
  (event: "click", e: MouseEvent): void;
}>();

function handleClick(e: MouseEvent) {
  if (props.disabled) {
    return;
  }
  emit("click", e);
}
</script>
<template>
  <button
    type="button"
    role="menuitem"
    tabindex="-1"
    :disabled="disabled"
    :aria-disabled="disabled"
    :data-state="isActive ? 'on' : 'off'"
    :data-selection-indicator="selectionIndicator"
    :class="[
      { 'cursor-not-allowed opacity-70': disabled },
      { 'hover:bg-surface-hover': !disabled },
      { 'px-3': !$slots.icon },
      { 'px-1.5': !!$slots.icon },
    ]"
    class="dropdown-item group focus-visible:bg-surface-hover focus-visible:ring-ring my-1.5 flex min-h-[var(--ui-control-height-md)] w-full cursor-pointer flex-row items-center gap-3 rounded-sm py-1 text-left transition-colors first:mt-0 last:mb-0 focus-visible:ring-2 focus-visible:outline-hidden focus-visible:ring-inset"
    @click="handleClick"
  >
    <MingcuteCheckLine
      v-if="selectionIndicator === 'leading'"
      aria-hidden="true"
      class="dropdown-item__leading-indicator text-foreground size-4 flex-none"
      :class="{ invisible: !isActive }"
    />

    <div
      v-if="$slots.icon"
      class="bg-surface-muted size-7 flex-none rounded-sm p-1.5 [&>svg]:size-full"
      :class="{
        'group-hover:bg-surface': !disabled,
      }"
    >
      <slot name="icon" />
    </div>

    <div
      class="text-foreground-secondary min-w-0 flex-1 shrink text-sm"
      :class="[
        {
          '!text-foreground !font-medium':
            isActive && selectionIndicator === 'trailing',
        },
        { '!text-foreground': isActive && selectionIndicator === 'leading' },
        { 'group-hover:text-foreground group-hover:font-medium': !disabled },
      ]"
    >
      <slot />
    </div>

    <slot name="suffix" />

    <MingcuteCheckCircleLine
      v-if="isActive && selectionIndicator === 'trailing'"
      class="text-foreground size-4 flex-none"
    />
  </button>
</template>

<style>
.dropdown-item__leading-indicator {
  display: none;
}

:has(> .dropdown-item[data-selection-indicator="leading"][data-state="on"])
  > .dropdown-item[data-selection-indicator="leading"]
  > .dropdown-item__leading-indicator {
  display: block;
}
</style>
