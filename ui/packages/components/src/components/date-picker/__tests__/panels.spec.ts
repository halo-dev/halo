/* eslint-disable vue/one-component-per-file -- Test-local host components keep the v-model flow isolated. */
import { CalendarDate } from "@internationalized/date";
import { mount } from "@vue/test-utils";
import { describe, expect, it, vi } from "vite-plus/test";
import { defineComponent, h, nextTick, ref } from "vue";
import {
  VDatePickerPanel,
  VDateTimePickerPanel,
  VDateTimeRangePickerPanel,
  VDateRangePickerPanel,
} from "..";
import CalendarView from "../CalendarView.vue";
import PresetList from "../PresetList.vue";
import RangeCalendarView from "../RangeCalendarView.vue";
import TimeField from "../TimeField.vue";
import type { DateRangeValue } from "../types";

function cellSelector(value: string) {
  return `[data-reka-calendar-cell-trigger][data-value="${value}"]`;
}

function lockProps(lock: "disabled" | "readonly") {
  return lock === "disabled" ? { disabled: true } : { readonly: true };
}

describe("PresetList", () => {
  it.each(["disabled", "readonly"] as const)(
    "disables preset buttons and ignores selection when %s",
    async (lock) => {
      const wrapper = mount(PresetList, {
        props: {
          presets: [
            {
              label: "Today",
              value: { start: "2026-11-19", end: "2026-11-19" },
            },
          ],
          ...lockProps(lock),
        },
      });

      const button = wrapper.get("button");

      expect(button.attributes("disabled")).toBeDefined();
      expect(button.classes()).toContain("disabled:opacity-disabled");

      await button.trigger("click");

      expect(wrapper.emitted("select")).toBeUndefined();
    }
  );
});

describe("CalendarView", () => {
  it.each(["disabled", "readonly"] as const)(
    "ignores date click and keyboard selection when %s",
    async (lock) => {
      const wrapper = mount(CalendarView, {
        props: {
          modelValue: new CalendarDate(2026, 11, 10),
          defaultPickerValue: "2026-11-01",
          ...lockProps(lock),
        },
      });

      const cell = wrapper.get(cellSelector("2026-11-15"));

      await cell.trigger("click");
      await cell.trigger("keydown", { key: "Enter" });

      expect(wrapper.emitted("update:modelValue")).toBeUndefined();
    }
  );

  it("keeps navigation enabled and marks readonly dates without hover affordance", async () => {
    const wrapper = mount(CalendarView, {
      props: {
        modelValue: new CalendarDate(2026, 11, 10),
        defaultPickerValue: "2026-11-01",
        readonly: true,
      },
    });

    const cell = wrapper.get(cellSelector("2026-11-15"));
    const next = wrapper.get('button[aria-label="Next page"]');

    expect(cell.classes()).toContain("cursor-default");
    expect(cell.classes()).not.toContain("hover:bg-surface-hover");
    expect(
      wrapper.get('[role="application"]').element.parentElement?.className
    ).toContain("bg-surface-muted/50");
    expect(next.attributes("disabled")).toBeUndefined();

    const before = wrapper.text();
    await next.trigger("click");

    expect(wrapper.text()).not.toBe(before);
    expect(wrapper.emitted("update:modelValue")).toBeUndefined();
  });

  it("does not apply the readonly surface when disabled", () => {
    const wrapper = mount(CalendarView, {
      props: {
        modelValue: new CalendarDate(2026, 11, 10),
        defaultPickerValue: "2026-11-01",
        disabled: true,
        readonly: true,
      },
    });

    expect(
      wrapper.get('[role="application"]').element.parentElement?.className
    ).not.toContain("bg-surface-muted/50");
    expect(
      wrapper.get('button[aria-label="Next page"]').attributes("disabled")
    ).toBeDefined();
  });
});

