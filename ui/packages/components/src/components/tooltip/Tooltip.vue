<script lang="ts" setup>
import {
  TooltipArrow,
  TooltipContent,
  TooltipPortal,
  TooltipProvider,
  TooltipRoot,
  TooltipTrigger,
} from "reka-ui";
import { computed, onBeforeUnmount, ref, watch } from "vue";
import { warnDeprecatedProp } from "../../utils/deprecated";
import type {
  TooltipDelayOptions,
  TooltipPlacement,
  TooltipTrigger as TooltipTriggerName,
} from "./types";
import { resolveDelay, resolveTheme, splitPlacement, toNumber } from "./utils";

defineOptions({ name: "VTooltipComponent" });

const props = withDefaults(
  defineProps<{
    theme?: string;
    placement?: TooltipPlacement;
    /** Distance in pixels between the trigger and the tooltip. */
    distance?: number | string;
    /** Offset along the alignment axis. */
    skidding?: number | string;
    /**
     * Open delay in milliseconds. `hide` is accepted for floating-vue
     * compatibility; Reka tooltips close immediately when the trigger leaves.
     */
    delay?: number | string | Partial<TooltipDelayOptions>;
    /**
     * Reka tooltips open on hover and keyboard focus. `hover` and `focus` are
     * accepted for floating-vue compatibility, and an empty list keeps the
     * tooltip programmatic. Click, pointer, and touch triggers are not
     * supported and produce a development warning; use `VPopover` for
     * interactive click-triggered overlays, or `v-tooltip` for text-only
     * hints.
     */
    triggers?: TooltipTriggerName[];
    /**
     * @deprecated Reka Tooltip does not support configuring open and close
     * events separately. Use `VPopover` for custom trigger events.
     */
    showTriggers?:
      | TooltipTriggerName[]
      | ((triggers: TooltipTriggerName[]) => TooltipTriggerName[]);
    /**
     * @deprecated Reka Tooltip does not support configuring open and close
     * events separately. Use `VPopover` for custom trigger events.
     */
    hideTriggers?:
      | TooltipTriggerName[]
      | ((triggers: TooltipTriggerName[]) => TooltipTriggerName[]);
    /**
     * @deprecated Reka Tooltip does not support trigger events on the popper
     * content. Use `theme="dropdown"` for hoverable content or `VPopover` for
     * interactive overlays.
     */
    popperTriggers?: TooltipTriggerName[];
    /**
     * Whether pointer interactions outside the tooltip close it. The function
     * form receives the original pointer event. Escape always closes the
     * tooltip for accessibility.
     */
    autoHide?: boolean | ((event: Event) => boolean);
    /**
     * @deprecated Reka UI already updates the tooltip position when the
     * reference or content resizes.
     */
    handleResize?: boolean;
    /**
     * @deprecated Reka tooltips keep their own open delay when moving between
     * triggers.
     */
    instantMove?: boolean;
    /**
     * @deprecated Tooltip content mounts on first open.
     */
    eagerMount?: boolean;
    /**
     * @deprecated Tooltip content unmounts immediately when closed.
     */
    disposeTimeout?: number | null;
    disabled?: boolean;
    shown?: boolean;
    popperClass?: string | string[] | Record<string, boolean>;
    container?: string | HTMLElement;
    boundary?: Element | Element[];
    arrow?: boolean;
    ariaId?: string;
    strategy?: "absolute" | "fixed";
  }>(),
  {
    theme: undefined,
    placement: undefined,
    distance: undefined,
    skidding: undefined,
    delay: undefined,
    triggers: undefined,
    showTriggers: undefined,
    hideTriggers: undefined,
    popperTriggers: undefined,
    autoHide: true,
    handleResize: undefined,
    disposeTimeout: undefined,
    shown: undefined,
    popperClass: undefined,
    container: undefined,
    boundary: undefined,
    arrow: true,
    ariaId: undefined,
    strategy: undefined,
  }
);

