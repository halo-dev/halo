import type { Component, Raw } from "vue";

/**
 * Runtime context passed to batch operation providers and handlers.
 *
 * @typeParam T - The entity type contained in the current selection.
 */
export interface BatchOperationContext<T> {
  /**
   * Entities selected on the current page.
   */
  items: readonly T[];

  /**
   * Refreshes the current list after a mutation.
   */
  refresh: () => void | Promise<unknown>;

  /**
   * Clears the current list selection.
   */
  clearSelection: () => void;
}

/**
 * Defines a custom batch operation rendered in the list action bar.
 *
 * @remarks
 * `BatchOperationItem` is the batch counterpart of {@link OperationItem}. While
 * `OperationItem` acts on a single list row, this type acts on the currently
 * selected entities and is rendered as an action bar button.
 *
 * @typeParam T - The entity type contained in the current selection.
 */
export interface BatchOperationItem<T> {
  /**
   * Priority for ordering multiple batch operations. Smaller values render first.
   */
  priority: number;

  /**
   * The Vue component that renders the operation.
   * Must be wrapped with `markRaw` to prevent Vue from making it reactive.
   */
  component: Raw<Component>;

  /**
   * Optional props passed to the operation component.
   */
  props?: Record<string, unknown>;

  /**
   * Optional display label rendered inside the operation component.
   */
  label?: string;

  /**
   * Whether the operation should be hidden.
   */
  hidden?: boolean;

  /**
   * Optional permission identifiers required to see this operation.
   */
  permissions?: string[];

  /**
   * Handler invoked when the operation is triggered.
   *
   * @param context - The current selection and list helpers.
   */
  action?: (context: BatchOperationContext<T>) => void | Promise<void>;
}
