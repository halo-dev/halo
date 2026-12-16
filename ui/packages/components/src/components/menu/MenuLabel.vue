<script lang="ts" setup>
import { computed, inject } from "vue";
import { IconArrowRight } from "../../icons/icons";
import { menuContextKey } from "./context";

withDefaults(
  defineProps<{
    id?: string;
    controls?: string;
    collapsible?: boolean;
    open?: boolean;
  }>(),
  {
    id: undefined,
    controls: undefined,
    collapsible: false,
    open: true,
  }
);

const emit = defineEmits<{
  (event: "toggle"): void;
}>();

const menu = inject(menuContextKey, undefined);
const collapsed = computed(() => menu?.collapsed.value ?? false);
</script>

<template>
  <li
    :class="[
      'menu-label flex flex-col',
      {
        'menu-label--collapsed': collapsed,
        'menu-label--collapsible': collapsible,
      },
    ]"
    :role="collapsed ? 'separator' : undefined"
  >
    <button
      v-if="collapsible && !collapsed"
      :id="id"
      type="button"
      class="menu-label__button"
      :aria-expanded="open"
      :aria-controls="controls"
      @click="emit('toggle')"
    >
      <span class="menu-label__text"><slot /></span>
      <IconArrowRight
        class="menu-label__icon"
        :class="{ open }"
        aria-hidden="true"
      />
    </button>
    <slot v-else-if="!collapsed" />
  </li>
</template>
<style>
@reference "../../styles/tailwind.css";

.menu-label {
  @apply text-foreground-muted text-sm font-normal;
}

.menu-label:not(.menu-label--collapsible) {
  @apply px-2 py-2.5;
}

.menu-label__button {
  @apply rounded-base flex w-full items-center justify-between gap-2 py-2.5 ps-2 pe-[calc(0.5rem+2px)] text-left;

  &:focus-visible {
    outline: 2px solid var(--ui-color-primary);
    outline-offset: -2px;
  }

  &:hover .menu-label__text,
  &:focus-visible .menu-label__text {
    @apply text-foreground;
  }

  &:hover .menu-label__icon,
  &:focus-visible .menu-label__icon {
    opacity: 1;
  }
}

.menu-label__text {
  @apply truncate transition-colors;
}

.menu-label__icon {
  @apply shrink-0 opacity-0 transition-[opacity,rotate];

  width: 1.2em;
  height: 1.2em;

  &.open {
    rotate: 90deg;
  }
}

@media (prefers-reduced-motion: reduce) {
  .menu-label__text,
  .menu-label__icon {
    transition: none;
  }
}

.menu-label--collapsed {
  margin: 0.5rem 0.25rem;
  padding: 0;
  border-top: 1px solid var(--ui-color-border);
}
</style>
