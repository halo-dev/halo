/* eslint-disable vue/require-default-prop -- Test stub props mirror the dropdown without defaults. */
/* eslint-disable vue/one-component-per-file -- Test-local stub and FormKit host keep the integration isolated. */
import { createNode } from "@formkit/core";
import { initialValue } from "@formkit/inputs";
import { bindings, defaultConfig, plugin as formKitPlugin } from "@formkit/vue";
import { flushPromises, mount } from "@vue/test-utils";
import { describe, expect, it, vi } from "vite-plus/test";
import { defineComponent, h, nextTick, reactive } from "vue";
import { createI18n } from "vue-i18n";
import DatePickerTrigger from "../datepicker/DatePickerTrigger.vue";
import { datetimepicker } from "../datetimepicker";
import DatetimepickerInput from "../datetimepicker/DatetimepickerInput.vue";

const DropdownStub = defineComponent({
  name: "VDatePickerDropdown",
  props: {
    modelValue: String,
    mode: String,
    locale: String,
    weekStartsOn: Number,
    numberOfMonths: Number,
    minValue: String,
    maxValue: String,
    defaultTime: String,
    hourCycle: Number,
    timeLabel: String,
    disabled: Boolean,
    readonly: Boolean,
    calendarLabel: String,
    panelLabel: String,
    clearLabel: String,
    confirmLabel: String,
  },
  emits: ["update:modelValue", "update:open"],
  setup(_, { emit, slots }) {
    return () =>
      h("div", [
        h("button", {
          class: "stub-trigger",
          onClick: () => emit("update:modelValue", "2026-11-20T10:30"),
        }),
        slots.trigger?.({ open: false }),
      ]);
  },
});

const messages = {
  "core.formkit.datepicker.calendar_label": "Calendar",
  "core.formkit.datetimepicker.placeholder": "Select date and time",
  "core.formkit.datetimepicker.time": "Time",
  "core.common.buttons.clear": "Clear",
  "core.common.buttons.confirm": "Confirm",
};

function mountInput(contextOverrides: Record<string, unknown> = {}) {
  const context = reactive({
    _value: "2026-11-19T09:30",
    attrs: {},
    classes: { input: "fake-input-class" },
    disabled: false,
    describedBy: undefined,
    id: "datetime-1",
    placeholder: undefined,
    calendarLocale: "en",
    weekStartsOn: undefined,
    numberOfMonths: undefined,
    minDate: undefined,
    maxDate: undefined,
    format: undefined,
    clearable: true,
    defaultTime: "08:00",
    hourCycle: 12,
    state: { required: false },
    node: { input: vi.fn(), props: { disabled: false } },
    handlers: { blur: vi.fn() },
    ...contextOverrides,
  });

  const wrapper = mount(DatetimepickerInput, {
    props: { context },
    global: {
      plugins: [
        createI18n({
          legacy: false,
          locale: "en",
          messages: { en: messages },
        }),
      ],
      stubs: { DatePickerDropdown: DropdownStub },
    },
  });

  return { wrapper, context };
}

