import { defineComponent, inject, provide, type InjectionKey } from "vue";

export interface VDropdownRootContext {
  notifySelection: () => void;
}

export const dropdownRootContextKey: InjectionKey<VDropdownRootContext> =
  Symbol("VDropdownRootContext");

const dropdownMenuScopeKey: InjectionKey<boolean> =
  Symbol("VDropdownMenuScope");

export const VDropdownMenuScope = defineComponent({
  name: "VDropdownMenuScope",
  setup(_, { slots }) {
    provide(dropdownMenuScopeKey, true);

    return () => slots.default?.();
  },
});

export function useDropdownMenuScope() {
  return inject(dropdownMenuScopeKey, false);
}
