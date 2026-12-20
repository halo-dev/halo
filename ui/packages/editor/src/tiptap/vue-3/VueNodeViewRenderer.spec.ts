// @vitest-environment jsdom

import { beforeEach, describe, expect, it, vi } from "vite-plus/test";
import type { NodeView } from "@/tiptap/pm";
import { VueNodeViewRenderer } from "./index";

const { tiptapVueNodeViewRenderer, tiptapRenderer } = vi.hoisted(() => ({
  tiptapVueNodeViewRenderer: vi.fn(),
  tiptapRenderer: vi.fn(),
}));

vi.mock("@tiptap/vue-3", () => ({
  VueNodeViewRenderer: tiptapVueNodeViewRenderer,
}));

function createNodeView(
  options: {
    attachContentDOM?: boolean;
    renderNodeViewContent?: boolean;
  } = {}
) {
  const dom = document.createElement("div");
  const contentDOM = document.createElement("div");
  if (options.attachContentDOM) {
    dom.appendChild(contentDOM);
  }
  if (options.renderNodeViewContent) {
    const nodeViewContent = document.createElement("code");
    nodeViewContent.setAttribute("data-node-view-content", "");
    dom.appendChild(nodeViewContent);
  }
  const target = {
    dom,
    contentDOM: contentDOM as HTMLElement | null,
    update: vi.fn(function (this: unknown) {
      return this;
    }),
    selectNode: vi.fn(function (this: unknown) {
      return this;
    }),
    ignoreMutation: vi.fn(function (this: unknown) {
      return this;
    }),
    destroy: vi.fn(function (this: unknown) {
      return this;
    }),
  } as NodeView;
  return target;
}

beforeEach(() => {
  tiptapVueNodeViewRenderer.mockReset();
  tiptapRenderer.mockReset();
  tiptapVueNodeViewRenderer.mockReturnValue(tiptapRenderer);
});

describe("VueNodeViewRenderer", () => {
  it("forwards component and options to the upstream renderer", () => {
    const component = {};
    const options = { contentDOMElementTag: "section" };

    VueNodeViewRenderer(component as never, options);

    expect(tiptapVueNodeViewRenderer).toHaveBeenCalledWith(component, options);
  });

  it("hides a detached contentDOM from ProseMirror", () => {
    const target = createNodeView();
    tiptapRenderer.mockReturnValue(target);

    const view = VueNodeViewRenderer({} as never)({} as never);

    expect(view).not.toBe(target);
    expect(view.contentDOM).toBeNull();
    expect(view.dom).toBe(target.dom);
  });

  it("leaves a connected NodeViewContent view untouched", () => {
    const target = createNodeView({ attachContentDOM: true });
    tiptapRenderer.mockReturnValue(target);

    const view = VueNodeViewRenderer({} as never)({} as never);

    expect(view).toBe(target);
    expect(view.contentDOM).toBe(target.contentDOM);
  });

  it("leaves a view untouched when NodeViewContent is rendered but not yet mounted", () => {
    const target = createNodeView({ renderNodeViewContent: true });
    tiptapRenderer.mockReturnValue(target);

    const view = VueNodeViewRenderer({} as never)({} as never);

    expect(view).toBe(target);
    expect(view.contentDOM).toBe(target.contentDOM);
  });

  it("leaves leaf or unrendered node views untouched", () => {
    const leaf = createNodeView();
    leaf.contentDOM = null;
    tiptapRenderer.mockReturnValueOnce(leaf);

    expect(VueNodeViewRenderer({} as never)({} as never)).toBe(leaf);

    const empty = {};
    tiptapRenderer.mockReturnValueOnce(empty);

    expect(VueNodeViewRenderer({} as never)({} as never)).toBe(empty);
  });

  it("does not wrap a node view that already hides its contentDOM", () => {
    const target = createNodeView();
    const hidingProxy = new Proxy(target, {
      get(base, key) {
        if (key === "contentDOM") return null;
        return Reflect.get(base, key);
      },
    });
    tiptapRenderer.mockReturnValue(hidingProxy);

    expect(VueNodeViewRenderer({} as never)({} as never)).toBe(hidingProxy);
  });

  it("binds methods to the original node view and caches them", () => {
    const target = createNodeView();
    tiptapRenderer.mockReturnValue(target);
    const view = VueNodeViewRenderer({} as never)({} as never);

    const update = view.update as unknown as () => unknown;
    const selectNode = view.selectNode as unknown as () => unknown;
    const ignoreMutation = view.ignoreMutation as unknown as () => unknown;
    const destroy = view.destroy as unknown as () => unknown;

    expect(update()).toBe(target);
    expect(selectNode()).toBe(target);
    expect(ignoreMutation()).toBe(target);
    expect(destroy()).toBe(target);
    expect(view.update).toBe(view.update);
  });
});
