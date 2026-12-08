import type { Component } from "vue";

export type SegmentedControlValue = string | number;

export type SegmentedControlOrientation = "horizontal" | "vertical";

export type SegmentedControlSize = "xs" | "sm" | "md" | "lg" | "xl";

export type SegmentedControlItemAlign = "start" | "center" | "end";

export interface SegmentedControlOption<
  T extends SegmentedControlValue = SegmentedControlValue,
> {
  value: T;
  label?: string;
  icon?: Component;
  /**
   * Optional badge rendered next to the label. Supports short text such as
   * "New" or a count.
   */
  badge?: string | number;
  disabled?: boolean;
  /**
   * Accessible name of the option. Required for icon-only options and also
   * used as the tooltip content.
   */
  ariaLabel?: string;
}