if (import.meta.env.DEV) {
  for (const trigger of props.triggers ?? []) {
    if (trigger !== "hover" && trigger !== "focus") {
      warnDeprecatedProp(
        "VTooltipComponent",
        `the "${trigger}" value in "triggers"`,
        "Reka tooltips open on hover and focus; use VPopover for click, pointer, or touch-triggered content, or v-tooltip for text-only hints instead."
      );
    }
  }

  if (props.showTriggers !== undefined) {
    warnDeprecatedProp(
      "VTooltipComponent",
      'the "showTriggers" prop',
      "Use VPopover for custom trigger events instead."
    );
  }

  if (props.hideTriggers !== undefined) {
    warnDeprecatedProp(
      "VTooltipComponent",
      'the "hideTriggers" prop',
      "Use VPopover for custom trigger events instead."
    );
  }

  if (props.popperTriggers?.length) {
    warnDeprecatedProp(
      "VTooltipComponent",
      'the "popperTriggers" prop',
      'Use VPopover for interactive popper content or theme="dropdown" for hoverable content instead.'
    );
  }

  if (props.handleResize !== undefined) {
    warnDeprecatedProp(
      "VTooltipComponent",
      'the "handleResize" prop',
      "Reka UI already updates the tooltip position when the reference or content resizes."
    );
  }

  if (props.instantMove) {
    warnDeprecatedProp(
      "VTooltipComponent",
      'the "instantMove" prop',
      "Reka tooltips keep their own open delay when moving between triggers."
    );
  }

  if (props.eagerMount) {
    warnDeprecatedProp(
      "VTooltipComponent",
      'the "eagerMount" prop',
      "Tooltip content mounts on first open."
    );
  }

  if (props.disposeTimeout !== undefined) {
    warnDeprecatedProp(
      "VTooltipComponent",
      'the "disposeTimeout" prop',
      "Tooltip content unmounts immediately when closed."
    );
  }
}

const emit = defineEmits<{
  (event: "update:shown", value: boolean): void;
  (event: "show"): void;
  (event: "hide"): void;
}>();

const internalOpen = ref(props.shown ?? false);
const isOpen = computed(() => {
  if (props.disabled) {
    return false;
  }

  return props.shown !== undefined ? props.shown : internalOpen.value;
});

watch(
  () => props.shown,
  (value) => {
    if (value !== undefined) {
      internalOpen.value = value;
    }
  }
);

watch(
  () => props.disabled,
  (value) => {
    if (value && props.shown === undefined) {
      internalOpen.value = false;
    }
  }
);

watch(isOpen, (value, previous) => {
  if (value === previous) {
    return;
  }

  if (value) {
    emit("show");
  } else {
    emit("hide");
  }
});

function requestOpen(value: boolean) {
  if (value && props.disabled) {
    return;
  }

  if (props.shown !== undefined) {
    emit("update:shown", value);
    return;
  }

  if (internalOpen.value === value) {
    return;
  }

  internalOpen.value = value;
  emit("update:shown", value);
}

function show() {
  requestOpen(true);
}

function hide() {
  requestOpen(false);
}

let ignoreNextClose = false;
let ignoreNextCloseTimer: ReturnType<typeof setTimeout> | undefined;

function clearIgnoredClose() {
  ignoreNextClose = false;
  if (ignoreNextCloseTimer !== undefined) {
    clearTimeout(ignoreNextCloseTimer);
    ignoreNextCloseTimer = undefined;
  }
}

function ignoreCloseFromOutsidePointerDown() {
  clearIgnoredClose();
  ignoreNextClose = true;

  ignoreNextCloseTimer = setTimeout(clearIgnoredClose, 100);
}

function onOpenChange(value: boolean) {
  if (!value && ignoreNextClose) {
    clearIgnoredClose();
    return;
  }

  requestOpen(value);
}

function onPointerDownOutside(event: Event) {
  const { autoHide } = props;

  if (autoHide === undefined || autoHide === true) {
    return;
  }

  const originalEvent =
    (event as CustomEvent<{ originalEvent?: Event }>).detail?.originalEvent ??
    event;

  if (autoHide === false || !autoHide(originalEvent)) {
    event.preventDefault();
    ignoreCloseFromOutsidePointerDown();
  } else {
    clearIgnoredClose();
  }
}

onBeforeUnmount(clearIgnoredClose);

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
const nativeTriggersEnabled = computed(() => {
  if (props.triggers === undefined) {
    return true;
  }

  return props.triggers.includes("hover") || props.triggers.includes("focus");
});
</script>

<template>
  <TooltipProvider
    :delay-duration="showDelay"
    :skip-delay-duration="0"
    :disable-hoverable-content="disableHoverableContent"
  >
    <TooltipRoot
      :open="isOpen"
      :disabled="disabled || !nativeTriggersEnabled"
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
          @pointer-down-outside="onPointerDownOutside"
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
