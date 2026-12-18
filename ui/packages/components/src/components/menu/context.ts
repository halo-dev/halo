import type { InjectionKey, Ref } from "vue";

export interface MenuContext {
  openIds: Ref<string[] | undefined>;
  collapsed: Ref<boolean>;
  activeCollapsedMenu: Ref<string | undefined>;
}

export const menuContextKey: InjectionKey<MenuContext> = Symbol("v-menu");

export interface MenuItemContext {
  depth: number;
  closeCollapsedMenu: Readonly<Ref<(() => void) | undefined>>;
  setChildActive: (key: symbol, active: boolean) => void;
}

export const menuItemContextKey: InjectionKey<MenuItemContext> =
  Symbol("v-menu-item");
