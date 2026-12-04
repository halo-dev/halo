import { mount } from "@vue/test-utils";
import { expect, it, vi } from "vite-plus/test";
import { computed, defineComponent, h } from "vue";
import WidgetEditableItem from "../WidgetEditableItem.vue";

vi.mock("@halo-dev/ui-shared", () => ({
  utils: { permission: { has: () => true } },
}));

const WidgetPreview = defineComponent({
  setup() {
    return () => h("div", { "data-preview": "" });
  },
});

it("keeps widget actions focusable while they are visually hidden", () => {
  const wrapper = mount(WidgetEditableItem, {
    props: {
      item: { i: "widget-1", id: "test:widget", config: {} },
    },
    global: {
      provide: {
        availableWidgetDefinitions: computed(() => [
          {
            id: "test:widget",
            component: WidgetPreview,
            defaultSize: { w: 1, h: 1 },
            configFormKitSchema: [],
          },
        ]),
      },
      mocks: { $t: (key: string) => key },
    },
  });

  const actions = wrapper.get(".absolute");
  expect(actions.classes()).not.toContain("hidden");
  expect(actions.classes()).toContain("inline-flex");
  expect(actions.classes()).toContain("focus-within:opacity-100");
  expect(actions.classes()).toContain("focus-within:pointer-events-auto");

  const buttons = actions.findAll("button");
  expect(buttons).toHaveLength(2);
  expect(
    buttons.every((button) => button.attributes("type") === "button")
  ).toBe(true);

  wrapper.unmount();
});