describe("RangeCalendarView", () => {
  it.each(["disabled", "readonly"] as const)(
    "ignores date click and keyboard selection when %s",
    async (lock) => {
      const wrapper = mount(RangeCalendarView, {
        props: {
          modelValue: {
            start: new CalendarDate(2026, 11, 10),
            end: new CalendarDate(2026, 11, 15),
          },
          defaultPickerValue: "2026-11-01",
          ...lockProps(lock),
        },
      });

      const cell = wrapper.get(cellSelector("2026-11-16"));

      await cell.trigger("click");
      await cell.trigger("keydown", { key: "Enter" });

      expect(wrapper.emitted("update:modelValue")).toBeUndefined();
    }
  );

  it("keeps navigation enabled and removes hover highlights when readonly", async () => {
    const wrapper = mount(RangeCalendarView, {
      props: {
        modelValue: {
          start: new CalendarDate(2026, 11, 10),
          end: new CalendarDate(2026, 11, 15),
        },
        defaultPickerValue: "2026-11-01",
        readonly: true,
      },
    });

    const text = wrapper.text();
    const cell = wrapper.get(cellSelector("2026-11-12"));
    const next = wrapper.get('button[aria-label="Next page"]');

    expect(cell.classes()).toContain("cursor-default");
    expect(cell.classes()).not.toContain("hover:bg-surface-hover");
    expect(cell.classes()).not.toContain(
      "[&[data-highlighted]:not([data-selected])]:bg-primary/10"
    );
    expect(
      wrapper.get('[role="application"]').element.parentElement?.className
    ).toContain("bg-surface-muted/50");
    expect(next.attributes("disabled")).toBeUndefined();

    await next.trigger("click");

    expect(wrapper.text()).not.toBe(text);
    expect(wrapper.emitted("update:modelValue")).toBeUndefined();
  });
});

describe("TimeField", () => {
  it.each(["disabled", "readonly"] as const)(
    "ignores keyboard input when %s",
    async (lock) => {
      const wrapper = mount(TimeField, {
        props: {
          modelValue: "09:30",
          ...lockProps(lock),
        },
      });

      const hourSegment = wrapper.get('[data-reka-time-field-segment="hour"]');

      expect(hourSegment.attributes("contenteditable")).toBe("false");

      if (lock === "disabled") {
        expect(hourSegment.attributes("aria-disabled")).toBe("true");
        expect(wrapper.classes()).toContain("cursor-not-allowed");
        expect(wrapper.classes()).toContain("opacity-60");
      } else {
        expect(hourSegment.attributes("aria-readonly")).toBe("true");
        expect(wrapper.classes()).toContain("cursor-default");
        expect(wrapper.classes()).toContain("bg-surface-muted/50");
        expect(wrapper.classes()).not.toContain("opacity-60");
      }

      await hourSegment.trigger("keydown", { key: "ArrowUp" });

      expect(wrapper.emitted("update:modelValue")).toBeUndefined();
    }
  );

  it("emits keyboard changes when enabled", async () => {
    const wrapper = mount(TimeField, {
      props: { modelValue: "09:30" },
    });

    await wrapper
      .get('[data-reka-time-field-segment="hour"]')
      .trigger("keydown", { key: "ArrowUp" });

    expect(wrapper.emitted("update:modelValue")?.[0]).toEqual(["10:30"]);
  });
});

