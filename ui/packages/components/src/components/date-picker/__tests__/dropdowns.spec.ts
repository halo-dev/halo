/* eslint-disable vue/require-default-prop -- Test stub props mirror VPopover without defaults. */
/* eslint-disable vue/one-component-per-file -- Test-local host and dropdown stubs keep these integration tests isolated. */
import { mount } from "@vue/test-utils";
import { describe, expect, it, vi } from "vite-plus/test";
import { defineComponent, h, nextTick, ref } from "vue";
import { VDatePickerDropdown, VDateRangePickerDropdown } from "..";
import { VFilterBar, VFilterDateRangeDropdown } from "../../filter";
import FilterDateRangeOptions from "../../filter/FilterDateRangeOptions.vue";
import DateTimePickerPanel from "../DateTimePickerPanel.vue";
import DateTimeRangePickerPanel from "../DateTimeRangePickerPanel.vue";
import DropdownShell from "../DropdownShell.vue";
import PresetList from "../PresetList.vue";
import type { DateRangeValue } from "../types";

const VPopoverStub = defineComponent({
  name: "VPopover",
  props: {
    open: Boolean,
    disabled: Boolean,
    placement: String,
    offset: [String, Number],
    arrow: Boolean,
    contentClass: [String, Object, Array],
  },
  emits: ["update:open"],
  setup(_, { slots, expose, emit }) {
    expose({
      show: () => emit("update:open", true),
      hide: () => emit("update:open", false),
    });

    return () => h("div", [slots.default?.(), slots.content?.()]);
  },
});

function cellSelector(value: string) {
  return `[data-reka-calendar-cell-trigger][data-value="${value}"]`;
}

function lockProps(lock: "disabled" | "readonly") {
  return lock === "disabled" ? { disabled: true } : { readonly: true };
}

const global = {
  stubs: {
    // VPopover's component name is inferred from its file name.
    Popover: VPopoverStub,
  },
};

async function openDropdown(wrapper: ReturnType<typeof mount>) {
  wrapper.findComponent(VPopoverStub).vm.$emit("update:open", true);
  await nextTick();
}

