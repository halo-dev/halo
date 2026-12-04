/* eslint-disable vue/one-component-per-file -- Local component stubs for the modal test. */
import { mount } from "@vue/test-utils";
import { expect, it, vi } from "vite-plus/test";
import { defineComponent, h, nextTick } from "vue";
import { createI18n } from "vue-i18n";
import StackWidgetConfigModal from "../StackWidgetConfigModal.vue";

vi.mock("../components/WidgetEditableItem.vue", async () => {
  const { defineComponent, h } = await import("vue");
  return {
    default: defineComponent({
      props: {
        item: {
          type: Object,
          required: true,
        },
      },
      setup(props, { slots }) {
        return () =>
          h(
            "div",
            { "data-widget": (props.item as { i: string }).i },
            slots.actions?.()
          );
      },
    }),
  };
});

vi.mock("@halo-dev/components", async () => {
  const { defineComponent, h } = await import("vue");
  const IconStub = defineComponent({
    setup: () => () => h("svg"),
  });
  const VButtonStub = defineComponent({
    inheritAttrs: false,
    emits: ["click"],
    setup(_, { attrs, emit, slots }) {
      return () =>
        h(
          "button",
          {
            type: "button",
            ...attrs,
            onClick: () => emit("click"),
          },
          slots.default?.()
        );
    },
  });

  return {
    IconArrowDownLine: IconStub,
    IconArrowUpLine: IconStub,
    Toast: { error: () => undefined },
    VButton: VButtonStub,
    VModal: defineComponent({
      name: "VModal",
      setup(_, { slots }) {
        return () => h("div", [slots.default?.(), slots.footer?.()]);
      },
    }),
    VSpace: defineComponent({
      setup(_, { slots }) {
        return () => h("div", slots.default?.());
      },
    }),
  };
});

const FormKitStub = defineComponent({
  setup(_, { slots }) {
    return () => h("div", slots.default?.({ value: {} }));
  },
});

const i18n = createI18n({
  legacy: false,
  locale: "en",
  messages: {
    en: {
      "core.common.buttons.add": "Add",
      "core.common.buttons.cancel": "Cancel",
      "core.common.buttons.save": "Save",
      "core.dashboard.widgets.presets.stack.config_modal.fields.auto_play.label":
        "Auto play",
      "core.dashboard.widgets.presets.stack.config_modal.fields.widgets.label":
        "Widgets",
      "core.dashboard.widgets.presets.stack.config_modal.operations.move_down.label":
        "Move down",
      "core.dashboard.widgets.presets.stack.config_modal.operations.move_up.label":
        "Move up",
      "core.dashboard.widgets.presets.stack.config_modal.title":
        "Widget Stack Config",
    },
  },
});

const moveUpLabel = "Move up";
const moveDownLabel = "Move down";

it("exposes move-up and move-down as labelled native buttons", async () => {
  const wrapper = mount(StackWidgetConfigModal, {
    props: {
      config: {
        auto_play: false,
        auto_play_interval: 3000,
        widgets: [
          { i: "first", id: "core:post", config: {} },
          { i: "second", id: "core:user", config: {} },
          { i: "third", id: "core:comment", config: {} },
        ],
      },
    },
    global: {
      plugins: [i18n],
      components: {
        FormKit: FormKitStub,
      },
    },
  });

  await nextTick();

  const widgetOrder = () =>
    wrapper
      .findAll("[data-widget]")
      .map((item) => item.attributes("data-widget"));

  expect(widgetOrder()).toEqual(["first", "second", "third"]);

  const moveUp = wrapper.get(`button[aria-label="${moveUpLabel}"]`);
  const moveDown = wrapper.get(`button[aria-label="${moveDownLabel}"]`);

  expect(moveUp.element.tagName).toBe("BUTTON");
  expect(moveDown.element.tagName).toBe("BUTTON");
  expect(moveUp.attributes("type")).toBe("button");
  expect(moveDown.attributes("type")).toBe("button");

  await moveUp.trigger("click");
  await nextTick();
  expect(widgetOrder()).toEqual(["second", "first", "third"]);

  await wrapper.get(`button[aria-label="${moveDownLabel}"]`).trigger("click");
  await nextTick();
  expect(widgetOrder()).toEqual(["first", "second", "third"]);

  wrapper.unmount();
});
