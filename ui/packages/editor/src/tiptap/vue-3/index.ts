import {
  VueNodeViewRenderer as TiptapVueNodeViewRenderer,
  type NodeViewRendererProps,
} from "@tiptap/vue-3";

export * from "@tiptap/vue-3";

// Work around https://github.com/halo-dev/halo/issues/10973.
// Tiptap creates a contentDOM for every non-leaf Vue NodeView, even when the
// component does not render NodeViewContent. If a modal (e.g. via Reka UI's
// aria-hidden handling) causes ProseMirror to re-parse the DOM, a detached
// contentDOM is treated as lost content and clears the node. Hide that detached
// contentDOM from ProseMirror while preserving NodeViews that render
// NodeViewContent.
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
      // NodeViewContent mounts asynchronously, but its marker exists during the
      // initial render. Without this check, built-in NodeViews would be wrapped
      // before their contentDOM is attached.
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