describe("DatePickerDropdown", () => {
  it("commits date mode values immediately and closes", async () => {
    const wrapper = mount(VDatePickerDropdown, {
      props: {
        modelValue: "2026-11-10",
        defaultPickerValue: "2026-11-01",
      },
      global,
    });

    await openDropdown(wrapper);
    await wrapper.get(cellSelector("2026-11-15")).trigger("click");

    expect(wrapper.emitted("update:modelValue")?.[0]).toEqual(["2026-11-15"]);
    expect(wrapper.emitted("select")?.[0]).toEqual(["2026-11-15"]);
    expect(wrapper.emitted("update:open")?.at(-1)).toEqual([false]);
  });

  it("keeps datetime changes in a draft until confirmed", async () => {
    const wrapper = mount(VDatePickerDropdown, {
      props: {
        mode: "datetime",
        modelValue: "2026-11-10T09:30",
        defaultPickerValue: "2026-11-01",
      },
      global,
    });

    await openDropdown(wrapper);
    await wrapper.get(cellSelector("2026-11-15")).trigger("click");

    expect(wrapper.emitted("update:modelValue")).toBeUndefined();

    const confirm = wrapper
      .findAll("button")
      .find((button) => button.text() === "Confirm");
    await confirm?.trigger("click");

    expect(wrapper.emitted("update:modelValue")?.[0]).toEqual([
      "2026-11-15T09:30",
    ]);
    expect(wrapper.emitted("update:open")?.at(-1)).toEqual([false]);
  });

  it("keeps datetime controls disabled when disabled", async () => {
    const wrapper = mount(VDatePickerDropdown, {
      props: {
        mode: "datetime",
        modelValue: "2026-11-10T09:30",
        defaultPickerValue: "2026-11-01",
        disabled: true,
      },
      global,
    });

    await openDropdown(wrapper);

    expect(wrapper.emitted("update:open")).toBeUndefined();
    expect(wrapper.findComponent(VPopoverStub).props("open")).toBe(false);

    const clear = wrapper
      .findAll("button")
      .find((button) => button.text() === "Clear");
    const confirm = wrapper
      .findAll("button")
      .find((button) => button.text() === "Confirm");

    expect(clear?.attributes("disabled")).toBeDefined();
    expect(confirm?.attributes("disabled")).toBeDefined();
    expect(clear?.classes()).toContain("disabled:opacity-disabled");
    expect(confirm?.classes()).toContain("disabled:opacity-disabled");

    await clear?.trigger("click");
    await confirm?.trigger("click");
    await wrapper.get(cellSelector("2026-11-15")).trigger("click");
    wrapper
      .findComponent(DateTimePickerPanel)
      .vm.$emit("update:modelValue", "2026-11-15T09:30");
    await nextTick();

    expect(wrapper.emitted("update:modelValue")).toBeUndefined();
    expect(wrapper.emitted("update:open")).toBeUndefined();
  });

  it("allows opening but blocks datetime changes when readonly", async () => {
    const wrapper = mount(VDatePickerDropdown, {
      props: {
        mode: "datetime",
        modelValue: "2026-11-10T09:30",
        defaultPickerValue: "2026-11-01",
        readonly: true,
      },
      global,
    });

    await openDropdown(wrapper);

    expect(wrapper.emitted("update:open")?.[0]).toEqual([true]);
    expect(wrapper.findComponent(VPopoverStub).props("open")).toBe(true);
    expect(wrapper.findComponent(DateTimePickerPanel).props("readonly")).toBe(
      true
    );

    const clear = wrapper
      .findAll("button")
      .find((button) => button.text() === "Clear");
    const confirm = wrapper
      .findAll("button")
      .find((button) => button.text() === "Confirm");

    expect(clear?.attributes("disabled")).toBeDefined();
    expect(confirm?.attributes("disabled")).toBeDefined();
    expect(clear?.classes()).toContain("disabled:opacity-disabled");
    expect(confirm?.classes()).toContain("disabled:opacity-disabled");

    await clear?.trigger("click");
    await confirm?.trigger("click");
    await wrapper.get(cellSelector("2026-11-15")).trigger("click");
    wrapper
      .findComponent(DateTimePickerPanel)
      .vm.$emit("update:modelValue", "2026-11-15T09:30");
    await nextTick();

    expect(wrapper.emitted("update:modelValue")).toBeUndefined();
    expect(wrapper.emitted("update:open")).toEqual([[true]]);
  });

  it("clears a datetime draft before confirming", async () => {
    const wrapper = mount(VDatePickerDropdown, {
      props: {
        mode: "datetime",
        modelValue: "2026-11-10T09:30",
        defaultPickerValue: "2026-11-01",
      },
      global,
    });

    await openDropdown(wrapper);

    const clear = wrapper
      .findAll("button")
      .find((button) => button.text() === "Clear");

    expect(clear?.attributes("disabled")).toBeUndefined();
    await clear?.trigger("click");

    expect(wrapper.emitted("update:modelValue")).toBeUndefined();

    const confirm = wrapper
      .findAll("button")
      .find((button) => button.text() === "Confirm");

    await confirm?.trigger("click");

    expect(wrapper.emitted("update:modelValue")?.[0]).toEqual([undefined]);
  });

  it("keeps the panel open when the controlled parent rejects closing", async () => {
    const wrapper = mount(VDatePickerDropdown, {
      props: {
        open: true,
        modelValue: "2026-11-10",
        defaultPickerValue: "2026-11-01",
      },
      global,
    });

    await nextTick();
    expect(wrapper.findComponent(VPopoverStub).props("open")).toBe(true);

    await wrapper.get(cellSelector("2026-11-15")).trigger("click");
    await nextTick();

    expect(wrapper.emitted("update:open")?.at(-1)).toEqual([false]);
    expect(wrapper.findComponent(VPopoverStub).props("open")).toBe(true);
  });
});

