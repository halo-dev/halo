// @vitest-environment jsdom

import { mount } from "@vue/test-utils";
import { afterEach, describe, expect, it, vi } from "vite-plus/test";
import { defineComponent, h, nextTick, ref } from "vue";
import ToolboxItem from "@/components/toolbox/ToolboxItem.vue";
import type { VueEditor } from "@/tiptap";
import EditorHeader from "../EditorHeader.vue";

vi.mock("@halo-dev/components", () => ({
  VDropdown: defineComponent({
    name: "VDropdown",
    setup(_, { slots }) {
      const open = ref(false);
      const show = () => (open.value = true);
      const hide = () => (open.value = false);

      return () =>
        h("div", [
          h("div", { onClick: show }, [
            slots.default?.({
              shown: open.value,
              show,
              hide,
            }),
          ]),
          open.value
            ? h(
                "div",
                { role: "menu" },
                slots.popper?.({
                  shown: open.value,
                  hide,
                })
              )
            : null,
        ]);
    },
  }),
}));

async function settle() {
  await nextTick();
  await nextTick();
  await new Promise((resolve) => setTimeout(resolve, 0));
  await nextTick();
  await nextTick();
}

// The toolbox container itself carries role="menu" on 2.27, so count the
// toolbox content by its id instead of by role to avoid counting it twice.
function getVisibleMenus() {
  return Array.from(
    document.querySelectorAll<HTMLElement>("[id^='editor-toolbox-']")
  );
}

function createEditorWithToolbox(action: () => void) {
  return {
    instanceId: "test",
    extensionManager: {
      extensions: [
        {
          options: {
            getToolboxItems: ({ editor }: { editor: VueEditor }) => ({
              priority: 0,
              component: ToolboxItem,
              props: {
                editor,
                title: "选择附件",
                action,
              },
            }),
          },
        },
      ],
    },
  } as unknown as VueEditor;
}

describe("EditorHeader", () => {
  afterEach(() => {
    document.body.innerHTML = "";
  });

  it("closes the toolbox after a toolbox item is selected", async () => {
    const action = vi.fn();
    const wrapper = mount(EditorHeader, {
      props: {
        editor: createEditorWithToolbox(action),
      },
      attachTo: document.body,
    });

    await settle();

    const trigger = wrapper.get("button[aria-controls^='editor-toolbox-']");
    await trigger.trigger("click");
    await settle();

    expect(getVisibleMenus()).toHaveLength(1);

    const item = document.body.querySelector<HTMLElement>(
      "[id^='editor-toolbox-'] [role='menuitem']"
    );

    expect(item).not.toBeNull();
    item?.click();
    await settle();

    expect(action).toHaveBeenCalledOnce();
    expect(getVisibleMenus()).toHaveLength(0);

    wrapper.unmount();
  });
});
