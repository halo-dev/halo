/* eslint-disable vue/one-component-per-file -- Test-local host components keep the reactive menu state isolated. */
import { mount } from "@vue/test-utils";
import { describe, expect, it } from "vite-plus/test";
import { defineComponent, h, nextTick, ref } from "vue";
import { VMenu, VMenuItem } from "../index";

describe("MenuItem", () => {
  it("selects from the keyboard", async () => {
    const wrapper = mount(VMenuItem, {
      props: { id: "/home", title: "Home" },
    });
    const item = wrapper.get(".menu-item");

    await item.trigger("keydown", { key: "Enter" });
    await item.trigger("keydown", { key: " " });

    expect(wrapper.emitted("select")).toEqual([["/home"], ["/home"]]);
  });

  it("does not select the parent item from a child item's keyboard event", async () => {
    const wrapper = mount(
      defineComponent({
        components: { VMenuItem },
        template: `
          <ul>
            <VMenuItem id="/content" title="Content">
              <VMenuItem id="/content/posts" title="Posts" />
            </VMenuItem>
          </ul>
        `,
      })
    );

    const parent = wrapper.findAllComponents(VMenuItem)[0];
    const child = wrapper.findAllComponents(VMenuItem)[1];

    await child.get(".menu-item").trigger("keydown", { key: "Enter" });
    await child.get(".menu-item").trigger("keydown", { key: " " });

    expect(child.emitted("select")).toEqual([
      ["/content/posts"],
      ["/content/posts"],
    ]);
    expect(parent.emitted("select")).toBeUndefined();
  });

  it("exposes the submenu state", async () => {
    const wrapper = mount(VMenuItem, {
      props: { id: "/content", title: "Content" },
      slots: { default: "<li>Child</li>" },
    });
    const item = wrapper.get(".menu-item");

    expect(item.attributes("aria-expanded")).toBe("false");

    await item.trigger("click");

    expect(item.attributes("aria-expanded")).toBe("true");
  });

  it("only expands from the toggle button when manualExpand is enabled", async () => {
    const openIds = ref<string[]>(["/content"]);

    const wrapper = mount(
      defineComponent({
        setup() {
          return () =>
            h(VMenu, { openIds: openIds.value }, () => [
              h(
                VMenuItem,
                { id: "/content", title: "Content", manualExpand: true },
                () => h(VMenuItem, { id: "/content/posts", title: "Posts" })
              ),
            ]);
        },
      })
    );

    const parent = wrapper.findAllComponents(VMenuItem)[0];

    expect(parent.attributes("aria-expanded")).toBe("false");

    await parent.get(".menu-item").trigger("click");

    expect(parent.emitted("select")).toEqual([["/content"]]);
    expect(parent.attributes("aria-expanded")).toBe("false");

    await parent.get("button.menu-icon-collapse").trigger("click");

    expect(parent.attributes("aria-expanded")).toBe("true");
  });

  it("toggles the submenu on double click when manualExpand is enabled", async () => {
    const openIds = ref<string[]>(["/content"]);

    const wrapper = mount(
      defineComponent({
        setup() {
          return () =>
            h(VMenu, { openIds: openIds.value }, () => [
              h(
                VMenuItem,
                { id: "/content", title: "Content", manualExpand: true },
                () => h(VMenuItem, { id: "/content/posts", title: "Posts" })
              ),
            ]);
        },
      })
    );

    const parent = wrapper.findAllComponents(VMenuItem)[0];
    const title = parent.get(".menu-item-title");

    await title.trigger("dblclick");

    expect(parent.attributes("aria-expanded")).toBe("true");

    await title.trigger("dblclick");

    expect(parent.attributes("aria-expanded")).toBe("false");
  });

  it("collapses an auto-expanded submenu on double click when manualExpand is enabled", async () => {
    const openIds = ref<string[]>(["/content", "/content/posts"]);

    const wrapper = mount(
      defineComponent({
        setup() {
          return () =>
            h(VMenu, { openIds: openIds.value }, () => [
              h(
                VMenuItem,
                { id: "/content", title: "Content", manualExpand: true },
                () => h(VMenuItem, { id: "/content/posts", title: "Posts" })
              ),
            ]);
        },
      })
    );

    const parent = wrapper.findAllComponents(VMenuItem)[0];
    const title = parent.get(".menu-item-title");

    expect(parent.attributes("aria-expanded")).toBe("true");

    await title.trigger("dblclick");

    expect(parent.attributes("aria-expanded")).toBe("false");

    openIds.value = ["/content"];
    await nextTick();

    expect(parent.attributes("aria-expanded")).toBe("false");
  });

  it("collapses an auto-expanded submenu on double click when manualExpand is disabled", async () => {
    const openIds = ref<string[]>(["/content", "/content/posts"]);

    const wrapper = mount(
      defineComponent({
        setup() {
          return () =>
            h(VMenu, { openIds: openIds.value }, () => [
              h(VMenuItem, { id: "/content", title: "Content" }, () =>
                h(VMenuItem, { id: "/content/posts", title: "Posts" })
              ),
            ]);
        },
      })
    );

    const parent = wrapper.findAllComponents(VMenuItem)[0];
    const title = parent.get(".menu-item-title");

    expect(parent.attributes("aria-expanded")).toBe("true");

    await title.trigger("dblclick");

    expect(parent.attributes("aria-expanded")).toBe("false");

    openIds.value = ["/content"];
    await nextTick();

    expect(parent.attributes("aria-expanded")).toBe("false");

    openIds.value = ["/content", "/content/tags"];
    await nextTick();

    expect(parent.attributes("aria-expanded")).toBe("true");

    openIds.value = [];
    await nextTick();

    openIds.value = ["/content"];
    await nextTick();

    expect(parent.attributes("aria-expanded")).toBe("true");
  });

  it("does not toggle the parent from a child item's double click", async () => {
    const openIds = ref<string[]>(["/content"]);

    const wrapper = mount(
      defineComponent({
        setup() {
          return () =>
            h(VMenu, { openIds: openIds.value }, () => [
              h(
                VMenuItem,
                { id: "/content", title: "Content", manualExpand: true },
                () => h(VMenuItem, { id: "/content/posts", title: "Posts" })
              ),
            ]);
        },
      })
    );

    const parent = wrapper.findAllComponents(VMenuItem)[0];
    const child = wrapper.findAllComponents(VMenuItem)[1];

    await child.get(".menu-item-title").trigger("dblclick");

    expect(parent.attributes("aria-expanded")).toBe("false");
  });

  it("does not expand a closed submenu on double click when manualExpand is disabled", async () => {
    const wrapper = mount(VMenuItem, {
      props: { id: "/content", title: "Content" },
      slots: { default: "<li>Child</li>" },
    });

    await wrapper.get(".menu-item-title").trigger("dblclick");

    expect(wrapper.attributes("aria-expanded")).toBe("false");
  });

  it("expands when the active route is a descendant even if manualExpand is enabled", async () => {
    const openIds = ref<string[]>(["/content", "/content/posts"]);

    const wrapper = mount(
      defineComponent({
        setup() {
          return () =>
            h(VMenu, { openIds: openIds.value }, () => [
              h(
                VMenuItem,
                { id: "/content", title: "Content", manualExpand: true },
                () => h(VMenuItem, { id: "/content/posts", title: "Posts" })
              ),
            ]);
        },
      })
    );

    const parent = wrapper.findAllComponents(VMenuItem)[0];

    expect(parent.attributes("aria-expanded")).toBe("true");
  });
});
