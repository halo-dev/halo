<script lang="ts" setup>
import {
  computed,
  inject,
  onBeforeUnmount,
  provide,
  ref,
  useId,
  useSlots,
  watch,
} from "vue";
import { IconArrowRight } from "../../icons/icons";
import { useComponentsI18n } from "../../locales";
import VPopover from "../popover/Popover.vue";
import VTooltipComponent from "../tooltip/Tooltip.vue";
import { menuContextKey, menuItemContextKey } from "./context";

const props = withDefaults(
  defineProps<{
    id?: string;
    title?: string;
    active?: boolean;
    manualExpand?: boolean;
    navigable?: boolean;
  }>(),
  {
    id: "",
    title: "",
    active: false,
    manualExpand: false,
    navigable: true,
  }
);

const emit = defineEmits<{
  (event: "select", id: string): void;
}>();

const slots = useSlots();

const open = ref(false);

const userCollapsed = ref(false);

const { t } = useComponentsI18n();

const menu = inject(menuContextKey, undefined);

const parentItem = inject(menuItemContextKey, {
  depth: 0,
  closeCollapsedMenu: ref<(() => void) | undefined>(undefined),
  setChildActive: () => {},
});

const depth = parentItem.depth;

const activeChildKeys = new Set<symbol>();

const hasActiveChild = ref(false);

function setChildActive(key: symbol, active: boolean) {
  if (activeChildKeys.has(key) === active) {
    return;
  }

  if (active) {
    activeChildKeys.add(key);
  } else {
    activeChildKeys.delete(key);
  }

  hasActiveChild.value = activeChildKeys.size > 0;
}

const isCollapsed = computed(
  () => Boolean(menu?.collapsed.value) && depth === 0
);

const collapsedOpen = ref(false);

const openedByHover = ref(false);

const fallbackId = useId();

const itemKey = computed(() => props.id || fallbackId);

const collapsedPopover = ref<InstanceType<typeof VPopover>>();

const itemRef = ref<HTMLElement>();

let hoverOpenTimer: number | undefined;

let hoverCloseTimer: number | undefined;

let collapsedWasOpenAtPointerDown = false;

const fallbackLabel = computed(
  () => props.title.trim().charAt(0).toUpperCase() || "•"
);

const closeCollapsedMenu = computed<(() => void) | undefined>(() =>
  isCollapsed.value && slots.default
    ? closeCollapsedMenuNow
    : parentItem.closeCollapsedMenu.value
);

provide(menuItemContextKey, {
  depth: depth + 1,
  closeCollapsedMenu,
  setChildActive,
});

watch(isCollapsed, () => {
  clearHoverTimers();
  collapsedOpen.value = false;
});

watch(collapsedOpen, (isOpen) => {
  if (isOpen) {
    return;
  }

  openedByHover.value = false;

  if (menu?.activeCollapsedMenu.value === itemKey.value) {
    menu.activeCollapsedMenu.value = undefined;
  }
});

watch(
  () => menu?.activeCollapsedMenu.value,
  (activeId) => {
    if (activeId !== itemKey.value) {
      collapsedOpen.value = false;
    }
  }
);

const childActiveKey = Symbol();

onBeforeUnmount(() => {
  clearHoverTimers();
  parentItem.setChildActive(childActiveKey, false);
});

const pathActiveDescendant = computed(() => {
  if (!props.id) {
    return false;
  }
  const prefix = `${props.id}/`;
  return (menu?.openIds.value ?? []).some((id) => id.startsWith(prefix));
});

const activeDescendant = computed(
  () => hasActiveChild.value || pathActiveDescendant.value
);

watch(
  () => props.active || activeDescendant.value,
  (active) => {
    parentItem.setChildActive(childActiveKey, active);
  },
  { immediate: true }
);

const autoExpanded = computed(
  () =>
    activeDescendant.value ||
    ((menu?.openIds.value?.includes(props.id) ?? false) && !props.manualExpand)
);

const isDirectActive = computed(() => props.active && !activeDescendant.value);

watch(
  [() => menu?.openIds.value?.includes(props.id) ?? false, activeDescendant],
  ([, hasActiveDescendant]) => {
    if (!autoExpanded.value) {
      userCollapsed.value = false;
      return;
    }

    if (hasActiveDescendant) {
      userCollapsed.value = false;
    }

    if (!userCollapsed.value) {
      open.value = true;
    }
  },
  { immediate: true }
);

function setOpen(nextOpen: boolean) {
  if (!slots.default) {
    return;
  }

  open.value = nextOpen;
  userCollapsed.value = !nextOpen && autoExpanded.value;
}

