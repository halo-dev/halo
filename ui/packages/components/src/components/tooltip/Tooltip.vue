<script lang="ts" setup>
import {
  TooltipArrow,
  TooltipContent,
  TooltipPortal,
  TooltipProvider,
  TooltipRoot,
  TooltipTrigger,
} from "reka-ui";
import { computed, ref, watch } from "vue";
import type {
  TooltipDelayOptions,
  TooltipPlacement,
  TooltipTrigger as TooltipTriggerName,
} from "./types";
import { resolveDelay, resolveTheme, splitPlacement, toNumber } from "./utils";

defineOptions({ name: "VTooltipComponent" });

const props = defineProps<{
  theme?: string;
  placement?: TooltipPlacement;
  /** Distance in pixels between the trigger and the tooltip. */
  distance?: number | string;
  /** Offset along the alignment axis. */
  skidding?: number | string;
  delay?: number | string | Partial<TooltipDelayOptions>;
  /**
   * Accepted for compatibility with floating-vue. Reka tooltips open on
   * hover and focus; click-only overlays should use `VPopover`.
   */
  triggers?: TooltipTriggerName[];
  showTriggers?:
    | TooltipTriggerName[]
    | ((triggers: TooltipTriggerName[]) => TooltipTriggerName[]);
  hideTriggers?:
    | TooltipTriggerName[]
    | ((triggers: TooltipTriggerName[]) => TooltipTriggerName[]);
  popperTriggers?: TooltipTriggerName[];
  /**
   * Accepted for compatibility with floating-vue. Reka keeps the content
   * mounted through its own presence lifecycle.
   */
  autoHide?: boolean | ((event: Event) => boolean);
  handleResize?: boolean;
  instantMove?: boolean;
  eagerMount?: boolean;
  disposeTimeout?: number | null;
  disabled?: boolean;
  shown?: boolean;
  popperClass?: string | string[] | Record<string, boolean>;
  container?: string | HTMLElement;
  boundary?: Element | Element[];
  arrow?: boolean;
  ariaId?: string;
  strategy?: "absolute" | "fixed";
}>();

const emit = defineEmits<{
  (event: "update:shown", value: boolean): void;
  (event: "show"): void;
  (event: "hide"): void;
}>();

const isOpen = ref(props.shown ?? false);

watch(
  () => props.shown,
  (value) => {
    if (value !== undefined) {
      isOpen.value = value;
    }
  }
);

watch(
  () => props.disabled,
  (value) => {
    if (value) {
      isOpen.value = false;
    }
  }
);

watch(isOpen, (value, previous) => {
  if (value === previous) {
    return;
  }

  emit("update:shown", value);
  if (value) {
    emit("show");
  } else {
    emit("hide");
  }
});

function show() {
  isOpen.value = true;
}

function hide() {
  isOpen.value = false;
}

function onOpenChange(value: boolean) {
  isOpen.value = value;
}

defineExpose({ show, hide });

const theme = computed(() => resolveTheme(props.theme));
const placement = computed(() => splitPlacement(props.placement ?? "top"));
const sideOffset = computed(() => toNumber(props.distance, 5));
const alignOffset = computed(() => toNumber(props.skidding, 0));
const showDelay = computed(() => resolveDelay(props.delay, theme.value).show);
const contentClasses = computed(() => [
  "v-popper__popper",
  `v-popper--theme-${theme.value}`,
  props.popperClass,
]);
const disableHoverableContent = computed(() => theme.value !== "dropdown");
const shouldRenderArrow = computed(() => props.arrow !== false);
</script>

<template>
  <TooltipProvider
    :delay-duration="showDelay"
    :skip-delay-duration="0"
    :disable-hoverable-content="disableHoverableContent"
  >
    <TooltipRoot
      :open="isOpen"
      :disabled="disabled"
      @update:open="onOpenChange"
    >
      <TooltipTrigger as-child>
        <slot />
      </TooltipTrigger>
      <TooltipPortal v-if="isOpen" :to="container">
        <TooltipContent
          :side="placement.side"
          :align="placement.align"
          :side-offset="sideOffset"
          :align-offset="alignOffset"
          :collision-boundary="boundary"
          :position-strategy="strategy"
          :class="contentClasses"
        >
          <div :id="ariaId" class="v-popper__inner">
            <slot name="popper" />
          </div>
          <TooltipArrow
            v-if="shouldRenderArrow"
            class="v-popper__arrow-container v-tooltip-arrow"
          />
        </TooltipContent>
      </TooltipPortal>
    </TooltipRoot>
  </TooltipProvider>
</template>
