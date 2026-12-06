/* eslint-disable vue/one-component-per-file -- Test-local host and popover stub keep this integration test isolated. */
import { mount } from "@vue/test-utils";
import { afterEach, describe, expect, it, vi } from "vite-plus/test";
import { defineComponent, h, nextTick, ref } from "vue";
import { VFilterBar, VFilterDropdown } from "..";

const VPopoverStub = defineComponent({
  name: "VPopover",
  props: {
    open: {
      type: Boolean,
      default: false,
    },
  },
  emits: ["update:open"],
  setup(props, { slots, expose, emit }) {
    expose({
      show: () => emit("update:open", true),
      hide: () => emit("update:open", false),
    });

    return () =>
      h("div", [
        h(
          "div",
          {
            onClick: (event: MouseEvent) => {
              event.stopPropagation();
              emit("update:open", !props.open);
            },
          },
          slots.default?.()
        ),
        props.open
          ? h(
              "div",
              { role: "dialog" },
              slots.content?.({
                open: props.open,
                close: () => emit("update:open", false),
              })
            )
          : null,
      ]);
  },
});

function mountBar(initial: { status?: string; visible?: string } = {}) {
  const status = ref<string | undefined>(initial.status);
  const visible = ref<string | undefined>(initial.visible);

  const Host = defineComponent({
    setup() {
      return () =>
        h(
          VFilterBar,
          {},
          {
            default: () => [
              h(
                VFilterDropdown,
                {
                  modelValue: status.value,
                  "onUpdate:modelValue": (value: string | undefined) => {
                    status.value = value;
                  },
                  label: "Status",
                  showClearOption: true,
                  clearLabel: "All",
                  options: [
                    { label: "Published", value: "published" },
                    { label: "Draft", value: "draft" },
                  ],
                },
                {
                  option: (slotProps: { option: { label: string } }) =>
                    h(
                      "span",
                      { "data-custom-option": "" },
                      `Custom ${slotProps.option.label}`
                    ),
                }
              ),
              h(VFilterDropdown, {
                modelValue: visible.value,
                "onUpdate:modelValue": (value: string | undefined) => {
                  visible.value = value;
                },
                label: "Visibility",
                options: [
                  { label: "Public", value: "public" },
                  { label: "Private", value: "private" },
                ],
              }),
            ],
          }
        );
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

  return { wrapper, status, visible };
}

afterEach(() => {
  vi.restoreAllMocks();
});

describe("FilterBar", () => {
  it("shows selected values on inline triggers without active filter chips", async () => {
    const { wrapper } = mountBar({ status: "published" });
    const inline = wrapper.get("[data-filter-bar-inline]");

    await nextTick();

    expect(inline.text()).toContain("Status");
    expect(inline.text()).toContain("Published");
    expect(wrapper.find("[data-filter-bar-clear]").exists()).toBe(true);
    expect(wrapper.text()).not.toContain("Applied:");
  });

  it("keeps the unified trigger for narrow layouts only", () => {
    const { wrapper } = mountBar();

    expect(wrapper.get("[data-filter-bar-inline]").classes()).toContain(
      "hidden"
    );
    expect(wrapper.get("[data-filter-bar-trigger]").classes()).toContain(
      "lg:hidden"
    );
  });

  it("does not announce default values for inactive filters", () => {
    const { wrapper } = mountBar();
    const visibility = wrapper.findAll("[data-filter-bar-inline] button")[1];

    expect(visibility.attributes("aria-label")).toContain("Visibility");
    expect(visibility.attributes("aria-label")).not.toContain("All");
  });

  it("opens an individual filter dropdown from its own trigger", async () => {
    const { wrapper } = mountBar();

    await wrapper
      .findAll("[data-filter-bar-inline] button")[0]
      .trigger("click");
    await nextTick();

    const dialog = wrapper.get('[role="dialog"]');

    expect(dialog.text()).toContain("Published");
    expect(dialog.text()).toContain("Draft");
    expect(dialog.text()).not.toContain("Visibility");
  });

  it("renders the unified filter panel rows", async () => {
    const { wrapper } = mountBar({ status: "published" });

    await wrapper.get("[data-filter-bar-trigger]").trigger("click");
    await nextTick();

    const dialog = wrapper.get('[role="dialog"]');

    expect(dialog.text()).toContain("Filters");
    expect(dialog.text()).toContain("Status");
    expect(dialog.text()).toContain("Published");
    expect(dialog.text()).toContain("Visibility");
    expect(dialog.text()).toContain("Done");
  });

  it("edits a filter from the panel without a nested popover", async () => {
    const { wrapper, status } = mountBar();

    await wrapper.get("[data-filter-bar-trigger]").trigger("click");
    await nextTick();

    const statusRow = wrapper
      .findAll("button")
      .find((button) => button.text().includes("Status"));
    await statusRow!.trigger("click");
    await nextTick();

    expect(wrapper.find("[data-custom-option]").exists()).toBe(true);

    const published = wrapper
      .findAll('[role="option"]')
      .find((option) => option.text().includes("Published"));
    await published!.trigger("click");
    await nextTick();

    expect(status.value).toBe("published");
    expect(wrapper.get('[role="dialog"]').text()).toContain("Visibility");
  });

  it("clears all registered filters from the leading button", async () => {
    const { wrapper, status, visible } = mountBar({
      status: "published",
      visible: "public",
    });
    const filterBar = wrapper.findComponent(VFilterBar);

    await nextTick();
    await wrapper.get("[data-filter-bar-clear] button").trigger("click");

    expect(status.value).toBeUndefined();
    expect(visible.value).toBeUndefined();
    expect(filterBar.emitted("clear-all")).toHaveLength(1);
  });

  it("hides the clear button when no filter is active", () => {
    const { wrapper } = mountBar();

    expect(wrapper.find("[data-filter-bar-clear]").exists()).toBe(false);
  });
});
