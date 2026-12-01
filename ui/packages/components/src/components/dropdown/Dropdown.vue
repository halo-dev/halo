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
     * Accepted for compatibility with floating-vue. The menu content is
     * unmounted immediately by Reka, so there is no dispose timeout.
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
    disposeTimeout: undefined,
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
      Reka still handles nested dismissable layers and restores focus to the
      trigger when the menu closes.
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
          :class="['v-dropdown-content', 'v-popper__popper', popperClass]"
          aria-hidden="false"
          :side="sideAndAlign.side"
          :align="sideAndAlign.align"
          :side-offset="distance"
          :loop="true"
          @interact-outside="onInteractOutside"
        >
          <VDropdownMenuScope>
            <div
              class="v-dropdown-content-inner v-popper__inner"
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
