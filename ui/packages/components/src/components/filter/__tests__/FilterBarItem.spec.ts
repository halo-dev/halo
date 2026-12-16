/* eslint-disable vue/one-component-per-file -- Test-local hosts keep the custom filter integration isolated. */
import { mount } from "@vue/test-utils";
import { describe, expect, it, vi } from "vite-plus/test";
import { defineComponent, h, nextTick, ref } from "vue";
import { VFilterBar, VFilterBarItem, useFilterBarEntry } from "..";

const VPopoverStub = defineComponent({
  name: "VPopover",
  props: {
    open: {
      type: Boolean,
      default: false,
    },
  },
  emits: ["update:open"],
  setup(props, { slots, emit }) {
    return () =>
      h("div", [
        h(
          "div",
          {
            onClick: () => emit("update:open", !props.open),
          },
          slots.default?.()
        ),
        props.open ? h("div", { role: "dialog" }, slots.content?.()) : null,
      ]);
  },
});

function mountCustomItem(
  options: {
    active?: boolean;
    summary?: string;
    withPanel?: boolean;
  } = {}
) {
  const active = ref(options.active ?? false);
  const summary = ref(options.summary);
  const clear = vi.fn();

  const Host = defineComponent({
    setup() {
      return () =>
        h(VFilterBar, null, {
          default: () =>
            h(
              VFilterBarItem,
              {
                label: "Priority",
                active: active.value,
                summary: summary.value,
                onClear: clear,
              },
              {
                default: () =>
                  h(
                    "button",
                    {
                      "data-custom-trigger": "",
                    },
                    "Priority"
                  ),
                ...(options.withPanel === false
                  ? {}
                  : {
                      panel: ({ close }: { close: () => void }) =>
                        h("div", { "data-custom-panel": "" }, [
                          h(
                            "button",
                            {
                              "data-custom-panel-close": "",
                              onClick: close,
                            },
                            "Close custom panel"
                          ),
                        ]),
                    }),
              }
            ),
        });
    },
  });

  const wrapper = mount(Host, {
    attachTo: document.body,
    global: {
      stubs: {
        Popover: VPopoverStub,
      },
    },
  });

  return { wrapper, active, summary, clear };
}

async function openFilterPanel(wrapper: ReturnType<typeof mount>) {
  await nextTick();
  await wrapper.get("[data-filter-bar-trigger]").trigger("click");
  await nextTick();
  return wrapper.get('[role="dialog"]');
}

describe("FilterBarItem", () => {
  it("registers a custom filter in the unified panel", async () => {
    const { wrapper } = mountCustomItem({
      active: true,
      summary: "High",
    });

    const dialog = await openFilterPanel(wrapper);

    expect(dialog.text()).toContain("Priority");
    expect(dialog.text()).toContain("High");
  });

  it("renders a custom panel and returns to the filter list", async () => {
    const { wrapper } = mountCustomItem();

    const dialog = await openFilterPanel(wrapper);

    const priorityRow = dialog
      .findAll("button")
      .find((button) => button.text().includes("Priority"));
    await priorityRow!.trigger("click");
    await nextTick();

    expect(wrapper.find("[data-custom-panel]").exists()).toBe(true);

    await wrapper.get("[data-custom-panel-close]").trigger("click");
    await nextTick();

    expect(wrapper.find("[data-custom-panel]").exists()).toBe(false);
    expect(wrapper.get('[role="dialog"]').text()).toContain("Priority");
  });

  it("clears a custom filter from the leading clear button", async () => {
    const { wrapper, clear } = mountCustomItem({ active: true });

    await nextTick();
    await wrapper.get("[data-filter-bar-clear] button").trigger("click");

    expect(clear).toHaveBeenCalledOnce();
    expect(wrapper.findComponent(VFilterBar).emitted("clear")).toHaveLength(1);
  });

  it("clears a custom filter from its panel", async () => {
    const { wrapper, clear } = mountCustomItem({ active: true });

    const dialog = await openFilterPanel(wrapper);

    const priorityRow = dialog
      .findAll("button")
      .find((button) => button.text().includes("Priority"));
    await priorityRow!.trigger("click");
    await nextTick();

    const clearButton = dialog
      .findAll("button")
      .find((button) => button.text() === "Clear");
    await clearButton!.trigger("click");

    expect(clear).toHaveBeenCalledOnce();
  });

  it("shows the active filter count on the unified trigger", async () => {
    const { wrapper } = mountCustomItem({ active: true });
    await nextTick();

    expect(
      wrapper.get("[data-filter-bar-trigger] .badge-indicator").text()
    ).toBe("1");
  });

  it("does not add a custom filter without a panel to the unified panel", async () => {
    const active = ref(true);
    const clear = vi.fn();
    const CustomFilter = defineComponent({
      setup() {
        useFilterBarEntry({
          getLabel: () => "External",
          isActive: () => active.value,
          clear,
        });

        return () =>
          h(
            "button",
            {
              "data-external-filter": "",
            },
            "External"
          );
      },
    });

    const wrapper = mount(VFilterBar, {
      slots: {
        default: () => h(CustomFilter),
      },
      global: {
        stubs: {
          Popover: VPopoverStub,
        },
      },
    });

    const dialog = await openFilterPanel(wrapper);

    expect(dialog.text()).not.toContain("External");
    expect(dialog.text()).toContain("No results");
    expect(wrapper.find("[data-filter-bar-clear]").exists()).toBe(true);
    expect(
      wrapper.find("[data-filter-bar-trigger] .badge-indicator").exists()
    ).toBe(false);
  });

  it("disables the shared clear button when a custom entry cannot clear", async () => {
    const clear = vi.fn();
    const CustomFilter = defineComponent({
      setup() {
        useFilterBarEntry({
          getLabel: () => "External",
          isActive: () => true,
          getCanClear: () => false,
          clear,
        });

        return () => h("button", "External");
      },
    });
    const wrapper = mount(VFilterBar, {
      slots: {
        default: () => h(CustomFilter),
      },
      global: {
        stubs: {
          Popover: VPopoverStub,
        },
      },
    });

    await nextTick();

    const reset = wrapper.get("[data-filter-bar-clear] button");
    expect(reset.attributes("disabled")).toBeDefined();

    await reset.trigger("click");
    (wrapper.vm as unknown as { clearAll: () => void }).clearAll();

    expect(clear).not.toHaveBeenCalled();
    expect(wrapper.emitted("clear")).toBeUndefined();
  });
});
