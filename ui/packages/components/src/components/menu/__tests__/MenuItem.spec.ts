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

  it("keeps a manualExpand menu collapsed on initial selection and expands from the toggle button", async () => {
    const openIds = ref<string[]>([]);

    const wrapper = mount(
      defineComponent({
        setup() {
          return () =>
            h(VMenu, { openIds: openIds.value }, () => [
              h(
                VMenuItem,
                {
                  id: "/content",
                  title: "Content",
                  active: openIds.value.includes("/content"),
                  manualExpand: true,
                },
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
    expect(parent.emitted("select")).toEqual([["/content"]]);
  });

  it("toggles the submenu when clicking an already active item again with manualExpand enabled", async () => {
    const openIds = ref<string[]>(["/content"]);

    const wrapper = mount(
      defineComponent({
        setup() {
          return () =>
            h(VMenu, { openIds: openIds.value }, () => [
              h(
                VMenuItem,
                {
                  id: "/content",
                  title: "Content",
                  active: openIds.value.includes("/content"),
                  manualExpand: true,
                },
                () => h(VMenuItem, { id: "/content/posts", title: "Posts" })
              ),
            ]);
        },
      })
    );

    const parent = wrapper.findAllComponents(VMenuItem)[0];
    const item = parent.get(".menu-item");

    expect(parent.attributes("aria-expanded")).toBe("false");

    await item.trigger("click");

    expect(parent.attributes("aria-expanded")).toBe("true");
    expect(parent.emitted("select")).toBeUndefined();

    await item.trigger("click");

    expect(parent.attributes("aria-expanded")).toBe("false");
    expect(parent.emitted("select")).toBeUndefined();
  });

  it("toggles an auto-expanded active item when clicked again with manualExpand disabled", async () => {
    const openIds = ref<string[]>(["/content"]);

    const wrapper = mount(
      defineComponent({
        setup() {
          return () =>
            h(VMenu, { openIds: openIds.value }, () => [
              h(
                VMenuItem,
                {
                  id: "/content",
                  title: "Content",
                  active: openIds.value.includes("/content"),
                },
                () => h(VMenuItem, { id: "/content/posts", title: "Posts" })
              ),
            ]);
        },
      })
    );

    const parent = wrapper.findAllComponents(VMenuItem)[0];
    const item = parent.get(".menu-item");

    expect(parent.attributes("aria-expanded")).toBe("true");

    await item.trigger("click");

    expect(parent.attributes("aria-expanded")).toBe("false");
    expect(parent.emitted("select")).toBeUndefined();

    await item.trigger("click");

    expect(parent.attributes("aria-expanded")).toBe("true");
    expect(parent.emitted("select")).toBeUndefined();
  });

  it("toggles a non-navigable parent without selecting it", async () => {
    const wrapper = mount(
      defineComponent({
        setup() {
          return () =>
            h(VMenu, { openIds: [] }, () => [
              h(
                VMenuItem,
                { id: "/group", title: "Group", navigable: false },
                () => h(VMenuItem, { id: "/group/a", title: "A" })
              ),
            ]);
        },
      })
    );

    const parent = wrapper.findAllComponents(VMenuItem)[0];
    const item = parent.get(".menu-item");

    expect(parent.attributes("aria-expanded")).toBe("false");

    await item.trigger("click");

    expect(parent.attributes("aria-expanded")).toBe("true");
    expect(parent.emitted("select")).toBeUndefined();

    await item.trigger("keydown", { key: "Enter" });

    expect(parent.attributes("aria-expanded")).toBe("false");
    expect(parent.emitted("select")).toBeUndefined();
  });

  it("navigates instead of toggling when clicking an active ancestor from a child route", async () => {
    const openIds = ref<string[]>(["/content", "/content/posts"]);

    const wrapper = mount(
      defineComponent({
        setup() {
          return () =>
            h(VMenu, { openIds: openIds.value }, () => [
              h(
                VMenuItem,
                {
                  id: "/content",
                  title: "Content",
                  active: openIds.value.includes("/content"),
                  manualExpand: true,
                },
                () =>
                  h(VMenuItem, {
                    id: "/content/posts",
                    title: "Posts",
                    active: openIds.value.includes("/content/posts"),
                  })
              ),
            ]);
        },
      })
    );

    const parent = wrapper.findAllComponents(VMenuItem)[0];
    const item = parent.get(".menu-item");

    expect(parent.attributes("aria-expanded")).toBe("true");

    await item.trigger("click");

    expect(parent.emitted("select")).toEqual([["/content"]]);
    expect(parent.attributes("aria-expanded")).toBe("true");

    openIds.value = ["/content"];
    await nextTick();

    await item.trigger("click");

    expect(parent.emitted("select")).toEqual([["/content"]]);
    expect(parent.attributes("aria-expanded")).toBe("false");
  });

  it("navigates instead of toggling when the active child path does not share the parent prefix", async () => {
    const openIds = ref<string[]>(["/overview", "/logs"]);

    const wrapper = mount(
      defineComponent({
        setup() {
          return () =>
            h(VMenu, { openIds: openIds.value }, () => [
              h(
                VMenuItem,
                {
                  id: "/overview",
                  title: "Overview",
                  active: openIds.value.includes("/overview"),
                },
                () =>
                  h(VMenuItem, {
                    id: "/logs",
                    title: "Logs",
                    active: openIds.value.includes("/logs"),
                  })
              ),
            ]);
        },
      })
    );

    const parent = wrapper.findAllComponents(VMenuItem)[0];
    const item = parent.get(".menu-item");

    expect(parent.attributes("aria-expanded")).toBe("true");

    await item.trigger("click");

    expect(parent.emitted("select")).toEqual([["/overview"]]);
    expect(parent.attributes("aria-expanded")).toBe("true");

    openIds.value = ["/overview"];
    await nextTick();

    await item.trigger("click");

    expect(parent.emitted("select")).toEqual([["/overview"]]);
    expect(parent.attributes("aria-expanded")).toBe("false");
  });

  it("navigates instead of toggling when a nested descendant is active", async () => {
    const openIds = ref<string[]>(["/overview", "/logs"]);

    const wrapper = mount(
      defineComponent({
        setup() {
          return () =>
            h(VMenu, { openIds: openIds.value }, () => [
              h(
                VMenuItem,
                {
                  id: "/overview",
                  title: "Overview",
                  active: openIds.value.includes("/overview"),
                },
                () =>
                  h(VMenuItem, { id: "/settings", title: "Settings" }, () =>
                    h(VMenuItem, {
                      id: "/logs",
                      title: "Logs",
                      active: openIds.value.includes("/logs"),
                    })
                  )
              ),
            ]);
        },
      })
    );

    const parent = wrapper.findAllComponents(VMenuItem)[0];

    await parent.get(".menu-item").trigger("click");

    expect(parent.emitted("select")).toEqual([["/overview"]]);
    expect(parent.attributes("aria-expanded")).toBe("true");

    openIds.value = ["/overview"];
    await nextTick();

    await parent.get(".menu-item").trigger("click");

    expect(parent.emitted("select")).toEqual([["/overview"]]);
    expect(parent.attributes("aria-expanded")).toBe("false");
  });

  it("keeps a manually collapsed submenu closed until navigating to another child or leaving", async () => {
    const openIds = ref<string[]>(["/content", "/content/posts"]);

    const wrapper = mount(
      defineComponent({
        setup() {
          return () =>
            h(VMenu, { openIds: openIds.value }, () => [
              h(
                VMenuItem,
                {
                  id: "/content",
                  title: "Content",
                  active: openIds.value.includes("/content"),
                },
                () => h(VMenuItem, { id: "/content/posts", title: "Posts" })
              ),
            ]);
        },
      })
    );

    const parent = wrapper.findAllComponents(VMenuItem)[0];

    expect(parent.attributes("aria-expanded")).toBe("true");

    await parent.get("button.menu-icon-collapse").trigger("click");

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

  it("does not toggle the submenu on double click", async () => {
    const openIds = ref<string[]>(["/content"]);

    const wrapper = mount(
      defineComponent({
        setup() {
          return () =>
            h(VMenu, { openIds: openIds.value }, () => [
              h(
                VMenuItem,
                {
                  id: "/content",
                  title: "Content",
                  active: true,
                  manualExpand: true,
                },
                () => h(VMenuItem, { id: "/content/posts", title: "Posts" })
              ),
            ]);
        },
      })
    );

    const parent = wrapper.findAllComponents(VMenuItem)[0];

    await parent.get(".menu-item-title").trigger("dblclick");

    expect(parent.attributes("aria-expanded")).toBe("false");
  });

  it("expands and collapses the submenu with ArrowRight and ArrowLeft keys", async () => {
    const wrapper = mount(
      defineComponent({
        setup() {
          return () =>
            h(VMenu, { openIds: [] }, () => [
              h(
                VMenuItem,
                {
                  id: "/content",
                  title: "Content",
                  manualExpand: true,
                },
                () => h(VMenuItem, { id: "/content/posts", title: "Posts" })
              ),
            ]);
        },
      })
    );

    const [parent, child] = wrapper.findAllComponents(VMenuItem);
    const parentItem = parent.get(".menu-item");

    expect(parent.attributes("aria-expanded")).toBe("false");

    await parentItem.trigger("keydown", { key: "ArrowRight" });

    expect(parent.attributes("aria-expanded")).toBe("true");
    expect(parent.emitted("select")).toBeUndefined();

    await child.get(".menu-item").trigger("keydown", { key: "ArrowLeft" });

    expect(parent.attributes("aria-expanded")).toBe("true");

    await parentItem.trigger("keydown", { key: "ArrowLeft" });

    expect(parent.attributes("aria-expanded")).toBe("false");
    expect(parent.emitted("select")).toBeUndefined();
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