describe("DatePickerPanel", () => {
  it("emits YYYY-MM-DD when a date is selected", async () => {
    const wrapper = mount(VDatePickerPanel, {
      props: {
        modelValue: "2026-11-10",
        defaultPickerValue: "2026-11-01",
      },
    });

    await wrapper.get(cellSelector("2026-11-15")).trigger("click");

    expect(wrapper.emitted("update:modelValue")?.[0]).toEqual(["2026-11-15"]);
  });

  it("forwards min and max values as disabled dates", () => {
    const wrapper = mount(VDatePickerPanel, {
      props: {
        defaultPickerValue: "2026-11-01",
        minValue: "2026-11-10",
        maxValue: "2026-11-20",
      },
    });

    expect(wrapper.get(cellSelector("2026-11-09")).attributes()).toHaveProperty(
      "data-disabled"
    );
    expect(wrapper.get(cellSelector("2026-11-21")).attributes()).toHaveProperty(
      "data-disabled"
    );
    expect(
      wrapper.get(cellSelector("2026-11-15")).attributes()
    ).not.toHaveProperty("data-disabled");
  });

  it("passes YYYY-MM-DD to isDateDisabled", () => {
    const isDateDisabled = vi.fn((date: string) => date === "2026-11-15");

    const wrapper = mount(VDatePickerPanel, {
      props: {
        defaultPickerValue: "2026-11-01",
        isDateDisabled,
      },
    });

    expect(isDateDisabled).toHaveBeenCalledWith("2026-11-15");
    expect(wrapper.get(cellSelector("2026-11-15")).attributes()).toHaveProperty(
      "data-disabled"
    );
  });

  it("keeps the selected day highlighted on hover", () => {
    const wrapper = mount(VDatePickerPanel, {
      props: {
        modelValue: "2026-11-10",
        defaultPickerValue: "2026-11-01",
      },
    });

    expect(wrapper.get(cellSelector("2026-11-10")).classes()).toContain(
      "data-[selected]:hover:bg-primary"
    );
  });

  it.each(["disabled", "readonly"] as const)(
    "blocks date selection by click, keyboard and child update when %s",
    async (lock) => {
      const wrapper = mount(VDatePickerPanel, {
        props: {
          modelValue: "2026-11-10",
          defaultPickerValue: "2026-11-01",
          ...lockProps(lock),
        },
      });

      const cell = wrapper.get(cellSelector("2026-11-15"));

      await cell.trigger("click");
      await cell.trigger("keydown", { key: "Enter" });
      wrapper
        .findComponent(CalendarView)
        .vm.$emit("update:modelValue", new CalendarDate(2026, 11, 15));
      await nextTick();

      expect(wrapper.emitted("update:modelValue")).toBeUndefined();
    }
  );
});

describe("DateRangePickerPanel", () => {
  it("emits one endpoint after the first click and the full range after the second", async () => {
    const value = ref<DateRangeValue>();
    const wrapper = mount(
      defineComponent({
        setup() {
          return () =>
            h(VDateRangePickerPanel, {
              modelValue: value.value,
              "onUpdate:modelValue": (next: DateRangeValue | undefined) => {
                value.value = next;
              },
              defaultPickerValue: "2026-11-01",
            });
        },
      })
    );

    await wrapper.get(cellSelector("2026-11-10")).trigger("click");
    await wrapper.vm.$nextTick();
    expect(value.value).toEqual({ start: "2026-11-10" });

    await wrapper.get(cellSelector("2026-11-15")).trigger("mouseenter");
    await wrapper.get(cellSelector("2026-11-15")).trigger("click");
    expect(value.value).toEqual({
      start: "2026-11-10",
      end: "2026-11-15",
    });
  });

  it("applies presets and supports only one endpoint", async () => {
    const wrapper = mount(VDateRangePickerPanel, {
      props: {
        defaultPickerValue: "2026-11-01",
        presets: [
          { label: "Only start", value: { start: "2026-11-05" } },
          {
            label: "Full range",
            value: () => ({ start: "2026-11-01", end: "2026-11-19" }),
          },
        ],
      },
    });

    await wrapper.get("button").trigger("click");
    expect(wrapper.emitted("update:modelValue")?.[0]).toEqual([
      { start: "2026-11-05" },
    ]);

    const buttons = wrapper.findAll("button");
    await buttons[1].trigger("click");
    expect(wrapper.emitted("update:modelValue")?.[1]).toEqual([
      { start: "2026-11-01", end: "2026-11-19" },
    ]);
  });

  it("keeps selected range days highlighted on hover", () => {
    const wrapper = mount(VDateRangePickerPanel, {
      props: {
        modelValue: { start: "2026-11-10", end: "2026-11-15" },
        defaultPickerValue: "2026-11-01",
      },
    });

    expect(wrapper.get(cellSelector("2026-11-10")).classes()).toContain(
      "data-[selection-start]:hover:!bg-primary"
    );
    expect(wrapper.get(cellSelector("2026-11-10")).classes()).toContain(
      "data-[selection-start]:!bg-primary"
    );
    expect(wrapper.get(cellSelector("2026-11-12")).classes()).toContain(
      "data-[selected]:hover:bg-primary/30"
    );
    expect(wrapper.get(cellSelector("2026-11-12")).classes()).toContain(
      "[&[data-highlighted]:not([data-selected])]:bg-primary/10"
    );
    expect(wrapper.get(cellSelector("2026-11-15")).classes()).toContain(
      "data-[selection-end]:hover:!bg-primary"
    );
    expect(wrapper.get(cellSelector("2026-11-15")).classes()).toContain(
      "data-[selection-end]:!bg-primary"
    );
  });

  it.each(["disabled", "readonly"] as const)(
    "blocks presets, calendar and child updates when %s",
    async (lock) => {
      const wrapper = mount(VDateRangePickerPanel, {
        props: {
          modelValue: { start: "2026-11-10", end: "2026-11-15" },
          defaultPickerValue: "2026-11-01",
          presets: [
            {
              label: "Full range",
              value: { start: "2026-11-01", end: "2026-11-19" },
            },
          ],
          ...lockProps(lock),
        },
      });

      const presetButton = wrapper
        .findAll("button")
        .find((button) => button.text() === "Full range");

      expect(presetButton?.attributes("disabled")).toBeDefined();
      expect(presetButton?.classes()).toContain("disabled:opacity-disabled");

      await presetButton?.trigger("click");

      const cell = wrapper.get(cellSelector("2026-11-16"));

      await cell.trigger("click");
      await cell.trigger("keydown", { key: "Enter" });
      wrapper
        .findComponent(PresetList)
        .vm.$emit("select", { start: "2026-11-01", end: "2026-11-19" });
      wrapper.findComponent(RangeCalendarView).vm.$emit("update:modelValue", {
        start: new CalendarDate(2026, 11, 1),
        end: new CalendarDate(2026, 11, 19),
      });
      await nextTick();

      expect(wrapper.emitted("update:modelValue")).toBeUndefined();
    }
  );
});

