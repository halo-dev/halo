import { mount } from "@vue/test-utils";
import { describe, expect, it } from "vite-plus/test";
import { VStatusDot } from "../index";

describe("StatusDot", () => {
  it("should render", () => {
    expect(mount(VStatusDot)).toBeDefined();
  });

  it("should match snapshot", () => {
    const wrapper = mount(VStatusDot);
    expect(wrapper.html()).toMatchSnapshot();
  });

  it("should default to success color and md size", () => {
    const wrapper = mount(VStatusDot);
    expect(wrapper.classes()).toContain("status-dot-success");
    expect(wrapper.classes()).toContain("status-dot-md");
    expect(wrapper.classes()).not.toContain("status-dot-animate");
  });

  it("should work with semantic color prop", () => {
    (
      ["neutral", "primary", "success", "warning", "info", "danger"] as const
    ).forEach((color) => {
      const wrapper = mount(VStatusDot, { props: { color } });
      expect(wrapper.classes()).toContain(`status-dot-${color}`);
    });
  });

  it("should support deprecated state prop and legacy color aliases", () => {
    const defaultState = mount(VStatusDot, { props: { state: "default" } });
    expect(defaultState.classes()).toContain("status-dot-neutral");

    const errorState = mount(VStatusDot, { props: { state: "error" } });
    expect(errorState.classes()).toContain("status-dot-danger");

    const warningState = mount(VStatusDot, { props: { state: "warning" } });
    expect(warningState.classes()).toContain("status-dot-warning");

    const defaultColor = mount(VStatusDot, { props: { color: "default" } });
    expect(defaultColor.classes()).toContain("status-dot-neutral");

    const errorColor = mount(VStatusDot, { props: { color: "error" } });
    expect(errorColor.classes()).toContain("status-dot-danger");
  });

  it("should prefer color over deprecated state prop", () => {
    const wrapper = mount(VStatusDot, {
      props: { color: "info", state: "warning" },
    });
    expect(wrapper.classes()).toContain("status-dot-info");
    expect(wrapper.classes()).not.toContain("status-dot-warning");
  });

  it("should work with animate prop", () => {
    const wrapper = mount(VStatusDot, { props: { animate: true } });
    expect(wrapper.classes()).toContain("status-dot-animate");
  });

  it("should work with size prop", () => {
    const wrapper = mount(VStatusDot, { props: { size: "sm" } });
    expect(wrapper.classes()).toContain("status-dot-sm");
  });

  it("should work with text prop", () => {
    const wrapper = mount(VStatusDot, { props: { text: "text" } });
    expect(wrapper.find(".status-dot-text").text()).toBe("text");
  });

  it("should render text slot inside the text wrapper", () => {
    const wrapper = mount(VStatusDot, { slots: { text: "slot text" } });
    expect(wrapper.find(".status-dot-text").text()).toBe("slot text");
  });

  it("should not render text when text is empty", () => {
    const wrapper = mount(VStatusDot, { props: { text: "" } });
    expect(wrapper.find(".status-dot-text").exists()).toBe(false);
  });

  it("should render label for screen readers", () => {
    const wrapper = mount(VStatusDot, { props: { label: "删除中" } });
    const label = wrapper.find(".status-dot-label");
    expect(label.exists()).toBe(true);
    expect(label.text()).toBe("删除中");
  });

  it("should not render label when text is present", () => {
    const wrapper = mount(VStatusDot, {
      props: { text: "运行中", label: "运行中" },
    });
    expect(wrapper.find(".status-dot-label").exists()).toBe(false);
  });

  it("should apply title attribute", () => {
    const wrapper = mount(VStatusDot, { props: { title: "删除中" } });
    expect(wrapper.attributes("title")).toBe("删除中");
  });

  it("should apply customColor and omit semantic color class", () => {
    const wrapper = mount(VStatusDot, {
      props: { color: "success", customColor: "#8B5CF6" },
    });
    expect(wrapper.classes()).toContain("status-dot-custom");
    expect(wrapper.classes()).not.toContain("status-dot-success");
    expect(
      (wrapper.element as HTMLElement).style.getPropertyValue(
        "--status-dot-color"
      )
    ).toBe("#8B5CF6");
  });

  it("should hide the dot from assistive technology", () => {
    const wrapper = mount(VStatusDot);
    expect(wrapper.find(".status-dot-body").attributes("aria-hidden")).toBe(
      "true"
    );
  });
});
