import { mount } from "@vue/test-utils";
import { describe, expect, it } from "vite-plus/test";
import { VAlert } from "../index";

describe("Alert", () => {
  it("should render", () => {
    expect(VAlert).toBeDefined();
  });

  it("renders an accessible close button", async () => {
    const wrapper = mount(VAlert, { props: { title: "Hello Halo" } });
    const close = wrapper.get(".alert-close");

    expect(close.element.tagName).toBe("BUTTON");
    expect(close.attributes("type")).toBe("button");
    expect(close.attributes("aria-label")).toBe("Close");

    await close.trigger("click");

    expect(wrapper.emitted("close")).toHaveLength(1);
  });

  it("does not render a close button when closable is false", () => {
    const wrapper = mount(VAlert, { props: { closable: false } });

    expect(wrapper.find(".alert-close").exists()).toBe(false);
  });

  it("renders title, description and slot content", () => {
    const wrapper = mount(VAlert, {
      props: { title: "Title", description: "Description" },
      slots: {
        icon: '<svg data-test="custom-icon" />',
        actions: '<button class="custom-action">Action</button>',
      },
    });

    expect(wrapper.get(".alert-title").text()).toBe("Title");
    expect(wrapper.get(".alert-description").text()).toBe("Description");
    expect(wrapper.find('[data-test="custom-icon"]').exists()).toBe(true);
    expect(wrapper.get(".alert-actions .custom-action").text()).toBe("Action");
  });

  it("should render the selected variant", () => {
    const soft = mount(VAlert);
    expect(soft.classes()).toContain("alert-soft");

    const outline = mount(VAlert, { props: { variant: "outline" } });
    expect(outline.classes()).toContain("alert-outline");
  });

  it("should support color and the deprecated type alias", () => {
    const success = mount(VAlert, { props: { color: "success" } });
    expect(success.classes()).toContain("alert-success");

    const warning = mount(VAlert, { props: { type: "warning" } });
    expect(warning.classes()).toContain("alert-warning");

    const primary = mount(VAlert, { props: { color: "primary" } });
    expect(primary.classes()).toContain("alert-primary");

    const neutral = mount(VAlert);
    expect(neutral.classes()).toContain("alert-neutral");

    const danger = mount(VAlert, { props: { color: "danger" } });
    expect(danger.classes()).toContain("alert-danger");

    const error = mount(VAlert, { props: { type: "error" } });
    expect(error.classes()).toContain("alert-danger");

    const legacyDefault = mount(VAlert, { props: { type: "default" } });
    expect(legacyDefault.classes()).toContain("alert-neutral");

    const legacyError = mount(VAlert, { props: { color: "error" } });
    expect(legacyError.classes()).toContain("alert-danger");
  });

  it("should prefer color over the deprecated type prop", () => {
    const wrapper = mount(VAlert, {
      props: { color: "error", type: "success" },
    });

    expect(wrapper.classes()).toContain("alert-danger");
    expect(wrapper.classes()).not.toContain("alert-success");
  });
});
