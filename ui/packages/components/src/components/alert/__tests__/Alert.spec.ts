import { mount } from "@vue/test-utils";
import { describe, expect, it } from "vite-plus/test";
import { VAlert } from "../index";

describe("Alert", () => {
  it("should render", () => {
    expect(VAlert).toBeDefined();
  });

  it("closes from the keyboard", async () => {
    const wrapper = mount(VAlert, { props: { title: "Hello Halo" } });
    const close = wrapper.get(".alert-close");

    expect(close.attributes("role")).toBe("button");
    expect(close.attributes("aria-label")).toBe("Close");

    await close.trigger("keydown", { key: "Enter" });

    expect(wrapper.emitted("close")).toHaveLength(1);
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
  });

  it("should prefer color over the deprecated type prop", () => {
    const wrapper = mount(VAlert, {
      props: { color: "error", type: "success" },
    });

    expect(wrapper.classes()).toContain("alert-danger");
    expect(wrapper.classes()).not.toContain("alert-success");
  });
});
