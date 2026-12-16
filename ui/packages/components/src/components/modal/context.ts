import type { FocusOutsideEvent, PointerDownOutsideEvent } from "reka-ui";
import type { ComputedRef, InjectionKey, Ref, Slots } from "vue";

// Shared state for the VModal / ModalSurface split. The split keeps the
// Teleport vnode stable around reka-ui's DialogContent unmount reads; see the
// ModalPortal comment in Modal.vue before changing this contract.
export interface ModalContext {
  open: ComputedRef<boolean>;
  rootVisible: Ref<boolean>;
  layerFeedback: Ref<boolean>;
  slotsVersion: Ref<number>;
  unmountOnHide: ComputedRef<boolean>;
  showClose: ComputedRef<boolean>;
  title: ComputedRef<string | undefined>;
  hasHeader: ComputedRef<boolean>;
  hasVisibleTitle: ComputedRef<boolean>;
  resolvedAriaLabel: ComputedRef<string>;
  closeLabelText: ComputedRef<string>;
  wrapperClasses: ComputedRef<Record<string, boolean>>;
  wrapperAttrs: ComputedRef<Record<string, unknown>>;
  contentStyles: ComputedRef<{ maxWidth?: string; height?: string }>;
  contentAttrs: ComputedRef<Record<string, unknown>>;
  bodyClasses: ComputedRef<string[]>;
  slots: Slots;
  handleOpenChange: (open: boolean) => void;
  handleEscapeKeyDown: (event: KeyboardEvent) => void;
  handleOpenAutoFocus: (event: Event) => void;
  handleLayerPointerDown: (event: MouseEvent) => void;
  handlePointerDownOutside: (event: PointerDownOutsideEvent) => void;
  handleFocusOutside: (event: FocusOutsideEvent) => void;
  requestClose: () => Promise<void>;
}

export const modalContextKey: InjectionKey<ModalContext> =
  Symbol("ModalContext");