describe("DateRangePickerDropdown", () => {
  it("only commits a complete date range and closes", async () => {
    const wrapper = mount(VDateRangePickerDropdown, {
      props: { defaultPickerValue: "2026-11-01" },
      global,
    });

    await openDropdown(wrapper);
    await wrapper.get(cellSelector("2026-11-10")).trigger("click");
    await nextTick();

    expect(wrapper.emitted("update:modelValue")).toBeUndefined();

    await wrapper.get(cellSelector("2026-11-15")).trigger("mouseenter");
    await wrapper.get(cellSelector("2026-11-15")).trigger("click");

    expect(wrapper.emitted("update:modelValue")?.[0]).toEqual([
      { start: "2026-11-10", end: "2026-11-15" },
    ]);
    expect(wrapper.emitted("select")?.[0]).toEqual([
      { start: "2026-11-10", end: "2026-11-15" },
    ]);
    expect(wrapper.emitted("update:open")?.at(-1)).toEqual([false]);
  });

  it("keeps a partial datetime range in a draft until confirmed", async () => {
    const wrapper = mount(VDateRangePickerDropdown, {
      props: {
        mode: "datetime-range",
        defaultPickerValue: "2026-11-01",
        defaultStartTime: "08:00",
        defaultEndTime: "18:00",
      },
      global,
    });

    await openDropdown(wrapper);
    await wrapper.get(cellSelector("2026-11-10")).trigger("click");
    await nextTick();

    const confirm = wrapper
      .findAll("button")
      .find((button) => button.text() === "Confirm");

    expect(confirm?.attributes("disabled")).toBeDefined();
    expect(wrapper.emitted("update:modelValue")).toBeUndefined();

    await confirm?.trigger("click");
    expect(wrapper.emitted("update:modelValue")).toBeUndefined();

    await openDropdown(wrapper);
    await wrapper.get(cellSelector("2026-11-15")).trigger("mouseenter");
    await wrapper.get(cellSelector("2026-11-15")).trigger("click");
    await nextTick();

    const updatedConfirm = wrapper
      .findAll("button")
      .find((button) => button.text() === "Confirm");

    expect(updatedConfirm?.attributes("disabled")).toBeUndefined();
    await updatedConfirm?.trigger("click");

    expect(wrapper.emitted("update:modelValue")?.[0]).toEqual([
      { start: "2026-11-10T08:00", end: "2026-11-15T18:00" },
    ]);
  });

  it("blocks presets, footer actions and panel updates when disabled", async () => {
    const wrapper = mount(VDateRangePickerDropdown, {
      props: {
        mode: "datetime-range",
        modelValue: { start: "2026-11-10T08:00", end: "2026-11-15T18:00" },
        defaultPickerValue: "2026-11-01",
        presets: [
          {
            label: "This week",
            value: { start: "2026-11-10", end: "2026-11-15" },
          },
        ],
        disabled: true,
      },
      global,
    });

    await openDropdown(wrapper);

    expect(wrapper.emitted("update:open")).toBeUndefined();
    expect(wrapper.findComponent(VPopoverStub).props("open")).toBe(false);

    const preset = wrapper
      .findAll("button")
      .find((button) => button.text() === "This week");
    const clear = wrapper
      .findAll("button")
      .find((button) => button.text() === "Clear");
    const confirm = wrapper
      .findAll("button")
      .find((button) => button.text() === "Confirm");

    expect(preset?.attributes("disabled")).toBeDefined();
    expect(clear?.attributes("disabled")).toBeDefined();
    expect(confirm?.attributes("disabled")).toBeDefined();
    expect(clear?.classes()).toContain("disabled:opacity-disabled");

    await preset?.trigger("click");
    await clear?.trigger("click");
    await confirm?.trigger("click");
    await wrapper.get(cellSelector("2026-11-16")).trigger("click");
    wrapper
      .findComponent(PresetList)
      .vm.$emit("select", { start: "2026-11-01", end: "2026-11-19" });
    wrapper
      .findComponent(DateTimeRangePickerPanel)
      .vm.$emit("update:modelValue", {
        start: "2026-11-01T08:00",
        end: "2026-11-19T18:00",
      });
    await nextTick();

    expect(wrapper.emitted("update:modelValue")).toBeUndefined();
    expect(wrapper.emitted("select")).toBeUndefined();
    expect(wrapper.emitted("update:open")).toBeUndefined();
  });

  it("allows opening but blocks presets, footer actions and panel updates when readonly", async () => {
    const wrapper = mount(VDateRangePickerDropdown, {
      props: {
        mode: "datetime-range",
        modelValue: { start: "2026-11-10T08:00", end: "2026-11-15T18:00" },
        defaultPickerValue: "2026-11-01",
        presets: [
          {
            label: "This week",
            value: { start: "2026-11-10", end: "2026-11-15" },
          },
        ],
        readonly: true,
      },
      global,
    });

    await openDropdown(wrapper);

    expect(wrapper.emitted("update:open")?.[0]).toEqual([true]);
    expect(wrapper.findComponent(VPopoverStub).props("open")).toBe(true);
    expect(
      wrapper.findComponent(DateTimeRangePickerPanel).props("readonly")
    ).toBe(true);

    const preset = wrapper
      .findAll("button")
      .find((button) => button.text() === "This week");
    const clear = wrapper
      .findAll("button")
      .find((button) => button.text() === "Clear");
    const confirm = wrapper
      .findAll("button")
      .find((button) => button.text() === "Confirm");

    expect(preset?.attributes("disabled")).toBeDefined();
    expect(clear?.attributes("disabled")).toBeDefined();
    expect(confirm?.attributes("disabled")).toBeDefined();
    expect(clear?.classes()).toContain("disabled:opacity-disabled");

    await preset?.trigger("click");
    await clear?.trigger("click");
    await confirm?.trigger("click");
    await wrapper.get(cellSelector("2026-11-16")).trigger("click");
    wrapper
      .findComponent(DateTimeRangePickerPanel)
      .vm.$emit("update:modelValue", {
        start: "2026-11-01T08:00",
        end: "2026-11-19T18:00",
      });
    await nextTick();

    expect(wrapper.emitted("update:modelValue")).toBeUndefined();
    expect(wrapper.emitted("select")).toBeUndefined();
    expect(wrapper.emitted("update:open")).toEqual([[true]]);
  });

  it("clears a datetime range draft before confirming", async () => {
    const wrapper = mount(VDateRangePickerDropdown, {
      props: {
        mode: "datetime-range",
        modelValue: { start: "2026-11-10T08:00", end: "2026-11-15T18:00" },
        defaultPickerValue: "2026-11-01",
      },
      global,
    });

    await openDropdown(wrapper);

    const clear = wrapper
      .findAll("button")
      .find((button) => button.text() === "Clear");

    await clear?.trigger("click");

    expect(wrapper.emitted("update:modelValue")).toBeUndefined();

    const confirm = wrapper
      .findAll("button")
      .find((button) => button.text() === "Confirm");

    expect(confirm?.attributes("disabled")).toBeUndefined();
    await confirm?.trigger("click");

    expect(wrapper.emitted("update:modelValue")?.[0]).toEqual([undefined]);
  });

  it("keeps the panel open when the controlled parent rejects closing", async () => {
    const wrapper = mount(VDateRangePickerDropdown, {
      props: {
        open: true,
        defaultPickerValue: "2026-11-01",
      },
      global,
    });

    await nextTick();
    expect(wrapper.findComponent(VPopoverStub).props("open")).toBe(true);

    await wrapper.get(cellSelector("2026-11-10")).trigger("click");
    await nextTick();
    await wrapper.get(cellSelector("2026-11-15")).trigger("mouseenter");
    await wrapper.get(cellSelector("2026-11-15")).trigger("click");
    await nextTick();

    expect(wrapper.emitted("update:modelValue")?.[0]).toEqual([
      { start: "2026-11-10", end: "2026-11-15" },
    ]);
    expect(wrapper.emitted("update:open")?.at(-1)).toEqual([false]);
    expect(wrapper.findComponent(VPopoverStub).props("open")).toBe(true);
  });
});

