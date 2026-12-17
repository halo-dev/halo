/* eslint-disable vue/one-component-per-file -- Scopes keep menu context available to the current dropdown subtree. */
import { Slot } from "reka-ui";
import { defineComponent, h, inject, provide, type InjectionKey } from "vue";

export interface VDropdownRootContext {
  notifySelection: () => void;
}

export const dropdownRootContextKey: InjectionKey<VDropdownRootContext> =
  Symbol("VDropdownRootContext");

const dropdownMenuScopeKey: InjectionKey<boolean> =
  Symbol("VDropdownMenuScope");

export function provideDropdownMenuScope(inMenu = true) {
  provide(dropdownMenuScopeKey, inMenu);
}

export const VDropdownMenuScope = defineComponent({
  name: "VDropdownMenuScope",
  setup(_, { slots }) {
    provideDropdownMenuScope();

    return () => slots.default?.();
  },
});

export function useDropdownMenuScope() {
  return inject(dropdownMenuScopeKey, false);
}

const dropdownSubTriggerScopeKey: InjectionKey<boolean> = Symbol(
  "VDropdownSubTriggerScope"
);

export const VDropdownSubTriggerScope = defineComponent({
  name: "VDropdownSubTriggerScope",
  inheritAttrs: false,
  setup(_, { attrs, slots }) {
    provide(dropdownSubTriggerScopeKey, true);

    return () => h(Slot, attrs, slots);
  },
});

export function useDropdownSubTriggerScope() {
  return inject(dropdownSubTriggerScopeKey, false);
}