function handleClick() {
  if (isCollapsed.value && slots.default) {
    if (collapsedWasOpenAtPointerDown) {
      closeCollapsedMenuNow();
    } else {
      openCollapsedMenu();
    }

    collapsedWasOpenAtPointerDown = false;

    if (!props.navigable) {
      return;
    }
  } else if (!props.navigable && slots.default) {
    handleExpand();
    return;
  } else if (isDirectActive.value && slots.default) {
    handleExpand();
    return;
  }

  if (!props.manualExpand && !open.value) {
    setOpen(true);
  }
  emit("select", props.id);

  if (depth > 0 && !slots.default) {
    parentItem.closeCollapsedMenu.value?.();
  }
}

function handleExpand() {
  setOpen(!open.value);
}

function handleArrowRight(event: KeyboardEvent) {
  if (!slots.default) {
    return;
  }

  if (isCollapsed.value) {
    if (!collapsedOpen.value) {
      event.preventDefault();
      openCollapsedMenu();
    }
    return;
  }

  if (!open.value) {
    event.preventDefault();
    setOpen(true);
  }
}

function handleArrowLeft(event: KeyboardEvent) {
  if (!slots.default) {
    return;
  }

  if (isCollapsed.value) {
    if (collapsedOpen.value) {
      event.preventDefault();
      closeCollapsedMenuNow();
    }
    return;
  }

  if (open.value) {
    event.preventDefault();
    setOpen(false);
  }
}

function clearHoverTimers() {
  if (hoverOpenTimer !== undefined) {
    window.clearTimeout(hoverOpenTimer);
    hoverOpenTimer = undefined;
  }

  if (hoverCloseTimer !== undefined) {
    window.clearTimeout(hoverCloseTimer);
    hoverCloseTimer = undefined;
  }
}

function openCollapsedMenu(byHover = false) {
  if (!isCollapsed.value || !slots.default) {
    return;
  }

  clearHoverTimers();
  openedByHover.value = byHover;
  collapsedOpen.value = true;

  if (menu) {
    menu.activeCollapsedMenu.value = itemKey.value;
  }
}

function closeCollapsedMenuNow() {
  clearHoverTimers();
  collapsedOpen.value = false;
}

function scheduleCloseCollapsedMenu() {
  if (!isCollapsed.value || !slots.default) {
    return;
  }

  if (hoverCloseTimer !== undefined) {
    window.clearTimeout(hoverCloseTimer);
  }

  hoverCloseTimer = window.setTimeout(() => {
    hoverCloseTimer = undefined;
    closeCollapsedMenuNow();
  }, 150);
}

function handleMouseEnter() {
  if (!isCollapsed.value || !slots.default) {
    return;
  }

  if (hoverCloseTimer !== undefined) {
    window.clearTimeout(hoverCloseTimer);
    hoverCloseTimer = undefined;
  }

  if (collapsedOpen.value) {
    return;
  }

  hoverOpenTimer = window.setTimeout(() => {
    hoverOpenTimer = undefined;
    openCollapsedMenu(true);
  }, 80);
}

function handleMouseLeave() {
  if (!isCollapsed.value || !slots.default) {
    return;
  }

  if (hoverOpenTimer !== undefined) {
    window.clearTimeout(hoverOpenTimer);
    hoverOpenTimer = undefined;
  }

  scheduleCloseCollapsedMenu();
}

function handleOpenAutoFocus(event: Event) {
  if (openedByHover.value) {
    event.preventDefault();
  }
}

function handleCloseAutoFocus(event: Event) {
  const activeElement = document.activeElement;

  if (!activeElement?.closest(".menu-collapsed-popover")) {
    return;
  }

  event.preventDefault();
  itemRef.value?.focus();
}

function handlePointerDown() {
  if (!isCollapsed.value || !slots.default) {
    return;
  }

  collapsedWasOpenAtPointerDown = collapsedOpen.value;
}
</script>

