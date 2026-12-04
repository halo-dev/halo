import { mount } from "@vue/test-utils";
import { describe, expect, it } from "vite-plus/test";
import { defineComponent, nextTick } from "vue";
import { VSwitch } from "../index";

describe("Switch", () => {
  it("should render", () => {
    expect(mount(VSwitch)).toBeDefined();
  });

  it("should reflect modelValue in aria-checked", async () => {
    const wrapper = mount(VSwitch);
    const button = wrapper.get("button");

    expect(button.attributes("role")).toBe("switch");
    expect(button.attributes("aria-checked")).toBe("false");

    await wrapper.setProps({ modelValue: true });
    expect(button.attributes("aria-checked")).toBe("true");
  });

  it("should expose data-state on the switch and thumb", async () => {
    const wrapper = mount(VSwitch);
    const button = wrapper.get("button");
    const thumb = wrapper.get(".switch-indicator");

    expect(button.attributes("data-state")).toBe("unchecked");
    expect(thumb.attributes("data-state")).toBe("unchecked");

    await wrapper.setProps({ modelValue: true });

    expect(button.attributes("data-state")).toBe("checked");
    expect(thumb.attributes("data-state")).toBe("checked");
  });

  it("toggles with the Enter and Space keys", async () => {
    const wrapper = mount(VSwitch);
    const button = wrapper.get("button");

    await button.trigger("keydown", { key: " ", repeat: true });
    expect(wrapper.emitted("update:modelValue")).toBeUndefined();

    await button.trigger("keydown", { key: "Enter" });
    await button.trigger("keyup", { key: "Enter" });
    await button.trigger("keydown", { key: " " });
    await button.trigger("keyup", { key: " " });

    expect(wrapper.emitted("update:modelValue")).toEqual([[true], [true]]);
    expect(wrapper.emitted("change")).toEqual([[true], [true]]);
  });

  it("forwards aria attributes and id to the switch control", () => {
    const wrapper = mount(VSwitch, {
      attrs: {
        "aria-label": "Enable feature",
        class: "custom-switch",
        id: "feature-switch",
      },
    });

    const button = wrapper.get("button");

    expect(button.attributes("aria-label")).toBe("Enable feature");
    expect(button.attributes("id")).toBe("feature-switch");
    expect(wrapper.get(".switch-wrapper").attributes("aria-label")).toBe(
      undefined
    );
    expect(wrapper.classes()).toContain("custom-switch");
  });

  it("does not toggle when disabled or loading", async () => {
    for (const state of [{ disabled: true }, { loading: true }]) {
      const wrapper = mount(VSwitch, {
        props: {
          ...state,
          label: "Enable feature",
        },
      });
      const button = wrapper.get("button");

      await button.trigger("click");
      await button.trigger("keydown", { key: "Enter" });
      await button.trigger("keydown", { key: " " });
      await wrapper.get("label").trigger("click");

      expect(wrapper.emitted("update:modelValue")).toBeUndefined();
      expect(wrapper.emitted("change")).toBeUndefined();
    }
  });

  it("reflects the loading state", () => {
    const wrapper = mount(VSwitch, {
      props: {
        loading: true,
      },
    });
    const button = wrapper.get("button");

    expect(button.attributes("aria-busy")).toBe("true");
    expect(button.classes()).toContain("switch-loading");
    expect(button.classes()).not.toContain("switch-disabled");
    expect(wrapper.get(".switch-indicator svg").classes()).toContain(
      "animate-spin"
    );
  });

  it("renders a label associated with the switch control", () => {
    const wrapper = mount(VSwitch, {
      props: {
        label: "Enable feature",
      },
    });

    const button = wrapper.get("button");
    const label = wrapper.get("label");

    expect(label.text()).toBe("Enable feature");
    expect(button.attributes("id")).toBeTruthy();
    expect(label.attributes("for")).toBe(button.attributes("id"));
  });

  it("uses the provided id for the label association", () => {
    const wrapper = mount(VSwitch, {
      props: {
        label: "Enable feature",
      },
      attrs: {
        id: "feature-switch",
      },
    });

    expect(wrapper.get("button").attributes("id")).toBe("feature-switch");
    expect(wrapper.get("label").attributes("for")).toBe("feature-switch");
  });

  it("toggles the switch when the label is clicked", async () => {
    const wrapper = mount(VSwitch, {
      props: {
        label: "Enable feature",
      },
    });

    await wrapper.get("label").trigger("click");

    expect(wrapper.emitted("update:modelValue")).toEqual([[true]]);
  });

  it("forwards a single click to the wrapper when the label is clicked", async () => {
    let clicks = 0;
    const wrapper = mount(VSwitch, {
      props: {
        label: "Enable feature",
      },
      attrs: {
        onClick: () => clicks++,
      },
    });

    // jsdom forwards the label click as a new event without the timestamp
    // bump Vue Test Utils applies, so let the clock advance past the listener
    // attachment time before clicking.
    await new Promise((resolve) => setTimeout(resolve, 5));
    await wrapper.get("label").trigger("click");

    expect(clicks).toBe(1);
  });

  it("does not render a label by default", () => {
    const wrapper = mount(VSwitch);

    expect(wrapper.find("label").exists()).toBe(false);
    expect(wrapper.get("button").attributes("id")).toBeUndefined();
  });

  it("does not toggle a disabled switch when the label is clicked", async () => {
    const wrapper = mount(VSwitch, {
      props: {
        label: "Enable feature",
        disabled: true,
      },
    });

    await wrapper.get("label").trigger("click");

    expect(wrapper.emitted("update:modelValue")).toBeUndefined();
  });

  it("renders the label slot and places the label on the requested side", async () => {
    const wrapper = mount(VSwitch, {
      slots: {
        label: "<span data-testid='label-content'>Custom label</span>",
      },
    });

    expect(wrapper.get("[data-testid='label-content']").text()).toBe(
      "Custom label"
    );
    // The label comes first in the DOM; `order-last` moves it to the right.
    expect(wrapper.get("label").classes()).toContain("order-last");

    await wrapper.setProps({ labelPosition: "left" });

    expect(wrapper.get("label").classes()).not.toContain("order-last");
  });

  it("submits its value through a named form control", async () => {
    const form = document.createElement("form");
    document.body.appendChild(form);
    const wrapper = mount(VSwitch, {
      attachTo: form,
      props: {
        modelValue: false,
        name: "notifications",
        required: true,
        "onUpdate:modelValue": (value: boolean) => {
          void wrapper.setProps({ modelValue: value });
        },
      },
    });

    try {
      const input = wrapper.get('input[type="checkbox"]');

      expect(input.attributes("name")).toBe("notifications");
      expect(input.attributes("value")).toBe("on");
      expect(input.attributes("required")).toBe("");
      expect((input.element as HTMLInputElement).checked).toBe(false);

      await wrapper.get("button").trigger("click");
      await nextTick();

      expect((input.element as HTMLInputElement).checked).toBe(true);
      expect(new FormData(form).get("notifications")).toBe("on");
    } finally {
      wrapper.unmount();
      form.remove();
    }
  });

  it("forwards attributes that are added after an initially empty attrs object", async () => {
    const wrapper = mount(
      defineComponent({
        components: { VSwitch },
        data() {
          return {
            extraAttrs: {} as Record<string, string>,
          };
        },
        template: `<VSwitch v-bind="extraAttrs" />`,
      })
    );

    await wrapper.setData({
      extraAttrs: {
        "aria-label": "Enable feature",
        id: "feature-switch",
        class: "custom-switch",
      },
    });
    await nextTick();

    const button = wrapper.get("button");

    expect(button.attributes("aria-label")).toBe("Enable feature");
    expect(button.attributes("id")).toBe("feature-switch");
    expect(wrapper.get(".switch-wrapper").classes()).toContain("custom-switch");
  });
});