describe("DateTimePickerPanel", () => {
  it("keeps the time when a date is selected", async () => {
    const wrapper = mount(VDateTimePickerPanel, {
      props: {
        modelValue: "2026-11-10T09:30",
        defaultPickerValue: "2026-11-01",
      },
    });

    await wrapper.get(cellSelector("2026-11-15")).trigger("click");

    expect(wrapper.emitted("update:modelValue")?.[0]).toEqual([
      "2026-11-15T09:30",
    ]);
  });

  it("does not emit when the time changes without a date", async () => {
    const wrapper = mount(VDateTimePickerPanel, {
      props: {
        defaultPickerValue: "2026-11-01",
      },
    });

    const timeField = wrapper.findComponent(TimeField);
    timeField.vm.$emit("update:modelValue", "10:45");
    await wrapper.vm.$nextTick();

    expect(wrapper.emitted("update:modelValue")).toBeUndefined();

    await wrapper.get(cellSelector("2026-11-15")).trigger("click");
    expect(wrapper.emitted("update:modelValue")?.[0]).toEqual([
      "2026-11-15T10:45",
    ]);
  });

  it("emits when the time changes with an existing date", async () => {
    const wrapper = mount(VDateTimePickerPanel, {
      props: {
        modelValue: "2026-11-10T09:30",
        defaultPickerValue: "2026-11-01",
      },
    });

    wrapper.findComponent(TimeField).vm.$emit("update:modelValue", "10:45");
    await nextTick();

    expect(wrapper.emitted("update:modelValue")?.[0]).toEqual([
      "2026-11-10T10:45",
    ]);
  });

  it.each(["disabled", "readonly"] as const)(
    "blocks date and time updates when %s",
    async (lock) => {
      const wrapper = mount(VDateTimePickerPanel, {
        props: {
          modelValue: "2026-11-10T09:30",
          defaultPickerValue: "2026-11-01",
          ...lockProps(lock),
        },
      });

      const cell = wrapper.get(cellSelector("2026-11-15"));

      await cell.trigger("click");
      await cell.trigger("keydown", { key: "Enter" });

      const timeField = wrapper.findComponent(TimeField);

      expect(timeField.props("disabled")).toBe(lock === "disabled");
      expect(timeField.props("readonly")).toBe(lock === "readonly");

      timeField.vm.$emit("update:modelValue", "10:45");
      wrapper
        .findComponent(CalendarView)
        .vm.$emit("update:modelValue", new CalendarDate(2026, 11, 15));
      await nextTick();

      expect(wrapper.emitted("update:modelValue")).toBeUndefined();
    }
  );
});

