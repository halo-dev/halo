<script lang="ts" setup>
import {
  DropdownMenuArrow,
  DropdownMenuContent,
  DropdownMenuPortal,
  DropdownMenuRoot,
  DropdownMenuTrigger,
  type FocusOutsideEvent,
} from "reka-ui";
import { computed, inject, nextTick, provide, ref, watch } from "vue";
import {
  dropdownRootContextKey,
  VDropdownMenuScope,
  type VDropdownRootContext,
} from "./scope";
import VDropdownTriggerTarget from "./trigger";
import type { VDropdownPlacement } from "./types";

defineOptions({ name: "VDropdown", inheritAttrs: false });

const props = withDefaults(
  defineProps<{
    /**
     * Controlled open state, bindable with `v-model:shown`.
     */
    shown?: boolean;
    /**
     * Events that open the menu. Currently `click` is supported; an empty
     * array keeps the menu fully programmatic.
     */
    triggers?: string[];
    /**
     * Accepted for compatibility with floating-vue.
     */
    popperTriggers?: string[];
    /**
     * Whether clicking outside or moving focus outside closes the menu.
     */
    autoHide?: boolean;
    placement?: VDropdownPlacement;
    distance?: number;
    popperClass?: string | string[] | Record<string, boolean>;
    /**
     * Whether to render the arrow pointing at the trigger.
     */
    arrow?: boolean;
    /**
     * Whether to unmount the popper content when the menu closes. Defaults to
     * `true`, matching Reka's default behavior. Set it to `false` when the
     * popper hosts dialogs or other stateful components that must outlive the
     * menu.
     */
    unmountOnHide?: boolean;
    /**
     * @deprecated Use `unmountOnHide` instead. Kept for floating-vue API
     * compatibility.
     *
     * Its dispose timeout only detached the popper DOM node; the component
     * tree always stayed mounted, which consumers rely on to keep dialogs and
     * other stateful components inside the popper alive. Reka has no
     * equivalent DOM detach, so this value does not change behavior.
     */
    disposeTimeout?: number | null;
  }>(),
  {
    shown: undefined,
    triggers: () => ["click"],
    popperTriggers: () => [],
    autoHide: true,
    placement: "bottom",
    distance: 5,
    popperClass: undefined,
    arrow: true,
    unmountOnHide: true,
    disposeTimeout: 150,
  }
);

const emit = defineEmits<{
  (event: "update:shown", value: boolean): void;
  (event: "show"): void;
  (event: "hide"): void;
  (event: "apply-show"): void;
}>();

const parentDropdown = inject<VDropdownRootContext | null>(
  dropdownRootContextKey,
  null
);

const contentInnerRef = ref<HTMLElement | null>(null);

const isOpen = ref(props.shown ?? false);
const hasOpened = ref(isOpen.value);

watch(
  () => props.shown,
  (value) => {
    if (value === undefined || value === isOpen.value) {
      return;
    }

    isOpen.value = value;
  }
);

watch(isOpen, async (value) => {
  if (value) {
    hasOpened.value = true;
    emit("show");
  } else {
    emit("hide");
    return;
  }

  await nextTick();
  await nextTick();

  if (isOpen.value) {
    emit("apply-show");
  }
});

/**
 * Reka mounts content eagerly while `unmountOnHide` is false. Keep the initial
 * mount lazy so closed menus do not render on page load, then delegate the
 * hide lifecycle to Reka, which also unregisters the hidden layer so it no
 * longer intercepts Escape from an enclosing modal.
 */
const rootUnmountOnHide = computed(
  () => props.unmountOnHide || !hasOpened.value
);

const sideAndAlign = computed(() => {
  const [placement, align] = props.placement.split("-");
  const side = placement === "auto" ? "bottom" : placement;

  return {
    side: side as "top" | "right" | "bottom" | "left",
    align: (align ?? "center") as "start" | "center" | "end",
  };
});

/**
 * A non-click trigger such as `hover` still gets click as a fallback. Only an
 * empty trigger list is fully programmatic, matching floating-vue callers that
 * control the menu through `shown`.
 */
const programmaticOnly = computed(() => props.triggers.length === 0);

function onOpenUpdate(value: boolean) {
  if (value === isOpen.value) {
    return;
  }

  isOpen.value = value;
  emit("update:shown", value);
}

function show() {
  onOpenUpdate(true);
}

function hide() {
  onOpenUpdate(false);
}

function notifySelection() {
  hide();
  parentDropdown?.notifySelection();
}

provide(dropdownRootContextKey, { notifySelection });

function onInteractOutside(event: Event) {
  if (!props.autoHide) {
    event.preventDefault();
  }
}

/**
 * Reka returns focus to a menu when the pointer leaves one of its items. A
 * nested dropdown is portaled outside the parent menu content, so the child
 * menu sees that focus move as an outside interaction and closes before the
 * pointer can reach it. Keep the child open while focus lands on a menu
 * content that contains its own trigger.
 */
function onFocusOutside(event: FocusOutsideEvent) {
  const target = event.target;

  if (
    !(target instanceof Element) ||
    !target.matches("[data-reka-menu-content]")
  ) {
    return;
  }

  const menuContent = contentInnerRef.value?.closest(
    "[data-reka-menu-content]"
  );
  const triggerId = menuContent?.getAttribute("aria-labelledby");
  const trigger = triggerId ? document.getElementById(triggerId) : null;

  if (trigger && target.contains(trigger)) {
    event.preventDefault();
  }
}

