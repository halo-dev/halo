import type { Component } from "vue";

export type TabsVariant = "default" | "pills" | "outline";

/**
 * @deprecated Use `TabsVariant` instead. Kept for compatibility until 2.31.
 */
export type TabsType = TabsVariant;

export type TabsDirection = "row" | "column";
export type TabsSize = "xs" | "sm" | "md" | "lg" | "xl";
export type TabsItemAlign = "start" | "center" | "end";

export interface TabbarItem {
  id?: string | number;
  label?: string;
  icon?: Component;
  disabled?: boolean;
  badge?: string | number;
  ariaLabel?: string;
  [key: string]: unknown;
}
