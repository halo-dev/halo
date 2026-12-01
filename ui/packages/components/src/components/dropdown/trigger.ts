import {
  cloneVNode,
  Comment,
  defineComponent,
  Fragment,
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
  value: HTMLElement | ComponentPublicInstance | null
): HTMLElement | null {
  if (value instanceof HTMLElement) {
    return value;
  }

  const element = value?.$el;

  return element instanceof HTMLElement ? element : null;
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
    const target = ref<HTMLElement | ComponentPublicInstance | null>(null);

    let cleanup = () => {};

    function bindEvents() {
      cleanup();

      const element = resolveElement(target.value);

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
    }

    onMounted(bindEvents);
    onUpdated(bindEvents);
    onBeforeUnmount(() => cleanup());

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
