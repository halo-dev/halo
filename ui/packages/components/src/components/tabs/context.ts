import type { ComputedRef, InjectionKey } from "vue";
import type { TabbarItem } from "./types";

export interface TabsRegistration {
  token: symbol;
  item: ComputedRef<TabbarItem>;
  getAnchor: () => Node | undefined;
}

export interface TabsContext {
  activeId: ComputedRef<string | number | undefined>;
  tabsId: string;
  idKey: ComputedRef<string>;
  labelKey: ComputedRef<string>;
  register: (registration: TabsRegistration) => void;
  unregister: (token: symbol) => void;
}

export const tabsContextKey: InjectionKey<TabsContext> = Symbol("VTabsContext");
