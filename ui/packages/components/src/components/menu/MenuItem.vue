<script lang="ts" setup>
import { inject, ref, useSlots, watch } from "vue";
import { IconArrowRight } from "../../icons/icons";
import { menuContextKey } from "./context";

const props = withDefaults(
  defineProps<{
    id?: string;
    title?: string;
    active?: boolean;
  }>(),
  {
    id: "",
    title: "",
    active: false,
  }
);

const emit = defineEmits<{
  (event: "select", id: string): void;
}>();

const slots = useSlots();

const open = ref(false);

const menu = inject(menuContextKey, undefined);

watch(
  () => menu?.openIds.value?.includes(props.id) ?? false,
  (matched) => {
    if (matched) {
      open.value = true;
    }
  },
  { immediate: true }
);

function handleClick() {
  if (!open.value) {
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
      <span v-if="$slots.icon" class="menu-icon self-center">
        <slot name="icon" />
      </span>
      <span
        :title="title || undefined"
        class="menu-title flex-1 self-center truncate"
      >
        {{ title }}
      </span>
      <span
        v-if="$slots.default"
        :class="{ open }"
        class="menu-icon-collapse self-center transition-all"
        @click.stop="handleExpand"
      >
        <IconArrowRight aria-hidden="true" />
      </span>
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
  --menu-icon-size: calc(var(--ui-control-font-size-md) * 1.2);
  --menu-icon-gap: 0.625rem;
  --menu-item-padding-x: 0.5rem;

  @apply cursor-pointer outline-hidden;

  &:focus-visible .menu-item-title {
    outline: 2px solid var(--ui-color-primary);
    outline-offset: -2px;
  }
}

.menu-item-title {
  @apply rounded-base relative flex font-normal transition-all select-none;

  padding-inline: var(--menu-item-padding-x);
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

.menu-icon {
  @apply shrink-0 self-center;

  width: var(--menu-icon-size);
  margin-right: var(--menu-icon-gap);
}

.menu-icon-collapse {
  @apply rounded-full p-0.5 group-hover:bg-gray-200;

  &.open {
    @apply bg-gray-200;
    transform: rotate(90deg);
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

  /* Align child icons with the parent label text: parent padding + icon + gap,
     minus this row's own padding. */
  padding-left: calc(
    var(--menu-item-padding-x) + var(--menu-icon-size) + var(--menu-icon-gap) -
      0.375rem
  );

  .menu-item {
    --menu-item-padding-x: 0.375rem;
  }

  .menu-item-title {
    min-height: var(--ui-control-height-sm);
    font-size: var(--ui-control-font-size-md);
    line-height: var(--ui-control-line-height-md);
  }
}
</style>
