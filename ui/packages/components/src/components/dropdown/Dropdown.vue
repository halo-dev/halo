<script lang="ts" setup>
import {
  DropdownMenuArrow,
  DropdownMenuContent,
  DropdownMenuPortal,
  DropdownMenuRoot,
  DropdownMenuTrigger,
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

const isOpen = ref(props.shown ?? false);

const rootRef = ref<HTMLElement | null>(null);
const contentInnerRef = ref<HTMLElement | null>(null);
const contentMounted = ref(false);

let restoreFocusOnClose = false;

function getTriggerElement() {
  return rootRef.value?.firstElementChild as HTMLElement | null;
}

function getContentElement() {
  return (
    contentInnerRef.value?.closest<HTMLElement>(".v-dropdown-content") ?? null
  );
}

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
 * Reka unmounts the menu as soon as it closes. Keep the content mounted after
 * the first open instead, which is what consumers rely on when a popper hosts
 * a dialog or another component that must outlive the menu.
 */
watch(
  isOpen,
  (value) => {
    if (value) {
      const alreadyMounted = contentMounted.value;

      contentMounted.value = true;

      /**
       * Reka focuses the content when it mounts. A kept-alive content is not
       * remounted, so do it manually to keep keyboard navigation working when
       * the menu is opened again.
       */
      if (alreadyMounted) {
        nextTick(() => {
          if (isOpen.value) {
            contentInnerRef.value?.focus({ preventScroll: true });
          }
        });
      }

      return;
    }

    if (!contentMounted.value) {
      return;
    }

    if (restoreFocusOnClose) {
      restoreFocusOnClose = false;

      nextTick(() => {
        const active = document.activeElement as HTMLElement | null;
        const content = getContentElement();

        if (!active || active === document.body || content?.contains(active)) {
          getTriggerElement()?.focus({ preventScroll: true });
        }
      });
    }

    if (props.unmountOnHide) {
      contentMounted.value = false;
    }
  },
  { immediate: true }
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

  if (!value) {
    const active = document.activeElement as HTMLElement | null;
    const content = getContentElement();

    restoreFocusOnClose = Boolean(active && content?.contains(active));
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
  <div ref="rootRef" class="v-dropdown-root">
    <!--
      The menu is non-modal to match the previous floating-vue dropdowns:
      clicking outside closes it, while `auto-hide="false"` can prevent that.
      Reka still handles nested dismissable layers. Focus is restored manually
      because the content stays mounted after closing.
    -->
    <DropdownMenuRoot :open="isOpen" :modal="false" @update:open="onOpenUpdate">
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
          v-if="contentMounted"
          v-show="isOpen"
          force-mount
          :class="['v-dropdown-content', 'v-popper__popper', popperClass]"
          aria-hidden="false"
          :side="sideAndAlign.side"
          :align="sideAndAlign.align"
          :side-offset="distance"
          :loop="true"
          @keydown="onContentKeydown"
          @interact-outside="onInteractOutside"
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