describe("FilterDateRangeDropdown", () => {
  function mountFilter(
    initial?: DateRangeValue,
    props: Record<string, unknown> = {}
  ) {
    const value = ref<DateRangeValue | undefined>(initial);

    const Host = defineComponent({
      setup() {
        return () =>
          h(
            VFilterBar,
            { mode: "inline" },
            {
              default: () => [
                h(VFilterDateRangeDropdown, {
                  label: "Created at",
                  modelValue: value.value,
                  "onUpdate:modelValue": (next?: DateRangeValue) => {
                    value.value = next;
                  },
                  defaultPickerValue: "2026-11-01",
                  ...props,
                }),
              ],
            }
          );
      },
    });

    const wrapper = mount(Host, { global });

    return { wrapper, value };
  }

  it("renders the label and the selected range", () => {
    const { wrapper } = mountFilter({
      start: "2026-11-01",
      end: "2026-11-19",
    });

    const trigger = wrapper.get('button[aria-haspopup="dialog"]');

    expect(trigger.text()).toContain("Created at");
    expect(trigger.text()).not.toContain(":");
    expect(trigger.get("[data-filter-trigger-value]").text()).toBe(
      "2026-11-01 ~ 2026-11-19"
    );
  });

  it("updates the value after a complete range and closes", async () => {
    const { wrapper, value } = mountFilter();

    await openDropdown(wrapper);
    await wrapper.get(cellSelector("2026-11-10")).trigger("click");
    await nextTick();
    await wrapper.get(cellSelector("2026-11-15")).trigger("mouseenter");
    await wrapper.get(cellSelector("2026-11-15")).trigger("click");

    expect(value.value).toEqual({
      start: "2026-11-10",
      end: "2026-11-15",
    });
  });

  it("registers with the filter bar and is cleared with it", async () => {
    const { wrapper, value } = mountFilter({
      start: "2026-11-01",
      end: "2026-11-19",
    });

    await nextTick();

    const clearButton = wrapper.get('button[aria-label="Reset filters"]');
    expect(clearButton.exists()).toBe(true);

    await clearButton.trigger("click");
    expect(value.value).toBeUndefined();
  });

  it("does not emit when a partial range is discarded", async () => {
    const onChange = vi.fn();
    const wrapper = mount(VFilterDateRangeDropdown, {
      props: {
        label: "Created at",
        defaultPickerValue: "2026-11-01",
        "onUpdate:modelValue": onChange,
      },
      global,
    });

    await openDropdown(wrapper);
    await wrapper.get(cellSelector("2026-11-10")).trigger("click");
    await nextTick();

    wrapper.findComponent(VPopoverStub).vm.$emit("update:open", false);
    await nextTick();
    await openDropdown(wrapper);

    expect(onChange).not.toHaveBeenCalled();
  });

  it("disables the trigger and blocks clearing when disabled", async () => {
    const { wrapper, value } = mountFilter(
      { start: "2026-11-01", end: "2026-11-19" },
      { mode: "datetime-range", disabled: true }
    );

    const trigger = wrapper.get('button[aria-haspopup="dialog"]');

    expect(trigger.attributes("disabled")).toBeDefined();

    await openDropdown(wrapper);
    expect(wrapper.findComponent(VPopoverStub).props("open")).toBe(false);

    const reset = wrapper.get('button[aria-label="Reset filters"]');
    expect(reset.attributes("disabled")).toBeDefined();
    await reset.trigger("click");

    const clear = wrapper
      .findAll("button")
      .find((button) => button.text() === "Clear");
    const confirm = wrapper
      .findAll("button")
      .find((button) => button.text() === "Confirm");

    expect(clear?.attributes("disabled")).toBeDefined();
    expect(confirm?.attributes("disabled")).toBeDefined();

    await clear?.trigger("click");
    await confirm?.trigger("click");

    expect(value.value).toEqual({ start: "2026-11-01", end: "2026-11-19" });
  });

  it("opens but blocks presets, calendar and clearing when readonly", async () => {
    const { wrapper, value } = mountFilter(
      { start: "2026-11-01", end: "2026-11-19" },
      {
        readonly: true,
        presets: [
          {
            label: "This week",
            value: { start: "2026-11-10", end: "2026-11-15" },
          },
        ],
      }
    );

    const trigger = wrapper.get('button[aria-haspopup="dialog"]');

    expect(trigger.attributes("disabled")).toBeUndefined();

    await openDropdown(wrapper);
    expect(wrapper.findComponent(VPopoverStub).props("open")).toBe(true);

    const preset = wrapper
      .findAll("button")
      .find((button) => button.text() === "This week");

    expect(preset?.attributes("disabled")).toBeDefined();

    await preset?.trigger("click");
    await wrapper.get(cellSelector("2026-11-20")).trigger("click");

    const reset = wrapper.get('button[aria-label="Reset filters"]');
    expect(reset.attributes("disabled")).toBeDefined();
    await reset.trigger("click");
    wrapper.findComponent(VFilterDateRangeDropdown).vm.clear();

    expect(value.value).toEqual({ start: "2026-11-01", end: "2026-11-19" });
  });

  it("disables datetime footer actions when readonly", async () => {
    const { wrapper, value } = mountFilter(
      { start: "2026-11-01T08:00", end: "2026-11-19T18:00" },
      { mode: "datetime-range", readonly: true }
    );

    const clear = wrapper
      .findAll("button")
      .find((button) => button.text() === "Clear");
    const confirm = wrapper
      .findAll("button")
      .find((button) => button.text() === "Confirm");

    expect(clear?.attributes("disabled")).toBeDefined();
    expect(confirm?.attributes("disabled")).toBeDefined();

    await clear?.trigger("click");
    await confirm?.trigger("click");

    expect(value.value).toEqual({
      start: "2026-11-01T08:00",
      end: "2026-11-19T18:00",
    });
  });
});

