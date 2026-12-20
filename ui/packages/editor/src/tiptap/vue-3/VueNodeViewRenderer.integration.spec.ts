// @vitest-environment jsdom
/* eslint-disable vue/one-component-per-file -- Test-local node views reproduce the regression. */

import Document from "@tiptap/extension-document";
import Paragraph from "@tiptap/extension-paragraph";
import Text from "@tiptap/extension-text";
import { afterEach, describe, expect, it } from "vite-plus/test";
import { type Component, createApp, defineComponent, h, nextTick } from "vue";
import {
  EditorContent,
  Node,
  NodeViewContent,
  NodeViewWrapper,
  VueEditor,
  VueNodeViewRenderer,
  type JSONContent,
  type NodeViewProps,
} from "@/tiptap";

const HybridView = defineComponent({
  setup() {
    return () =>
      h(NodeViewWrapper, null, {
        default: () =>
          h("span", { class: "live-region", "aria-live": "polite" }, "editing"),
      });
  },
}) as unknown as Component<NodeViewProps>;

const CaptionView = defineComponent({
  setup() {
    return () =>
      h(NodeViewWrapper, null, {
        default: () => [
          h("span", { class: "caption-label" }, "caption"),
          h(NodeViewContent),
        ],
      });
  },
}) as unknown as Component<NodeViewProps>;

const HybridNode = Node.create({
  name: "hybrid",
  group: "block",
  content: "text*",
  defining: true,
  parseHTML: () => [{ tag: "div.hybrid" }],
  renderHTML: ({ HTMLAttributes }) => [
    "div",
    { ...HTMLAttributes, class: "hybrid" },
    0,
  ],
  addNodeView() {
    return VueNodeViewRenderer(HybridView);
  },
});

const CaptionNode = Node.create({
  name: "caption",
  group: "block",
  content: "text*",
  defining: true,
  parseHTML: () => [{ tag: "div.caption" }],
  renderHTML: ({ HTMLAttributes }) => [
    "div",
    { ...HTMLAttributes, class: "caption" },
    0,
  ],
  addNodeView() {
    return VueNodeViewRenderer(CaptionView);
  },
});

const cleanupCallbacks: Array<() => void> = [];

afterEach(() => {
  cleanupCallbacks.splice(0).forEach((cleanup) => cleanup());
  document.body.replaceChildren();
});

async function mountEditor(content: JSONContent) {
  const container = document.createElement("div");
  document.body.appendChild(container);
  const editor = new VueEditor({
    element: document.createElement("div"),
    extensions: [Document, Paragraph, Text, HybridNode, CaptionNode],
    content,
  });
  const app = createApp({
    render: () => h(EditorContent, { editor }),
  });
  app.mount(container);
  cleanupCallbacks.push(() => {
    app.unmount();
    editor.destroy();
    container.remove();
  });
  await nextTick();
  await waitForDomObserver();
  return editor;
}

async function waitForDomObserver() {
  await new Promise((resolve) => setTimeout(resolve, 40));
}

describe("VueNodeViewRenderer integration", () => {
  it("keeps content when a node view without NodeViewContent is observed", async () => {
    const editor = await mountEditor({
      type: "doc",
      content: [
        { type: "paragraph", content: [{ type: "text", text: "before" }] },
        {
          type: "hybrid",
          content: [{ type: "text", text: "keep me" }],
        },
        { type: "paragraph", content: [{ type: "text", text: "after" }] },
      ],
    });

    const liveRegion = editor.view.dom.querySelector(".live-region");
    expect(liveRegion).not.toBeNull();

    editor.view.dom
      .querySelectorAll("p")
      .forEach((paragraph) => paragraph.setAttribute("aria-hidden", "true"));
    liveRegion?.setAttribute("aria-hidden", "true");
    await waitForDomObserver();

    expect(editor.getText()).toContain("keep me");
    expect(editor.getJSON().content?.[1]).toMatchObject({
      type: "hybrid",
      content: [{ type: "text", text: "keep me" }],
    });
  });

  it("keeps content when a node view renders NodeViewContent", async () => {
    const editor = await mountEditor({
      type: "doc",
      content: [
        { type: "paragraph", content: [{ type: "text", text: "before" }] },
        {
          type: "caption",
          content: [{ type: "text", text: "caption text" }],
        },
        { type: "paragraph", content: [{ type: "text", text: "after" }] },
      ],
    });

    const captionLabel = editor.view.dom.querySelector(".caption-label");
    expect(captionLabel).not.toBeNull();
    expect(editor.view.dom.textContent).toContain("caption text");

    editor.view.dom
      .querySelectorAll("p")
      .forEach((paragraph) => paragraph.setAttribute("aria-hidden", "true"));
    captionLabel?.setAttribute("aria-hidden", "true");
    await waitForDomObserver();

    expect(editor.getText()).toContain("caption text");
    expect(editor.getJSON().content?.[1]).toMatchObject({
      type: "caption",
      content: [{ type: "text", text: "caption text" }],
    });
  });
});