function onTriggerClick(event: MouseEvent) {
  if (programmaticOnly.value) {
    event.preventDefault();
  }
}

function onTriggerKeydown(event: KeyboardEvent) {
  if (
    programmaticOnly.value &&
    ["Enter", " ", "ArrowDown"].includes(event.key)
  ) {
    event.preventDefault();
  }
}

/**
 * Reka only manages focus for its own menu items. Some consumers, such as the
 * editor toolbar and drag handle, render plain menu items or buttons inside the
 * popper. Keep arrow/Home/End navigation and Enter/Space activation working
 * for those elements as well.
 */
function onContentKeydown(event: KeyboardEvent) {
  if (event.key === "Escape" && !event.defaultPrevented) {
    event.stopPropagation();
    hide();
    return;
  }

  const navigationKeys = ["ArrowDown", "ArrowUp", "Home", "End"];
  const activationKeys = ["Enter", " "];

  if (![...navigationKeys, ...activationKeys].includes(event.key)) {
    return;
  }

  const content = event.currentTarget as HTMLElement | null;
  const active = document.activeElement as HTMLElement | null;

  if (!content || active?.closest("[data-reka-collection-item]")) {
    return;
  }

  if (activationKeys.includes(event.key)) {
    const target = (event.target as Element | null)?.closest<HTMLElement>(
      'button, [role="menuitem"], [role="menuitemradio"], [role="button"]'
    );

    if (
      !target ||
      target === content ||
      !content.contains(target) ||
      target.matches(":disabled") ||
      target.getAttribute("aria-disabled") === "true"
    ) {
      return;
    }

    event.preventDefault();
    event.stopPropagation();
    target.click();
    return;
  }

  const menuItems = Array.from(
    content.querySelectorAll<HTMLElement>(
      '[role="menuitem"]:not([aria-disabled="true"]):not([disabled]), [role="menuitemradio"]:not([aria-disabled="true"]):not([disabled])'
    )
  );
  const nativeButtons = Array.from(
    content.querySelectorAll<HTMLElement>(
      'button:not([aria-disabled="true"]):not([disabled])'
    )
  ).filter(
    (element) =>
      !element.closest("[data-reka-collection-item]") &&
      !element.closest(
        '[role="group"], [role="radiogroup"], [role="toolbar"], [role="tablist"]'
      )
  );
  const items = [...new Set([...menuItems, ...nativeButtons])];

  if (!items.length) {
    return;
  }

  const currentIndex = active ? items.indexOf(active) : -1;
  let target: HTMLElement | undefined;

  if (event.key === "Home") {
    target = items[0];
  } else if (event.key === "End") {
    target = items.at(-1);
  } else if (event.key === "ArrowDown") {
    target =
      currentIndex < 0 ? items[0] : items[(currentIndex + 1) % items.length];
  } else {
    target =
      currentIndex < 0
        ? items.at(-1)
        : items[(currentIndex - 1 + items.length) % items.length];
  }

  if (!target) {
    return;
  }

  event.preventDefault();
  target.focus();
}

defineExpose({
  show,
  hide,
});
</script>

<template>
  <!-- A single root element keeps directives such as v-permission working. -->
  <div class="v-dropdown-root">
    <!--
      The menu is non-modal to match the previous floating-vue dropdowns:
      clicking outside closes it, while `auto-hide="false"` can prevent that.
      Reka handles nested dismissable layers and restores focus when a kept
      menu is closed.
    -->
    <DropdownMenuRoot
      :open="isOpen"
      :modal="false"
      :unmount-on-hide="rootUnmountOnHide"
      @update:open="onOpenUpdate"
    >
      <DropdownMenuTrigger
        v-bind="$attrs"
        as-child
        as="div"
        @click.capture="onTriggerClick"
        @keydown.capture="onTriggerKeydown"
      >
        <VDropdownTriggerTarget>
          <slot :shown="isOpen" :show="show" :hide="hide" />
        </VDropdownTriggerTarget>
      </DropdownMenuTrigger>
      <DropdownMenuPortal>
        <DropdownMenuContent
          :class="['v-dropdown-content', 'v-popper__popper', popperClass]"
          :side="sideAndAlign.side"
          :align="sideAndAlign.align"
          :side-offset="distance"
          :loop="true"
          @keydown="onContentKeydown"
          @interact-outside="onInteractOutside"
          @focus-outside="onFocusOutside"
        >
          <VDropdownMenuScope>
            <div
              ref="contentInnerRef"
              class="v-dropdown-content-inner v-popper__inner"
              tabindex="-1"
              @v-dropdown-close="hide"
            >
              <slot name="popper" :shown="isOpen" :hide="hide" />
            </div>
          </VDropdownMenuScope>
          <!-- The SVG is scaled from a 12x6 viewBox, so widen the stroke to keep it at 1px. -->
          <DropdownMenuArrow
            v-if="arrow"
            class="v-dropdown-arrow"
            :stroke-width="1.2"
          />
        </DropdownMenuContent>
      </DropdownMenuPortal>
    </DropdownMenuRoot>
  </div>
</template>
