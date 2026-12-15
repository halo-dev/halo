import { mount } from "@vue/test-utils";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
import { defineComponent, h, nextTick } from "vue";
import { VMenu, VMenuItem, VMenuLabel } from "../index";

class ResizeObserverMock {
  constructor(readonly callback: ResizeObserverCallback) {}

  observe() {
    this.callback([], this as unknown as ResizeObserver);
  }

  unobserve() {}

  disconnect() {}
}

function mountCollapsedMenu(
  render: () => ReturnType<typeof h>,
  options: { attachTo?: HTMLElement } = {}
) {
  return mount(defineComponent({ setup: () => render }), options);
}

async function settle() {
  await nextTick();
  await nextTick();
  await new Promise((resolve) => setTimeout(resolve, 0));
}

beforeEach(() => {
  vi.stubGlobal("ResizeObserver", ResizeObserverMock);
});

afterEach(() => {
  document.body.innerHTML = "";
  vi.unstubAllGlobals();
});

describe("collapsed menu", () => {
  it("renders icon-only items and group separators", () => {
    const wrapper = mount(VMenu, {
      props: {
        collapsed: true,
      },
      slots: {
        default: () => [
          h(VMenuLabel, () => "Content"),
          h(
            VMenuItem,
            { id: "/home", title: "Home" },
            {
              icon: () => h("span", { "data-testid": "home-icon" }),
            }
          ),
          h(VMenuItem, { id: "/settings", title: "Settings" }),
        ],
      },
    });

    expect(wrapper.get('[role="navigation"]').classes()).toContain("p-3");

    const label = wrapper.get(".menu-label");
    expect(label.attributes("role")).toBe("separator");
    expect(label.text()).toBe("");

    const [home, settings] = wrapper.findAll(".menu-item");
    expect(home.attributes("aria-label")).toBe("Home");
    expect(home.find(".menu-title").exists()).toBe(false);
    expect(home.find("[data-testid='home-icon']").exists()).toBe(true);
    expect(settings.find(".menu-fallback-icon").text()).toBe("S");

    wrapper.unmount();
  });

  it("opens a flyout for a parent and closes it after selecting a leaf", async () => {
    const handleSelect = vi.fn();

    const wrapper = mountCollapsedMenu(
      () =>
        h(VMenu, { collapsed: true }, () =>
          h(
            VMenuItem,
            {
              id: "/content",
              title: "Content",
              onSelect: handleSelect,
            },
            () =>
              h(VMenuItem, {
                id: "/content/posts",
                title: "Posts",
              })
          )
        ),
      { attachTo: document.body }
    );

    const parent = wrapper.findAllComponents(VMenuItem)[0];

    expect(parent.attributes("aria-expanded")).toBe("false");

    await parent.get(".menu-item").trigger("click");
    await settle();

    expect(parent.attributes("aria-expanded")).toBe("true");
    expect(
      document.body.querySelector(".menu-collapsed-popover")
    ).not.toBeNull();
    expect(document.body.textContent).toContain("Content");
    expect(document.body.textContent).toContain("Posts");

    const child = wrapper.findAllComponents(VMenuItem)[1];
    expect(child.find(".menu-title").text()).toBe("Posts");

    await child.get(".menu-item").trigger("click");
    await settle();

    expect(parent.attributes("aria-expanded")).toBe("false");
    expect(document.body.querySelector(".menu-collapsed-popover")).toBeNull();
    expect(handleSelect).toHaveBeenCalledWith("/content");

    wrapper.unmount();
  });

  it("opens a flyout on hover and closes it after the pointer leaves", async () => {
    const wrapper = mountCollapsedMenu(
      () =>
        h(VMenu, { collapsed: true }, () =>
          h(
            VMenuItem,
            {
              id: "/content",
              title: "Content",
            },
            () =>
              h(VMenuItem, {
                id: "/content/posts",
                title: "Posts",
              })
          )
        ),
      { attachTo: document.body }
    );

    const parent = wrapper.findAllComponents(VMenuItem)[0];

    await parent.get(".menu-item").trigger("mouseenter");
    await new Promise((resolve) => setTimeout(resolve, 120));
    await settle();

    expect(parent.attributes("aria-expanded")).toBe("true");
    expect(
      document.body.querySelector(".menu-collapsed-popover")
    ).not.toBeNull();
    expect(
      document.activeElement?.closest(".menu-collapsed-popover")
    ).toBeNull();

    await parent.get(".menu-item").trigger("mouseleave");
    await new Promise((resolve) => setTimeout(resolve, 220));
    await settle();

    expect(parent.attributes("aria-expanded")).toBe("false");
    expect(document.body.querySelector(".menu-collapsed-popover")).toBeNull();

    wrapper.unmount();
  });

  it("closes a hover-opened flyout when its parent is clicked", async () => {
    const handleSelect = vi.fn();

    const wrapper = mountCollapsedMenu(
      () =>
        h(VMenu, { collapsed: true }, () =>
          h(
            VMenuItem,
            {
              id: "/content",
              title: "Content",
              onSelect: handleSelect,
            },
            () =>
              h(VMenuItem, {
                id: "/content/posts",
                title: "Posts",
              })
          )
        ),
      { attachTo: document.body }
    );

    const parent = wrapper.findAllComponents(VMenuItem)[0];
    const trigger = parent.get(".menu-item");

    await trigger.trigger("mouseenter");
    await new Promise((resolve) => setTimeout(resolve, 120));
    await settle();
    expect(
      document.body.querySelector(".menu-collapsed-popover")
    ).not.toBeNull();

    await trigger.trigger("pointerdown");
    await trigger.trigger("click");
    await settle();

    expect(document.body.querySelector(".menu-collapsed-popover")).toBeNull();
    expect(handleSelect).toHaveBeenCalledWith("/content");

    wrapper.unmount();
  });

  it("opens and closes the collapsed flyout with ArrowRight and ArrowLeft keys", async () => {
    const wrapper = mountCollapsedMenu(
      () =>
        h(VMenu, { collapsed: true }, () =>
          h(
            VMenuItem,
            {
              id: "/content",
              title: "Content",
            },
            () =>
              h(VMenuItem, {
                id: "/content/posts",
                title: "Posts",
              })
          )
        ),
      { attachTo: document.body }
    );

    const parent = wrapper.findAllComponents(VMenuItem)[0];
    const trigger = parent.get(".menu-item");

    await trigger.trigger("keydown", { key: "ArrowRight" });
    await settle();

    expect(parent.attributes("aria-expanded")).toBe("true");
    expect(
      document.body.querySelector(".menu-collapsed-popover")
    ).not.toBeNull();

    await trigger.trigger("keydown", { key: "ArrowLeft" });
    await settle();

    expect(parent.attributes("aria-expanded")).toBe("false");
    expect(document.body.querySelector(".menu-collapsed-popover")).toBeNull();

    wrapper.unmount();
  });
});
