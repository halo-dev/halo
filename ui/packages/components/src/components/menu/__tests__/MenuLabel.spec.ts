import { mount } from "@vue/test-utils";
import { describe, expect, it } from "vite-plus/test";
import { h } from "vue";
import { VMenu, VMenuLabel } from "../index";

describe("MenuLabel", () => {
  it("should render", () => {
    expect(VMenuLabel).toBeDefined();
    expect(
      mount(VMenuLabel, { slots: { default: "Hello Halo" } }).html()
    ).toMatchSnapshot();
  });

  it("renders a disclosure button when collapsible", async () => {
    const wrapper = mount(VMenuLabel, {
      props: {
        id: "group-label",
        controls: "group-content",
        collapsible: true,
        open: true,
      },
      slots: { default: "Content" },
    });

    const button = wrapper.get("button");
    expect(button.attributes("id")).toBe("group-label");
    expect(button.attributes("aria-controls")).toBe("group-content");
    expect(button.attributes("aria-expanded")).toBe("true");
    expect(button.text()).toContain("Content");

    await button.trigger("click");
    expect(wrapper.emitted("toggle")).toHaveLength(1);
  });

  it("renders a separator without a button in collapsed mode", () => {
    const wrapper = mount(VMenu, {
      props: { collapsed: true },
      slots: {
        default: () =>
          h(VMenuLabel, { collapsible: true, open: false }, () => "Content"),
      },
    });

    const label = wrapper.get(".menu-label");
    expect(label.attributes("role")).toBe("separator");
    expect(label.find("button").exists()).toBe(false);
    expect(label.text()).toBe("");
  });
});
