import {
  VueNodeViewRenderer as TiptapVueNodeViewRenderer,
  type NodeViewRendererProps,
} from "@tiptap/vue-3";

export * from "@tiptap/vue-3";

export const VueNodeViewRenderer: typeof TiptapVueNodeViewRenderer = (
  component,
  options
) => {
  const render = TiptapVueNodeViewRenderer(component, options);

  return (props: NodeViewRendererProps) => {
    const view = render(props);
    if (
      !view ||
      !view.dom ||
      !view.contentDOM ||
      view.dom.contains(view.contentDOM) ||
      view.dom.querySelector("[data-node-view-content]")
    ) {
      return view;
    }

    const bound = new Map<PropertyKey, unknown>();
    return new Proxy(view, {
      get(target, key) {
        if (key === "contentDOM") return null;
        const value = Reflect.get(target, key);
        if (typeof value !== "function") return value;
        if (!bound.has(key)) bound.set(key, value.bind(target));
        return bound.get(key);
      },
    });
  };
};
