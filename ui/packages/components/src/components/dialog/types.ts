import type { Component } from "vue";
import type { ButtonType } from "../button/types";

export type DialogType = "success" | "info" | "warning" | "error";

export type DialogSize = "sm" | "md" | "lg";

export interface DialogProps {
  type?: DialogType;
  size?: DialogSize;
  /** Controlled visibility, bindable with `v-model:visible`. */
  visible?: boolean;
  /** Initial visibility when `visible` is omitted. Defaults to `false`. */
  defaultVisible?: boolean;
  title?: string;
  description?: string;
  confirmType?: ButtonType;
  showCancel?: boolean;
  showClose?: boolean;
  closeOnEsc?: boolean;
  /**
   * Whether clicking the layer closes the dialog. When false, clicking the
   * layer nudges the dialog instead. Defaults to `false`, unlike `VDrawer`.
   */
  layerClosable?: boolean;
  confirmText?: string;
  cancelText?: string;
  uniqueId?: string;
  /**
   * Overrides the default icon. Ignored when the `icon` slot is provided.
   */
  icon?: Component;
  /**
   * Custom width in pixels. Takes precedence over `size`.
   */
  width?: number;
  /**
   * Runs when the dialog is dismissed via the cancel button, close button,
   * overlay or Escape. Not called when `close()` is invoked programmatically.
   */
  onCancel?: () => void;
  /**
   * Runs when the confirm button is clicked. When it returns a promise, the
   * confirm button shows a loading state. A rejection keeps the dialog open so
   * the user can retry.
   */
  onConfirm?: () => void | Promise<void>;
}
