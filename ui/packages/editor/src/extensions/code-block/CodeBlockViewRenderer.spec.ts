// @vitest-environment jsdom

import { shallowMount } from "@vue/test-utils";
import { describe, expect, it, vi } from "vite-plus/test";
import type { NodeViewProps } from "@/tiptap/vue-3";
import CodeBlockSelect from "./CodeBlockSelect.vue";
import CodeBlockViewRenderer from "./CodeBlockViewRenderer.vue";

describe("CodeBlockViewRenderer", () => {
  it("keeps plugin-provided auto option without changing its value", async () => {
    const updateAttributes = vi.fn();
    const wrapper = shallowMount(CodeBlockViewRenderer, {
      props: {
        node: {
          attrs: {
            language: "auto",
            collapsed: false,
          },
          textContent: "",
        },
        updateAttributes,
        editor: {
          state: {},
          options: {
            element: document.createElement("div"),
          },
          commands: {
            focus: vi.fn(),
          },
        },
        extension: {
          options: {
            languages: [
              { label: "Auto", value: "auto" },
              { label: "JavaScript", value: "javascript" },
            ],
            themes: [],
          },
        },
        getPos: () => 0,
        selected: false,
      } as unknown as NodeViewProps,
      global: {
        stubs: {
          NodeViewWrapper: { template: "<div><slot /></div>" },
          NodeViewContent: true,
        },
        directives: {
          tooltip: {},
        },
      },
    });

    const languageSelect = wrapper.findComponent(CodeBlockSelect);
    expect(languageSelect.props("options")).toEqual([
      { label: "None", value: "" },
      { label: "Auto", value: "auto" },
      { label: "JavaScript", value: "javascript" },
    ]);
    expect(languageSelect.props("modelValue")).toBe("auto");

    await languageSelect.vm.$emit("update:modelValue", "");
    expect(updateAttributes).toHaveBeenCalledWith({ language: null });
  });

  it("renders an accessible, theme-aware code block toolbar", () => {
    const wrapper = shallowMount(CodeBlockViewRenderer, {
      props: {
        node: {
          attrs: {
            language: "javascript",
            collapsed: false,
          },
          textContent: "console.log('hello')",
        },
        updateAttributes: vi.fn(),
        editor: {
          state: {},
          options: {
            element: document.createElement("div"),
          },
          commands: {
            focus: vi.fn(),
          },
        },
        extension: {
          options: {
            languages: [{ label: "JavaScript", value: "javascript" }],
            themes: [],
          },
        },
        getPos: () => 0,
        selected: false,
      } as unknown as NodeViewProps,
      global: {
        stubs: {
          NodeViewWrapper: { template: "<div><slot /></div>" },
          NodeViewContent: true,
        },
        directives: {
          tooltip: {},
        },
      },
    });

    const labels = wrapper
      .findAll("button")
      .map((button) => button.attributes("aria-label"));

    expect(labels).toContain("Collapse code block");
    expect(labels).toContain("Copy code");
    expect(wrapper.get('[contenteditable="false"]').classes()).toEqual(
      expect.arrayContaining(["bg-surface-muted", "text-foreground"])
    );
    wrapper.unmount();
  });
});
