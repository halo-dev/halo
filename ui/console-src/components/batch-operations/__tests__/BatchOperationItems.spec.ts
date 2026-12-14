import type { BatchOperationContext } from "@halo-dev/ui-shared";
import { utils } from "@halo-dev/ui-shared";
import { flushPromises, mount } from "@vue/test-utils";
import { beforeEach, describe, expect, it, vi } from "vite-plus/test";
import { defineComponent, h, markRaw } from "vue";
import BatchOperationItems from "../BatchOperationItems.vue";

const OperationButton = markRaw(
  defineComponent({
    emits: ["click"],
    setup(_, { slots, emit }) {
      return () =>
        h(
          "button",
          {
            type: "button",
            onClick: () => emit("click"),
          },
          slots.default?.()
        );
    },
  })
);

function context(
  items: { name: string }[]
): BatchOperationContext<{ name: string }> {
  return {
    items,
    refresh: vi.fn(),
    clearSelection: vi.fn(),
  };
}

beforeEach(() => {
  utils.permission.setUserPermissions([]);
});

describe("BatchOperationItems", () => {
  it("hides operations by state and permission", () => {
    const wrapper = mount(BatchOperationItems, {
      props: {
        operations: [
          {
            priority: 0,
            component: OperationButton,
            label: "Visible",
          },
          {
            priority: 0,
            component: OperationButton,
            label: "Hidden",
            hidden: true,
          },
          {
            priority: 0,
            component: OperationButton,
            label: "Denied",
            permissions: ["system:posts:manage"],
          },
        ],
        context: context([]),
      },
    });

    expect(wrapper.findAll("button").map((button) => button.text())).toEqual([
      "Visible",
    ]);
  });

  it("renders permitted operations and passes the latest context", async () => {
    utils.permission.setUserPermissions(["system:posts:manage"]);
    const firstContext = context([{ name: "post-1" }]);
    const secondContext = context([{ name: "post-2" }]);
    const action = vi.fn();

    const wrapper = mount(BatchOperationItems, {
      props: {
        operations: [
          {
            priority: 0,
            component: OperationButton,
            label: "Export",
            permissions: ["system:posts:manage"],
            action,
          },
        ],
        context: firstContext,
      },
    });

    await wrapper.get("button").trigger("click");
    expect(action).toHaveBeenLastCalledWith(firstContext);

    await wrapper.setProps({ context: secondContext });
    await wrapper.get("button").trigger("click");
    expect(action).toHaveBeenLastCalledWith(secondContext);
  });

  it("isolates rejected actions from other operations", async () => {
    const consoleError = vi
      .spyOn(console, "error")
      .mockImplementation(() => {});
    const firstAction = vi.fn().mockRejectedValue(new Error("failed"));
    const secondAction = vi.fn();

    const wrapper = mount(BatchOperationItems, {
      props: {
        operations: [
          {
            priority: 0,
            component: OperationButton,
            label: "Fails",
            action: firstAction,
          },
          {
            priority: 1,
            component: OperationButton,
            label: "Succeeds",
            action: secondAction,
          },
        ],
        context: context([]),
      },
    });

    const buttons = wrapper.findAll("button");
    await buttons[0].trigger("click");
    await flushPromises();

    expect(firstAction).toHaveBeenCalledOnce();
    expect(consoleError).toHaveBeenCalledOnce();

    await buttons[1].trigger("click");
    expect(secondAction).toHaveBeenCalledOnce();

    consoleError.mockRestore();
  });
});
