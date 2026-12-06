import type { Component } from "vue";

export type SegmentedControlValue = string | number;

export type SegmentedControlOrientation = "horizontal" | "vertical";

export type SegmentedControlSize = "xs" | "sm" | "md" | "lg" | "xl";

export interface SegmentedControlOption<
  T extends SegmentedControlValue = SegmentedControlValue,
> {
  value: T;
  label?: string;
  icon?: Component;
  /**
   * Optional count rendered next to the label.
   */
  count?: number;
  disabled?: boolean;
  /**
   * Accessible name of the option. Required for icon-only options and also
   * used as the tooltip content.
   */
  ariaLabel?: string;
}