describe("DateTimeRangePickerPanel", () => {
  it("uses the configured default times for new endpoints", async () => {
    const value = ref<DateRangeValue>();
    const wrapper = mount(
      defineComponent({
        setup() {
          return () =>
            h(VDateTimeRangePickerPanel, {
              modelValue: value.value,
              "onUpdate:modelValue": (next: DateRangeValue | undefined) => {
                value.value = next;
              },
              defaultPickerValue: "2026-11-01",
              defaultStartTime: "08:00",
              defaultEndTime: "18:00",
            });
        },
      })
    );

    await wrapper.get(cellSelector("2026-11-10")).trigger("click");
    await wrapper.vm.$nextTick();
    expect(value.value).toEqual({ start: "2026-11-10T08:00" });

    await wrapper.get(cellSelector("2026-11-15")).trigger("mouseenter");
    await wrapper.get(cellSelector("2026-11-15")).trigger("click");
    expect(value.value).toEqual({
      start: "2026-11-10T08:00",
      end: "2026-11-15T18:00",
    });
  });

  it("updates the time of an existing endpoint", async () => {
    const wrapper = mount(VDateTimeRangePickerPanel, {
      props: {
        modelValue: { start: "2026-11-10T08:00" },
        defaultPickerValue: "2026-11-01",
      },
    });

    const timeFields = wrapper.findAllComponents(TimeField);
    expect(timeFields).toHaveLength(2);
    expect(timeFields[1].props("disabled")).toBe(true);

    timeFields[0].vm.$emit("update:modelValue", "09:30");
    await wrapper.vm.$nextTick();

    expect(wrapper.emitted("update:modelValue")?.[0]).toEqual([
      { start: "2026-11-10T09:30" },
    ]);
  });

  it("applies presets in normal state", async () => {
    const wrapper = mount(VDateTimeRangePickerPanel, {
      props: {
        defaultPickerValue: "2026-11-01",
        defaultStartTime: "08:00",
        defaultEndTime: "18:00",
        presets: [
          {
            label: "This week",
            value: { start: "2026-11-10", end: "2026-11-15" },
          },
        ],
      },
    });

    await wrapper
      .findAll("button")
      .find((button) => button.text() === "This week")
      ?.trigger("click");

    expect(wrapper.emitted("update:modelValue")?.[0]).toEqual([
      { start: "2026-11-10T08:00", end: "2026-11-15T18:00" },
    ]);
  });

  it.each(["disabled", "readonly"] as const)(
    "blocks presets, dates, times and child updates when %s",
    async (lock) => {
      const wrapper = mount(VDateTimeRangePickerPanel, {
        props: {
          modelValue: { start: "2026-11-10T08:00", end: "2026-11-15T18:00" },
          defaultPickerValue: "2026-11-01",
          presets: [
            {
              label: "This week",
              value: { start: "2026-11-10", end: "2026-11-15" },
            },
          ],
          ...lockProps(lock),
        },
      });

      const presetButton = wrapper
        .findAll("button")
        .find((button) => button.text() === "This week");

      expect(presetButton?.attributes("disabled")).toBeDefined();

      await presetButton?.trigger("click");

      const cell = wrapper.get(cellSelector("2026-11-16"));

      await cell.trigger("click");
      await cell.trigger("keydown", { key: "Enter" });

      const timeFields = wrapper.findAllComponents(TimeField);

      expect(timeFields).toHaveLength(2);
      expect(timeFields[0].props("disabled")).toBe(lock === "disabled");
      expect(timeFields[0].props("readonly")).toBe(lock === "readonly");
      expect(timeFields[1].props("disabled")).toBe(lock === "disabled");
      expect(timeFields[1].props("readonly")).toBe(lock === "readonly");

      timeFields[0].vm.$emit("update:modelValue", "09:30");
      timeFields[1].vm.$emit("update:modelValue", "19:30");
      wrapper
        .findComponent(PresetList)
        .vm.$emit("select", { start: "2026-11-01", end: "2026-11-19" });
      wrapper.findComponent(RangeCalendarView).vm.$emit("update:modelValue", {
        start: new CalendarDate(2026, 11, 1),
        end: new CalendarDate(2026, 11, 19),
      });
      await nextTick();

      expect(wrapper.emitted("update:modelValue")).toBeUndefined();
    }
  );
});
