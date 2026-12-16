<script lang="ts" setup>
import type { FocusOutsideEvent, PointerDownOutsideEvent } from "reka-ui";
import {
  computed,
  defineComponent,
  h,
  nextTick,
  onBeforeUnmount,
  onBeforeUpdate,
  provide,
  ref,
  Teleport,
  useAttrs,
  useSlots,
  watch,
  type VNode,
} from "vue";
import { useComponentsI18n } from "../../locales";
import { isFloatingPopperTarget } from "../dropdown/utils";
import { modalContextKey } from "./context";
import ModalSurface from "./ModalSurface.vue";

defineOptions({
  inheritAttrs: false,
});

const props = withDefaults(
  defineProps<{
    /**
     * Controlled visibility, usually bound with `v-model:visible`. Omit it to
     * let the modal manage its own visibility.
     */
    visible?: boolean;
    /**
     * Initial visibility when `visible` is omitted. Defaults to `true` for
     * backward compatibility with modals mounted without `visible`.
     */
    defaultVisible?: boolean;
    title?: string;
    ariaLabel?: string;
    width?: number | string;
    height?: number | string;
    fullscreen?: boolean;
    bodyClass?: string[];
    /**
     * Teleport the modal to `body`. Defaults to `false` for backward
     * compatibility; `VDrawer` defaults to `true`.
     */
    mountToBody?: boolean;
    centered?: boolean;
    /**
     * Whether clicking the layer closes the modal. When false, clicking the
     * layer nudges the modal instead. Defaults to `false`; `VDrawer` defaults
     * to `true`.
     */
    layerClosable?: boolean;
    closeOnEsc?: boolean;
    showClose?: boolean;
    closeLabel?: string;
    beforeClose?: () => boolean | Promise<boolean>;
    /**
     * Keep the content mounted after closing. Defaults to `false` for backward
     * compatibility; `VDrawer` defaults to `true`.
     */
    unmountOnHide?: boolean;
  }>(),
  {
    visible: undefined,
    defaultVisible: true,
    title: undefined,
    ariaLabel: undefined,
    width: 500,
    height: undefined,
    fullscreen: false,
    bodyClass: undefined,
    mountToBody: false,
    centered: true,
    layerClosable: false,
    closeOnEsc: true,
    showClose: true,
    closeLabel: undefined,
    beforeClose: undefined,
    unmountOnHide: false,
  }
);

const emit = defineEmits<{
  (event: "update:visible", value: boolean): void;
  (event: "close"): void;
}>();

// Keep the wrapper mounted a little longer than the exit animation so Reka
// Presence can finish its exit animation before the wrapper hides.
const CLOSE_DURATION = 200;
const LAYER_FEEDBACK_DURATION = 300;

const attrs = useAttrs();
const slots = useSlots();
const { t } = useComponentsI18n();

const initialOpen = props.visible ?? props.defaultVisible;
const internalOpen = ref(initialOpen);
const isOpen = computed(() =>
  props.visible !== undefined ? props.visible : internalOpen.value
);
const rootVisible = ref(initialOpen);
const layerFeedback = ref(false);
const slotsVersion = ref(0);

// Slot functions are not reactive, and ModalSurface reads the caller's slots
// through context. Bump this on each parent update to invalidate the
// `hasHeader` / `has*Slot` computeds in ModalSurface.
onBeforeUpdate(() => {
  slotsVersion.value++;
});

let closing = false;
let closeRequested = false;
let unmounted = false;
let notifyUncontrolledClose = false;
let hideTimer: ReturnType<typeof setTimeout> | undefined;
let feedbackTimer: ReturnType<typeof setTimeout> | undefined;

const hasHeader = computed(() => {
  void slotsVersion.value;
  return !!props.title || !!slots.header;
});

const hasVisibleTitle = computed(() => {
  void slotsVersion.value;
  return !!props.title && !slots.header;
});

const showClose = computed(() => props.showClose);
const title = computed(() => props.title);
const unmountOnHide = computed(() => props.unmountOnHide);

const resolvedAriaLabel = computed(() => {
  const ariaLabel = attrs["aria-label"];

  if (typeof ariaLabel === "string" && ariaLabel.trim()) {
    return ariaLabel;
  }

  return props.ariaLabel || props.title || t("modal.label");
});

const closeLabelText = computed(() => {
  return props.closeLabel ?? t("common.close");
});

const wrapperClasses = computed(() => {
  return {
    "modal-wrapper-fullscreen": props.fullscreen,
    "modal-wrapper-centered": props.centered,
  };
});

const contentStyles = computed(() => {
  return {
    maxWidth: toCssSize(props.width),
    height: toCssSize(props.height),
  };
});

const wrapperAttrs = computed(() => {
  return Object.fromEntries(
    Object.entries(attrs).filter(
      ([key]) => !key.startsWith("aria-") && key !== "role"
    )
  );
});

