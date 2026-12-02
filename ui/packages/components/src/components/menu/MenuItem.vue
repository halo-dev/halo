<script lang="ts" setup>
import { computed, inject, ref, useSlots, watch } from "vue";
import { IconArrowRight } from "../../icons/icons";
import { useComponentsI18n } from "../../locales";
import { menuContextKey } from "./context";

const props = withDefaults(
  defineProps<{
    id?: string;
    title?: string;
    active?: boolean;
    manualExpand?: boolean;
  }>(),
  {
    id: "",
    title: "",
    active: false,
    manualExpand: false,
  }
);

const emit = defineEmits<{
  (event: "select", id: string): void;
}>();

const slots = useSlots();

const open = ref(false);

const { t } = useComponentsI18n();

const menu = inject(menuContextKey, undefined);

const activeDescendant = computed(() => {
  if (!props.id) {
    return false;
  }
  const prefix = `${props.id}/`;
  return (menu?.openIds.value ?? []).some((id) => id.startsWith(prefix));
});

watch(
  [() => menu?.openIds.value?.includes(props.id) ?? false, activeDescendant],
  ([matched, hasActiveDescendant]) => {
    if (hasActiveDescendant || (matched && !props.manualExpand)) {
      open.value = true;
    }
  },
  { immediate: true }
);

function handleClick() {
  if (!props.manualExpand && !open.value) {
    handleExpand();
  }
  emit("select", props.id);
}

function handleExpand() {
  if (slots.default) {
    open.value = !open.value;
  }
}
</script>

<template>
  <li
    :aria-current="active && !$slots.default ? 'page' : undefined"
    :aria-expanded="$slots.default ? open : undefined"
    :class="{ 'has-submenus': !!$slots.default }"
    class="menu-item group"
    tabindex="0"
    @click.stop="handleClick"
    @keydown.enter.stop.prevent="handleClick"
    @keydown.space.stop.prevent="handleClick"
  >
    <div :class="{ active }" class="menu-item-title">
      <span v-if="$slots.icon" class="menu-icon mr-2.5 self-center">
        <slot name="icon" />
      </span>
      <span
        :title="title || undefined"
        class="menu-title flex-1 self-center truncate"
      >
        {{ title }}
      </span>
      <button
        v-if="$slots.default"
        type="button"
        :aria-expanded="open"
        :aria-label="open ? t('common.collapse') : t('common.expand')"
        :class="{ open }"
        class="menu-icon-collapse inline-flex items-center justify-center self-center leading-none transition-all"
        @click.stop="handleExpand"
        @keydown.stop
      >
        <IconArrowRight aria-hidden="true" />
      </button>
    </div>

    <Transition name="submenus-show">
      <ul v-show="$slots.default && open" class="sub-menu-items">
        <slot />
      </ul>
    </Transition>
  </li>
</template>

<style>
@reference "../../styles/tailwind.css";

.menu-item {
  @apply cursor-pointer outline-hidden;

  &:focus-visible .menu-item-title {
    outline: 2px solid var(--ui-color-primary);
    outline-offset: -2px;
  }
}

.menu-item-title {
  @apply rounded-base relative flex px-2 font-normal transition-all select-none;

  min-height: var(--ui-control-height-md);
  font-size: var(--ui-control-font-size-md);
  line-height: var(--ui-control-line-height-md);

  &:hover,
  &.active {
    @apply bg-gray-100 font-medium;
  }

  &.active::after {
    @apply absolute;
    top: calc(50% - 13px);
    left: -8px;
    width: 3px;
    height: 26px;
    content: "";
    background: var(--ui-color-neutral);
    border-radius: 6px;
  }
}

.menu-icon-collapse {
  @apply cursor-pointer rounded-full p-0.5 group-hover:bg-gray-200;

  &:focus-visible {
    outline: 2px solid var(--ui-color-primary);
    outline-offset: 1px;
  }

  &:active {
    @apply bg-gray-300;
    scale: 0.85;
  }

  &.open {
    @apply bg-gray-200;
    rotate: 90deg;
  }
}

.submenus-show-enter-active,
.submenus-show-leave-active {
  transition: opacity 0.1s ease;
}

.submenus-show-enter-from,
.submenus-show-leave-to {
  opacity: 0;
}

.submenus-show-enter-to,
.submenus-show-leave-from {
  opacity: 1;
}

@media (prefers-reduced-motion: reduce) {
  .submenus-show-enter-active,
  .submenus-show-leave-active {
    transition: none;
  }
}

.sub-menu-items {
  @apply my-1;

  /* Align child labels with the parent label text: px-2 + icon (1.2em) + mr-2.5,
     minus this row's own p-1.5. */
  padding-left: calc(0.5rem + 1.2rem + 0.625rem - 0.375rem);

  .menu-item-title {
    @apply px-1.5;

    min-height: var(--ui-control-height-sm);
    font-size: var(--ui-control-font-size-md);
    line-height: var(--ui-control-line-height-md);
  }
}
</style>