<template>
  <li
    ref="itemRef"
    :aria-current="active && !$slots.default ? 'page' : undefined"
    :aria-expanded="
      $slots.default ? (isCollapsed ? collapsedOpen : open) : undefined
    "
    :aria-haspopup="isCollapsed && $slots.default ? 'dialog' : undefined"
    :aria-label="isCollapsed ? title || undefined : undefined"
    :class="{
      'has-submenus': !!$slots.default,
      'menu-item--collapsed': isCollapsed,
    }"
    class="menu-item group"
    tabindex="0"
    @click.stop="handleClick"
    @mouseenter="handleMouseEnter"
    @mouseleave="handleMouseLeave"
    @pointerdown.capture="handlePointerDown"
    @keydown.enter.stop.prevent="handleClick"
    @keydown.space.stop.prevent="handleClick"
    @keydown.right.stop="handleArrowRight"
    @keydown.left.stop="handleArrowLeft"
  >
    <VPopover
      v-if="isCollapsed && $slots.default"
      ref="collapsedPopover"
      v-model:open="collapsedOpen"
      :arrow="false"
      :offset="8"
      content-class="menu-collapsed-popover !p-0"
      placement="right-start"
      @open-auto-focus="handleOpenAutoFocus"
      @close-auto-focus="handleCloseAutoFocus"
    >
      <div
        :class="{ active }"
        class="menu-item-title menu-item-title--collapsed"
      >
        <span v-if="$slots.icon" class="menu-icon self-center">
          <slot name="icon" />
        </span>
        <span v-else class="menu-fallback-icon" aria-hidden="true">
          {{ fallbackLabel }}
        </span>
      </div>
      <template #content>
        <div
          class="menu-collapsed-popover__inner"
          @mouseenter="clearHoverTimers"
          @mouseleave="scheduleCloseCollapsedMenu"
        >
          <div class="menu-collapsed-popover__title">{{ title }}</div>
          <ul class="menu-collapsed-submenu">
            <slot />
          </ul>
        </div>
      </template>
    </VPopover>

    <VTooltipComponent
      v-else-if="isCollapsed"
      :disabled="!title"
      :distance="8"
      placement="right"
    >
      <div
        :class="{ active }"
        class="menu-item-title menu-item-title--collapsed"
      >
        <span v-if="$slots.icon" class="menu-icon self-center">
          <slot name="icon" />
        </span>
        <span v-else class="menu-fallback-icon" aria-hidden="true">
          {{ fallbackLabel }}
        </span>
      </div>
      <template #popper>{{ title }}</template>
    </VTooltipComponent>

    <div v-else :class="{ active }" class="menu-item-title">
      <span v-if="$slots.icon" class="menu-icon self-center">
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

    <Transition v-if="!isCollapsed" name="submenus-show">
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
    outline: 2px solid var(--ui-color-ring);
    outline-offset: -2px;
  }
}

.menu-item-title {
  @apply rounded-base relative flex font-normal transition-all select-none;

  padding-inline: var(--menu-item-padding-x);
  min-height: var(--ui-control-height-md);
  font-size: var(--ui-control-font-size-md);
  line-height: var(--ui-control-line-height-md);

  &:hover {
    @apply bg-surface-hover;
  }

  &.active {
    @apply bg-surface-selected font-medium;
  }

  &.active::after {
    @apply absolute;
    top: calc(50% - 13px);
    left: -8px;
    width: 3px;
    height: 26px;
    content: "";
    background: var(--ui-color-neutral);
    border-radius: var(--ui-radius-md);
  }
}

.menu-item--collapsed .menu-item-title {
  justify-content: center;
  padding-inline: 0;
}

.menu-item--collapsed .menu-icon {
  margin-right: 0;
}

.menu-fallback-icon {
  display: inline-flex;
  width: var(--menu-icon-size);
  height: var(--menu-icon-size);
  align-items: center;
  justify-content: center;
  border-radius: var(--ui-radius-sm);
  background-color: var(--ui-color-surface-muted);
  color: var(--ui-color-foreground-secondary);
  font-size: 0.75rem;
  font-weight: 600;
  line-height: 1;
}

.menu-icon {
  @apply shrink-0 self-center;

  width: var(--menu-icon-size);
  margin-right: var(--menu-icon-gap);
}

.menu-icon-collapse {
  @apply group-hover:bg-surface-hover relative cursor-pointer rounded-full p-0.5;

  &::before {
    content: "";
    position: absolute;
    inset: -0.25rem;
  }

  &:focus-visible {
    outline: 2px solid var(--ui-color-ring);
    outline-offset: 1px;
  }

  &:active {
    @apply bg-surface-pressed;
    scale: 0.85;
  }

  &.open {
    @apply bg-surface-selected;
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

.menu-collapsed-popover {
  width: 13rem;
  max-height: calc(100vh - 2rem);
  overflow-y: auto;
}

.menu-collapsed-popover__inner {
  padding: 0.375rem;
}

.menu-collapsed-popover__title {
  margin-bottom: 0.25rem;
  padding: 0.25rem 0.5rem 0.375rem;
  border-bottom: 1px solid var(--ui-color-border);
  color: var(--ui-color-foreground-muted);
  font-size: 0.75rem;
  font-weight: 500;
}

.menu-collapsed-submenu {
  margin: 0;
  padding: 0;
  list-style: none;

  .menu-item {
    --menu-item-padding-x: 0.5rem;
  }
}
</style>