describe("FilterDateRangeOptions", () => {
  function mountOptions(props: Record<string, unknown> = {}) {
    return mount(FilterDateRangeOptions, {
      props: {
        modelValue: { start: "2026-11-10T08:00", end: "2026-11-15T18:00" },
        mode: "datetime-range",
        ...props,
      },
    });
  }

  it.each(["disabled", "readonly"] as const)(
    "disables footer actions and blocks updates when %s",
    async (lock) => {
      const wrapper = mountOptions(lockProps(lock));

      const clear = wrapper
        .findAll("button")
        .find((button) => button.text() === "Clear");
      const confirm = wrapper
        .findAll("button")
        .find((button) => button.text() === "Confirm");

      expect(clear?.attributes("disabled")).toBeDefined();
      expect(confirm?.attributes("disabled")).toBeDefined();
      expect(clear?.classes()).toContain("disabled:opacity-disabled");
      expect(confirm?.classes()).toContain("disabled:opacity-disabled");

      await clear?.trigger("click");
      await confirm?.trigger("click");
      wrapper
        .findComponent(DateTimeRangePickerPanel)
        .vm.$emit("update:modelValue", {
          start: "2026-11-01T08:00",
          end: "2026-11-19T18:00",
        });
      await nextTick();

      expect(wrapper.emitted("update:modelValue")).toBeUndefined();
    }
  );

  it("clears and confirms a datetime range in normal state", async () => {
    const wrapper = mountOptions();

    const clear = wrapper
      .findAll("button")
      .find((button) => button.text() === "Clear");
    const confirm = wrapper
      .findAll("button")
      .find((button) => button.text() === "Confirm");

    expect(clear?.attributes("disabled")).toBeUndefined();
    expect(confirm?.attributes("disabled")).toBeUndefined();

    await clear?.trigger("click");
    await confirm?.trigger("click");

    expect(wrapper.emitted("update:modelValue")?.[0]).toEqual([undefined]);
  });

  it("keeps confirm disabled and blocks partial confirmation", async () => {
    const wrapper = mountOptions({
      modelValue: { start: "2026-11-10T08:00" },
    });

    const confirm = wrapper
      .findAll("button")
      .find((button) => button.text() === "Confirm");

    expect(confirm?.attributes("disabled")).toBeDefined();

    await confirm?.trigger("click");

    expect(wrapper.emitted("update:modelValue")).toBeUndefined();
  });
});