const contentAttrs = computed(() => {
  const result = Object.fromEntries(
    Object.entries(attrs).filter(
      ([key]) => key.startsWith("aria-") || key === "role"
    )
  );

  if (!Object.prototype.hasOwnProperty.call(attrs, "aria-modal")) {
    result["aria-modal"] = "true";
  }

  if (!Object.prototype.hasOwnProperty.call(attrs, "aria-describedby")) {
    result["aria-describedby"] = "";
  }

  return result;
});

watch(
  () => props.visible,
  (visible) => {
    if (visible !== undefined) {
      internalOpen.value = visible;
    }
  }
);

watch(isOpen, (open) => {
  clearHideTimer();

  if (open) {
    rootVisible.value = true;
    notifyUncontrolledClose = false;
    return;
  }

  hideTimer = setTimeout(() => {
    rootVisible.value = false;
    hideTimer = undefined;

    if (!unmounted) {
      if (notifyUncontrolledClose) {
        notifyUncontrolledClose = false;
        emit("update:visible", false);
      }

      emit("close");
    }
  }, CLOSE_DURATION);
});

onBeforeUnmount(() => {
  unmounted = true;
  clearHideTimer();
  clearFeedbackTimer();
});

defineExpose({
  close,
});

function toCssSize(value: number | string | undefined) {
  if (value === undefined || value === "") {
    return undefined;
  }

  return typeof value === "number" ? `${value}px` : value;
}

function clearHideTimer() {
  if (hideTimer !== undefined) {
    clearTimeout(hideTimer);
    hideTimer = undefined;
  }
}

function clearFeedbackTimer() {
  if (feedbackTimer !== undefined) {
    clearTimeout(feedbackTimer);
    feedbackTimer = undefined;
  }
}

async function requestClose() {
  if (closing || !isOpen.value) {
    return;
  }

  closing = true;

  try {
    if (props.beforeClose) {
      const allowed = await props.beforeClose();

      if (!allowed || !isOpen.value) {
        return;
      }
    }

    if (props.visible !== undefined) {
      if (closeRequested) {
        return;
      }

      closeRequested = true;
      emit("update:visible", false);
      void nextTick(() => {
        closeRequested = false;
      });
      return;
    }

    notifyUncontrolledClose = true;
    internalOpen.value = false;
  } catch (error) {
    console.error("Failed to execute beforeClose: ", error);
  } finally {
    closing = false;
  }
}

function close() {
  void requestClose();
}

function handleOpenChange(open: boolean) {
  if (open) {
    if (props.visible === undefined) {
      internalOpen.value = true;
    }
    return;
  }

  void requestClose();
}

function handleEscapeKeyDown(event: KeyboardEvent) {
  if (event.defaultPrevented) {
    return;
  }

  event.preventDefault();

  if (props.closeOnEsc) {
    void requestClose();
  }
}

function handleOpenAutoFocus(event: Event) {
  // Reka focuses the first tabbable element by default, which is usually a
  // header action button. Focus the dialog itself to avoid triggering that
  // button's focus styles and tooltip as soon as the dialog opens.
  event.preventDefault();

  const container = event.target;

  if (container instanceof HTMLElement) {
    container.focus({ preventScroll: true });
  }
}

function handlePointerDownOutside(event: PointerDownOutsideEvent) {
  const originalEvent = event.detail.originalEvent;

  event.preventDefault();

  if (isFloatingPopperTarget(originalEvent.target)) {
    return;
  }

  if (originalEvent.button !== 0 || originalEvent.ctrlKey) {
    return;
  }

  if (!props.layerClosable) {
    triggerLayerFeedback();
    return;
  }

  void requestClose();
}

function handleFocusOutside(event: FocusOutsideEvent) {
  if (isFloatingPopperTarget(event.detail.originalEvent.target)) {
    event.preventDefault();
  }
}

function triggerLayerFeedback() {
  clearFeedbackTimer();
  layerFeedback.value = true;

  feedbackTimer = setTimeout(() => {
    layerFeedback.value = false;
    feedbackTimer = undefined;
  }, LAYER_FEEDBACK_DURATION);
}

const modalBodyClasses = computed(() => [
  "modal-body-content",
  ...(props.bodyClass ?? []),
]);

provide(modalContextKey, {
  open: isOpen,
  rootVisible,
  layerFeedback,
  slotsVersion,
  unmountOnHide,
  showClose,
  title,
  hasHeader,
  hasVisibleTitle,
  resolvedAriaLabel,
  closeLabelText,
  wrapperClasses,
  wrapperAttrs,
  contentStyles,
  contentAttrs,
  bodyClasses: modalBodyClasses,
  slots,
  handleOpenChange,
  handleEscapeKeyDown,
  handleOpenAutoFocus,
  handlePointerDownOutside,
  handleFocusOutside,
  requestClose,
});

