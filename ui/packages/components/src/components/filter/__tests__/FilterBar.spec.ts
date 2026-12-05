/* eslint-disable vue/one-component-per-file -- Test-local host and popover stub keep this integration test isolated. */
import { mount } from "@vue/test-utils";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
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
        h(VFilterBar, null, {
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

  return { wrapper, status, visible };
}

function createRect(
  top: number,
  height: number,
  left = 0,
  width = 100
): DOMRect {
  return {
    top,
    bottom: top + height,
    left,
    right: left + width,
    width,
    height,
    x: left,
    y: top,
    toJSON: () => ({}),
  } as DOMRect;
}

beforeEach(() => {
  vi.stubGlobal("requestAnimationFrame", (callback: FrameRequestCallback) => {
    callback(0);
    return 1;
  });
  vi.stubGlobal("cancelAnimationFrame", () => undefined);
});

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

describe("FilterBar", () => {
  it("renders the persistent filter trigger and panel rows", async () => {
    const { wrapper } = mountBar();

    await wrapper.get("[data-filter-bar-trigger]").trigger("click");
    await nextTick();

    expect(wrapper.text()).toContain("Filters");
    expect(wrapper.text()).toContain("Status");
    expect(wrapper.text()).toContain("Visibility");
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
  });

  it("collapses clipped filters and shows chips for hidden active filters", async () => {
    const { wrapper, status } = mountBar({ status: "published" });
    const filterBar = wrapper.findComponent(VFilterBar);
    const clip = wrapper.get("[data-filter-bar-clip]").element as HTMLElement;
    const triggers = wrapper
      .findAll("[data-filter-bar-clip] button")
      .map((trigger) => trigger.element as HTMLElement);

    vi.spyOn(clip, "getBoundingClientRect").mockReturnValue(
      createRect(0, 28, 0, 300)
    );
    vi.spyOn(triggers[0], "getBoundingClientRect").mockReturnValue(
      createRect(0, 28)
    );
    vi.spyOn(triggers[1], "getBoundingClientRect").mockReturnValue(
      createRect(36, 28)
    );

    (
      filterBar.vm as unknown as { requestMeasure: () => void }
    ).requestMeasure();
    await nextTick();

    expect(triggers[1].className).toContain("invisible");
    expect(triggers[1].getAttribute("tabindex")).toBe("-1");
    expect(triggers[0].getAttribute("aria-label")).toContain(
      "Status：Published"
    );
    expect(wrapper.text()).toContain("Applied:");
    expect(wrapper.text()).toContain("Published");
    expect(status.value).toBe("published");
  });

  it("returns to the filter list after choosing an option from an overflowed filter", async () => {
    const { wrapper, status } = mountBar({ status: "published" });
    const filterBar = wrapper.findComponent(VFilterBar);
    const clip = wrapper.get("[data-filter-bar-clip]").element as HTMLElement;
    const triggers = wrapper
      .findAll("[data-filter-bar-clip] button")
      .map((trigger) => trigger.element as HTMLElement);

    vi.spyOn(clip, "getBoundingClientRect").mockReturnValue(
      createRect(0, 28, 0, 300)
    );
    vi.spyOn(triggers[0], "getBoundingClientRect").mockReturnValue(
      createRect(0, 28)
    );
    vi.spyOn(triggers[1], "getBoundingClientRect").mockReturnValue(
      createRect(36, 28)
    );

    (
      filterBar.vm as unknown as { requestMeasure: () => void }
    ).requestMeasure();
    await nextTick();

    expect(wrapper.text()).toContain("Applied:");
    expect(wrapper.text()).toContain("Published");

    await wrapper.get("[data-filter-bar-trigger]").trigger("click");
    await nextTick();

    const dialog = wrapper.get('[role="dialog"]');
    const statusRow = dialog
      .findAll("button")
      .find((button) => button.text().includes("Status"));
    await statusRow!.trigger("click");
    await nextTick();

    const draft = dialog
      .findAll('[role="option"]')
      .find((option) => option.text().includes("Draft"));
    await draft!.trigger("click");
    await nextTick();

    expect(status.value).toBe("draft");
    expect(dialog.text()).toContain("Visibility");
    expect(dialog.find('[role="option"]').exists()).toBe(false);
  });

  it("emits clear-all when the applied filter chips are cleared", async () => {
    const { wrapper, status, visible } = mountBar({ status: "published" });
    visible.value = "public";
    await nextTick();

    const filterBar = wrapper.findComponent(VFilterBar);
    const clearAll = wrapper
      .findAll("button")
      .find((button) => button.text() === "Clear all");

    await clearAll!.trigger("click");

    expect(status.value).toBeUndefined();
    expect(visible.value).toBeUndefined();
    expect(filterBar.emitted("clear-all")).toHaveLength(1);
  });

  it("does not emit clear-all when only the panel filters are reset", async () => {
    const { wrapper, status } = mountBar({ status: "published" });
    const filterBar = wrapper.findComponent(VFilterBar);

    await wrapper.get("[data-filter-bar-trigger]").trigger("click");
    await nextTick();

    const reset = wrapper
      .findAll("button")
      .find((button) => button.text() === "Reset filters");

    await reset!.trigger("click");

    expect(status.value).toBeUndefined();
    expect(filterBar.emitted("clear-all")).toBeUndefined();
  });
});