describe("DropdownShell", () => {
  function mountShell(props: Record<string, unknown> = {}) {
    return mount(DropdownShell, {
      props,
      global,
      slots: {
        default: `<button type="button" data-testid="shell-trigger">Open</button>`,
        panel: `<div data-testid="shell-panel">Panel</div>`,
      },
    });
  }

  it("stays closed when the controlled parent rejects opening", async () => {
    const wrapper = mountShell({ open: false });
    await nextTick();

    (wrapper.vm as unknown as { show: () => void }).show();
    await nextTick();

    expect(wrapper.emitted("update:open")?.at(-1)).toEqual([true]);
    expect(wrapper.findComponent(VPopoverStub).props("open")).toBe(false);
  });

  it("stays open when the controlled parent rejects closing", async () => {
    const wrapper = mountShell({ open: true });
    await nextTick();

    (wrapper.vm as unknown as { hide: () => void }).hide();
    await nextTick();

    expect(wrapper.emitted("update:open")?.at(-1)).toEqual([false]);
    expect(wrapper.findComponent(VPopoverStub).props("open")).toBe(true);
  });

  it("still closes when uncontrolled", async () => {
    const wrapper = mountShell();
    await nextTick();

    (wrapper.vm as unknown as { show: () => void }).show();
    await nextTick();
    expect(wrapper.findComponent(VPopoverStub).props("open")).toBe(true);

    (wrapper.vm as unknown as { hide: () => void }).hide();
    await nextTick();
    expect(wrapper.findComponent(VPopoverStub).props("open")).toBe(false);
  });
});