describe("datetimepicker", () => {
  it("registers an input definition with the expected props", () => {
    const node = createNode({
      props: { definition: datetimepicker, attrs: {} },
      value: "2026-11-19T09:30",
      plugins: [bindings],
    });

    expect(datetimepicker.type).toBe("input");
    expect(datetimepicker.props).toEqual(
      expect.arrayContaining([
        "defaultTime",
        "hourCycle",
        "minDate",
        "calendarLocale",
        "readonly",
      ])
    );
    expect(datetimepicker.features).toContain(initialValue);
    expect(node.value).toBe("2026-11-19T09:30");

    node.destroy();
  });

  it("passes datetime props to the dropdown", () => {
    const { wrapper } = mountInput();

    const dropdown = wrapper.findComponent(DropdownStub);
    expect(dropdown.props()).toMatchObject({
      modelValue: "2026-11-19T09:30",
      mode: "datetime",
      locale: "en",
      defaultTime: "08:00",
      hourCycle: 12,
      timeLabel: "Time",
      clearLabel: "Clear",
      confirmLabel: "Confirm",
      disabled: false,
    });
  });

  it("writes dropdown changes to the FormKit node", async () => {
    const { wrapper, context } = mountInput();

    await wrapper.get(".stub-trigger").trigger("click");

    expect(context.node.input).toHaveBeenCalledWith("2026-11-20T10:30");
  });

  it("blurs the FormKit node when the dropdown closes", () => {
    const { wrapper, context } = mountInput();
    const dropdown = wrapper.findComponent(DropdownStub);

    dropdown.vm.$emit("update:open", true);
    expect(context.handlers.blur).not.toHaveBeenCalled();

    dropdown.vm.$emit("update:open", false);
    expect(context.handlers.blur).toHaveBeenCalledTimes(1);
  });

  it("renders the trigger with the datetime value and attributes", () => {
    const { wrapper } = mountInput();

    const trigger = wrapper.get('button[aria-haspopup="dialog"]');
    expect(trigger.text()).toContain("2026-11-19 09:30");
    expect(trigger.classes()).toContain("fake-input-class");
    expect(trigger.attributes()).toMatchObject({
      id: "datetime-1",
    });
  });

  it("uses the localized placeholder when there is no value", () => {
    const { wrapper } = mountInput({ _value: undefined });

    expect(wrapper.get('button[aria-haspopup="dialog"]').text()).toContain(
      "Select date and time"
    );
  });

  it("clears the FormKit node from the trigger", async () => {
    const { wrapper, context } = mountInput();

    await wrapper.get('button[aria-label="Clear"]').trigger("click");

    expect(context.node.input).toHaveBeenCalledWith(undefined);
  });

  it.each(["disabled", "readonly"] as const)(
    "blocks writes and clearing when %s",
    async (lock) => {
      const { wrapper, context } = mountInput(
        lock === "disabled" ? { disabled: true } : { readonly: true }
      );
      const dropdown = wrapper.findComponent(DropdownStub);
      const trigger = wrapper.findComponent(DatePickerTrigger);
      const triggerButton = wrapper.get('button[aria-haspopup="dialog"]');

      expect(dropdown.props("disabled")).toBe(lock === "disabled");
      expect(dropdown.props("readonly")).toBe(lock === "readonly");
      expect(trigger.props("disabled")).toBe(lock === "disabled");
      expect(trigger.props("readonly")).toBe(lock === "readonly");
      expect(wrapper.find('button[aria-label="Clear"]').exists()).toBe(false);

      if (lock === "disabled") {
        expect(triggerButton.attributes("disabled")).toBeDefined();
      } else {
        expect(triggerButton.attributes("disabled")).toBeUndefined();
        expect(triggerButton.classes()).toContain("bg-surface-muted/50");
        expect(triggerButton.classes()).toContain("cursor-default");
      }

      await wrapper.get(".stub-trigger").trigger("click");
      trigger.vm.$emit("clear");
      await nextTick();

      expect(context.node.input).not.toHaveBeenCalled();
    }
  );

  it("forwards readonly through the FormKit input definition", async () => {
    const wrapper = mount(
      defineComponent({
        template: `
          <FormKit type="form" :actions="false">
            <FormKit
              type="datetimepicker"
              name="publishedAt"
              value="2026-11-19T09:30"
              readonly
              :clearable="true"
            />
          </FormKit>
        `,
      }),
      {
        global: {
          plugins: [
            [formKitPlugin, defaultConfig({ inputs: { datetimepicker } })],
            createI18n({
              legacy: false,
              locale: "en",
              messages: { en: messages },
            }),
          ],
          stubs: { DatePickerDropdown: DropdownStub },
        },
      }
    );

    await flushPromises();

    const dropdown = wrapper.findComponent(DropdownStub);

    expect(dropdown.props("readonly")).toBe(true);
    expect(wrapper.find('button[aria-label="Clear"]').exists()).toBe(false);

    await wrapper.get(".stub-trigger").trigger("click");
    await flushPromises();

    expect(dropdown.props("modelValue")).toBe("2026-11-19T09:30");
    wrapper.unmount();
  });
});
