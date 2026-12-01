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
  });

  it("should prefer color over the deprecated type prop", () => {
    const wrapper = mount(VAlert, {
      props: { color: "error", type: "success" },
    });

    expect(wrapper.classes()).toContain("alert-error");
    expect(wrapper.classes()).not.toContain("alert-success");
  });
});
