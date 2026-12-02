import { enableAutoUnmount, mount } from "@vue/test-utils";
import { afterEach, describe, expect, it } from "vite-plus/test";
import { h } from "vue";
import { VPageShell } from "../index";

enableAutoUnmount(afterEach);

describe("PageShell", () => {
  it("renders the header and content slots", () => {
    const wrapper = mount(VPageShell, {
      slots: {
        header: () => h("header", { class: "my-header" }, "Header"),
        default: () => h("main", { class: "my-content" }, "Content"),
      },
    });

    expect(wrapper.get(".v-page__header .my-header").text()).toBe("Header");
    expect(wrapper.get(".v-page__content .my-content").text()).toBe("Content");
  });

  it("does not render an empty header wrapper", () => {
    const wrapper = mount(VPageShell, {
      slots: {
        default: () => h("main", "Content"),
      },
    });

    expect(wrapper.find(".v-page__header").exists()).toBe(false);
  });

  it("adds the fill and bleed modifiers", () => {
    const wrapper = mount(VPageShell, {
      props: {
        fill: true,
        bleed: true,
      },
    });

    expect(wrapper.classes()).toContain("v-page--fill");
    expect(wrapper.classes()).toContain("v-page--bleed");
  });

  it("keeps consumer classes on the root element", () => {
    const wrapper = mount(VPageShell, {
      attrs: {
        class: "my-page",
      },
    });

    expect(wrapper.classes()).toContain("v-page");
    expect(wrapper.classes()).toContain("my-page");
  });
});