// Keep the Teleport vnode stable across open/close updates. Reka UI 2.10+
// reads DialogContent's forwarded `currentElement` during unmount, which
// subscribes the render effect currently patching. Vue Test Utils stubs
// Teleport by remounting its children on every parent render, so that read
// feeds back into a recursive update. Caching the vnode keeps the shell
// stable while ModalSurface updates from context.
//
// Invariant: ModalSurface must stay prop-less. If it ever gains props, this
// cache has to be recreated when they change, otherwise updates are dropped.
const ModalPortal = defineComponent({
  name: "ModalPortal",
  props: {
    mountToBody: {
      type: Boolean,
      default: false,
    },
  },
  setup(props) {
    let portalVNode: VNode | undefined;
    let portalDisabled: boolean | undefined;

    return () => {
      const disabled = !props.mountToBody;

      if (!portalVNode || disabled !== portalDisabled) {
        portalDisabled = disabled;
        portalVNode = h(Teleport, { to: "body", disabled }, [h(ModalSurface)]);
      }

      return portalVNode;
    };
  },
});
</script>

<template>
  <ModalPortal :mount-to-body="mountToBody" />
</template>

<style>
@reference "../../styles/tailwind.css";

@keyframes modal-layer-in {
  from {
    opacity: 0;
  }

  to {
    opacity: 1;
  }
}

@keyframes modal-layer-out {
  from {
    opacity: 1;
  }

  to {
    opacity: 0;
  }
}

@keyframes modal-content-in {
  from {
    opacity: 0;
    transform: translateY(1rem);
  }

  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@keyframes modal-content-in-sm {
  from {
    opacity: 0;
    transform: translateY(0.5rem) scale(0.96);
  }

  to {
    opacity: 1;
    transform: translateY(0) scale(1);
  }
}

@keyframes modal-content-out {
  from {
    opacity: 1;
    transform: translateY(0) scale(1);
  }

  to {
    opacity: 0;
    transform: translateY(1rem);
  }
}

@keyframes modal-content-out-sm {
  from {
    opacity: 1;
    transform: translateY(0) scale(1);
  }

  to {
    opacity: 0;
    transform: translateY(0) scale(0.96);
  }
}

.modal-wrapper {
  @apply fixed top-0 left-0 flex h-full w-full flex-row items-start justify-center py-10;
  margin: 0 !important;
  z-index: 2000;

  .modal-layer {
    @apply bg-overlay absolute top-0 left-0 h-full w-full flex-none;

    &[data-state="open"] {
      animation: modal-layer-in 240ms ease-out;
    }

    &[data-state="closed"] {
      animation: modal-layer-out 180ms ease-in forwards;
    }
  }

  .modal-content {
    @apply rounded-base bg-surface-elevated relative flex flex-col items-stretch shadow-xl outline-hidden;
    width: calc(100vw - 20px);
    max-height: calc(100vh - 5rem);
    transition: scale 300ms ease;

    &[data-state="open"] {
      animation: modal-content-in 280ms cubic-bezier(0.32, 0.72, 0, 1);
    }

    &[data-state="closed"] {
      animation: modal-content-out 180ms cubic-bezier(0.4, 0, 1, 1) forwards;
    }

    &.modal-focus {
      @apply scale-[1.02] duration-300;
    }

    .modal-header {
      @apply flex items-center justify-between border-b;
      padding: 10px 16px;

      .modal-header-title {
        @apply truncate text-base font-medium;
      }

      .modal-header-actions {
        @apply flex flex-row items-center gap-2;
      }
    }

    .modal-body {
      @apply flex min-h-0 flex-col overflow-hidden;
      flex: 1 1 auto;
      word-wrap: break-word;

      > .v-scroll-area__viewport {
        flex: 1 1 auto;
        min-height: 0;
      }
    }

    .modal-body-content {
      min-height: 100%;
      padding: 12px 16px;
    }

    .modal-footer {
      @apply border-t;
      padding: 12px 16px;
    }
  }

  &.modal-wrapper-centered {
    @apply items-center py-0;

    .modal-content {
      max-height: calc(100vh - 20px) !important;
    }
  }

  &.modal-wrapper-fullscreen {
    @apply py-0;

    .modal-content {
      width: 100vw !important;
      max-width: 100vw !important;
      height: 100vh !important;
      max-height: 100vh !important;
      border-radius: 0;

      .modal-body-content {
        height: 100%;
      }
    }
  }
}

@media (min-width: 640px) {
  .modal-wrapper .modal-content[data-state="open"] {
    animation-name: modal-content-in-sm;
  }

  .modal-wrapper .modal-content[data-state="closed"] {
    animation-name: modal-content-out-sm;
  }
}

@media (prefers-reduced-motion: reduce) {
  .modal-wrapper .modal-layer,
  .modal-wrapper .modal-content {
    animation: none !important;
    transition: none;
  }
}
</style>
