// @vitest-environment jsdom

/* eslint-disable vue/one-component-per-file -- Test-local stubs keep drag handle dependencies isolated. */
/* eslint-disable vue/require-default-prop -- Test stubs mirror runtime props without defaults. */
import { mount } from "@vue/test-utils";
import { describe, expect, it } from "vite-plus/test";
import { defineComponent, nextTick } from "vue";
import { ExtensionsKit } from "@/extensions";
import { Editor } from "@/tiptap";
import defaultDragItems from "./default-drag";
import EditorDragHandle from "./EditorDragHandle.vue";

const VDropdownStub = defineComponent({
  name: "VDropdown",
  props: {
    shown: Boolean,
  },
  template: `
    <div>
      <slot :shown="shown" />
      <div class="popper">
        <slot name="popper" :shown="shown" />
      </div>
    </div>
  `,
});

const DragHandleStub = defineComponent({
  name: "DragHandle",
  props: {
    editor: Object,
  },
  template: "<div><slot /></div>",
});

const countText = (text: string, value: string) => text.split(value).length - 1;

describe("EditorDragHandle", () => {
  it("does not duplicate converted block types across mounts", async () => {
    const editor = new Editor({
      element: null,
      extensions: [ExtensionsKit],
    });

    try {
      for (let index = 0; index < 4; index++) {
        const wrapper = mount(EditorDragHandle, {
          props: {
            editor: editor as never,
          },
          global: {
            stubs: {
              DragHandle: DragHandleStub,
              VDropdown: VDropdownStub,
            },
            directives: {
              tooltip: {},
            },
          },
        });

        await nextTick();

        expect(countText(wrapper.text(), "Paragraph")).toBe(1);
        expect(countText(wrapper.text(), "Heading 1")).toBe(1);
        expect(countText(wrapper.text(), "Heading 6")).toBe(1);

        wrapper.unmount();
      }

      expect(defaultDragItems[0].children?.items).toHaveLength(0);
    } finally {
      editor.destroy();
    }
  });
});
