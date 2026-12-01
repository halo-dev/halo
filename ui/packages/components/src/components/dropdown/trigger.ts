import {
  cloneVNode,
  Comment,
  defineComponent,
  Fragment,
  getCurrentInstance,
  mergeProps,
  onBeforeUnmount,
  onMounted,
  onUpdated,
  ref,
  type ComponentPublicInstance,
  type VNode,
} from "vue";

type NativeEventHandler = (event: Event) => void;

interface EventBinding {
  capture: boolean;
  event: string;
  handlers: NativeEventHandler[];
}

function resolveElement(
  value: Element | ComponentPublicInstance | null
): Element | null {
  if (value instanceof Element) {
    return value;
  }

  const element = value?.$el;

  return element instanceof Element ? element : null;
}

function toHandlers(value: unknown): NativeEventHandler[] {
  if (Array.isArray(value)) {
    return value.flatMap(toHandlers);
  }

  return typeof value === "function" ? [value as NativeEventHandler] : [];
}

function eventBinding(key: string, value: unknown): EventBinding | null {
  const match = /^on(.+?)(Capture)?$/.exec(key);

  if (!match) {
    return null;
  }

  const event = match[1];

  if (event.startsWith("Vnode") || event.includes(":")) {
    return null;
  }

  return {
    capture: match[2] === "Capture",
    event: event.toLowerCase(),
    handlers: toHandlers(value),
  };
}

function getSingleVNode(nodes: unknown[]): VNode | null {
  const flattened = nodes.flatMap((node) => {
    if (!node || typeof node !== "object" || !("type" in node)) {
      return [];
    }

    const vnode = node as VNode;

    if (vnode.type === Fragment) {
      const child = getSingleVNode(vnode.children as unknown[]);

      return child ? [child] : [];
    }

    return vnode.type === Comment ? [] : [vnode];
  });

  return flattened.length === 1 ? flattened[0] : null;
}

export default defineComponent({
  name: "VDropdownTriggerTarget",
  inheritAttrs: false,
  setup(_, { attrs, slots }) {
    const instance = getCurrentInstance();
    const target = ref<Element | ComponentPublicInstance | null>(null);

    let cleanup = () => {};
    let observer: MutationObserver | null = null;

    /**
     * Slot components may render their interactive element asynchronously or
     * through a fragment. Bind trigger listeners to the stable dropdown root so
     * events bubbling from the actual trigger element are never lost.
     */
    function resolveRootElement(): HTMLElement | null {
      const node = instance?.vnode.el;

      if (!(node instanceof Node)) {
        return null;
      }

      const element = node instanceof Element ? node : node.parentElement;

      return element?.closest<HTMLElement>(".v-dropdown-root") ?? null;
    }

    function resolveEventTarget(): Element | null {
      return resolveElement(target.value) ?? resolveRootElement();
    }

    function bindEvents() {
      cleanup();

      const element = resolveEventTarget();

      if (!element) {
        return;
      }

      const bindings = Object.entries(attrs)
        .map(([key, value]) => eventBinding(key, value))
        .filter((binding): binding is EventBinding => binding !== null);
      const listeners = bindings.flatMap(({ capture, event, handlers }) =>
        handlers.map((handler) => {
          const listener = (nativeEvent: Event) => handler(nativeEvent);

          element.addEventListener(event, listener, capture);

          return () => element.removeEventListener(event, listener, capture);
        })
      );

      cleanup = () => listeners.forEach((remove) => remove());

      if (!observer && typeof MutationObserver !== "undefined") {
        const root = resolveRootElement();

        if (root) {
          observer = new MutationObserver(bindEvents);
          observer.observe(root, { childList: true, subtree: true });
        }
      }
    }

    onMounted(bindEvents);
    onUpdated(bindEvents);
    onBeforeUnmount(() => {
      observer?.disconnect();
      cleanup();
    });

    return () => {
      const vnode = getSingleVNode(slots.default?.() ?? []);

      if (!vnode) {
        return null;
      }

      const passthroughAttrs = Object.fromEntries(
        Object.entries(attrs).filter(
          ([key]) => eventBinding(key, undefined) === null
        )
      );

      return cloneVNode(
        vnode,
        mergeProps(passthroughAttrs, vnode.props ?? {}, { ref: target })
      );
    };
  },
});
