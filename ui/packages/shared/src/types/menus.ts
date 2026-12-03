import type { Component } from "vue";

export type CoreMenuGroupId =
  | "dashboard"
  | "content"
  | "interface"
  | "system"
  | "tool";

export interface MenuGroupType {
  id: CoreMenuGroupId | string;
  name?: string;
  priority: number;
  items?: MenuItemType[];
}

export interface MenuItemType {
  name: string;
  path: string;
  mobile?: boolean;
  /**
   * Expands the submenu only from its toggle button. When enabled, clicking
   * the item navigates without toggling, and the item's own route does not
   * expand it. A child route still expands it.
   */
  manualExpand?: boolean;
  icon?: Component;
  meta?: Record<string, unknown>;
  children?: MenuItemType[];
}
