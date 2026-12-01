import type { Directive, DirectiveBinding } from "vue";

const CLOSE_EVENT = "v-dropdown-close";

type ClosePopperElement = HTMLElement & {
  __vClosePopperHandler?: (event: MouseEvent) => void;
};

function setHandler(
  el: ClosePopperElement,
  binding: DirectiveBinding<boolean | undefined>
) {
  if (el.__vClosePopperHandler) {
    el.removeEventListener("click", el.__vClosePopperHandler);
  }

  delete el.__vClosePopperHandler;

  if (binding.value === false) {
    return;
  }

  const handler = (event: MouseEvent) => {
    const closeEvent = event as MouseEvent & {
      closePopover?: boolean;
      closeAllPopover?: boolean;
    };

    // Keep the directive working inside the floating-vue poppers that remain
    // in the codebase, such as tooltips.
    closeEvent.closePopover = true;
    closeEvent.closeAllPopover = binding.modifiers.all;

    el.dispatchEvent(new CustomEvent(CLOSE_EVENT, { bubbles: true }));
  };

  el.addEventListener("click", handler);
  el.__vClosePopperHandler = handler;
}

export const vClosePopper: Directive<ClosePopperElement, boolean | undefined> =
  {
    mounted(el, binding) {
      setHandler(el, binding);
    },
    updated(el, binding) {
      setHandler(el, binding);
    },
    unmounted(el) {
      if (el.__vClosePopperHandler) {
        el.removeEventListener("click", el.__vClosePopperHandler);
      }

      delete el.__vClosePopperHandler;
    },
  };
