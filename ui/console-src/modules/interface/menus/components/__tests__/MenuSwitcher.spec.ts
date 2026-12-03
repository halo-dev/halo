/* eslint-disable vue/one-component-per-file -- Local component stubs keep this test isolated. */
import type { Menu } from "@halo-dev/api-client";
import { utils } from "@halo-dev/ui-shared";
import messages from "@intlify/unplugin-vue-i18n/messages";
import { mount } from "@vue/test-utils";
import { createPinia, setActivePinia } from "pinia";
import { beforeEach, describe, expect, it } from "vite-plus/test";
import { defineComponent, h } from "vue";
import { createI18n } from "vue-i18n";
import MenuOperations from "../MenuOperations.vue";
import MenuSwitcher from "../MenuSwitcher.vue";

const VDropdownStub = defineComponent({
  name: "VDropdown",
  setup(_, { slots }) {
    return () =>
      h("div", [...(slots.default?.() ?? []), ...(slots.popper?.() ?? [])]);
  },
});

const VDropdownItemStub = defineComponent({
  name: "VDropdownItem",
  props: {
    checkable: Boolean,
    selected: Boolean,
    disabled: Boolean,
  },
  emits: ["click"],
  setup(props, { emit, slots }) {
    return () =>
      h(
        "button",
        {
          type: "button",
          disabled: props.disabled,
          "data-dropdown-item": "",
          "data-selected": props.selected,
          onClick: () => emit("click"),
        },
        [
          ...(slots["prefix-icon"]?.() ?? []),
          ...(slots.default?.() ?? []),
          ...(slots["suffix-icon"]?.() ?? []),
        ]
      );
  },
});

const i18n = createI18n({
  legacy: false,
  locale: "en",
  messages,
});

const stubs = {
  VDropdown: VDropdownStub,
  VDropdownItem: VDropdownItemStub,
  VDropdownDivider: true,
  VTag: { template: "<span class='tag'><slot /></span>" },
  VStatusDot: { template: "<span class='status-dot' />" },
  IconAddCircle: true,
  IconArrowDownLine: true,
  IconCheck: true,
  IconMore: true,
};

function createMenu(name: string, displayName: string, deleting = false): Menu {
  return {
    apiVersion: "v1alpha1",
    kind: "Menu",
    metadata: {
      name,
      ...(deleting ? { deletionTimestamp: "2026-01-01T00:00:00Z" } : {}),
    },
    spec: {
      displayName,
      menuItems: [],
    },
  } as Menu;
}

const primaryMenu = createMenu("primary", "Primary menu");
const footerMenu = createMenu("footer", "Footer menu");
const menus = [primaryMenu, footerMenu];

function mountSwitcherWith(selectedMenu: Menu | undefined) {
  return mount(MenuSwitcher, {
    props: {
      menus,
      selectedMenu,
      primaryMenuName: primaryMenu.metadata.name,
      menuItemCounts: {
        [primaryMenu.metadata.name]: 4,
        [footerMenu.metadata.name]: 2,
      },
    },
    global: {
      plugins: [i18n],
      stubs,
    },
  });
}

function mountSwitcher(selectedMenu: Menu | undefined = primaryMenu) {
  return mountSwitcherWith(selectedMenu);
}

beforeEach(() => {
  setActivePinia(createPinia());
  utils.permission.setUserPermissions(["system:menus:manage"]);
});

describe("MenuSwitcher", () => {
  it("renders the selected menu, primary badge and item count", () => {
    const wrapper = mountSwitcher();
    const trigger = wrapper.find("button");

    expect(trigger.text()).toContain("Primary menu");
    expect(trigger.text()).toContain("Primary");
    expect(trigger.text()).toContain("4 items");
    expect(trigger.attributes("aria-label")).toBe("Switch menu: Primary menu");
  });

  it("emits select when another menu is chosen", async () => {
    const wrapper = mountSwitcher();
    const footerItem = wrapper
      .findAll("[data-dropdown-item]")
      .find((item) => item.text().includes("Footer menu"));

    expect(footerItem).toBeDefined();
    await footerItem?.trigger("click");

    expect(wrapper.emitted("select")).toHaveLength(1);
    expect(wrapper.emitted("select")?.[0]).toEqual([footerMenu]);
  });

  it("only renders the create action with menu manage permission", async () => {
    const wrapper = mountSwitcher();
    const createItem = wrapper
      .findAll("[data-dropdown-item]")
      .find((item) => item.text().includes("Create menu"));

    expect(createItem).toBeDefined();
    await createItem?.trigger("click");
    expect(wrapper.emitted("create")).toHaveLength(1);

    utils.permission.setUserPermissions([]);
    const readOnlyWrapper = mountSwitcher();
    expect(readOnlyWrapper.text()).not.toContain("Create menu");
  });

  it("shows a placeholder when no menu is selected", () => {
    const wrapper = mountSwitcherWith(undefined);
    expect(wrapper.find("button").text()).toContain("Select a menu");
  });

  it("shows the primary badge even when the display name already matches", () => {
    const primaryNamedMenu = createMenu("primary", "Primary");
    const wrapper = mount(MenuSwitcher, {
      props: {
        menus: [primaryNamedMenu],
        selectedMenu: primaryNamedMenu,
        primaryMenuName: primaryNamedMenu.metadata.name,
        menuItemCounts: {
          [primaryNamedMenu.metadata.name]: 2,
        },
      },
      global: {
        plugins: [i18n],
        stubs,
      },
    });

    expect(wrapper.find("button").text()).toContain("Primary");
    expect(wrapper.find("button").find(".tag-wrapper").exists()).toBe(true);
    expect(
      wrapper
        .findAll("[data-dropdown-item]")
        .find((item) => item.text().includes("Primary"))
        ?.find(".tag-wrapper")
        .exists()
    ).toBe(true);
  });
});

function mountOperations(menu: Menu) {
  return mount(MenuOperations, {
    props: {
      menu,
      primaryMenuName: primaryMenu.metadata.name,
    },
    global: {
      plugins: [i18n],
      stubs,
    },
  });
}

describe("MenuOperations", () => {
  it("disables deleting the primary menu", () => {
    const wrapper = mountOperations(primaryMenu);
    const items = wrapper.findAll("[data-dropdown-item]");

    expect(
      items.some((item) => item.text().includes("Set as primary menu"))
    ).toBe(false);
    expect(
      items
        .find((item) => item.text().includes("Delete"))
        ?.attributes("disabled")
    ).toBeDefined();
  });

  it("emits the menu actions", async () => {
    const wrapper = mountOperations(footerMenu);
    const items = wrapper.findAll("[data-dropdown-item]");

    await items
      .find((item) => item.text().includes("Set as primary menu"))
      ?.trigger("click");
    await items.find((item) => item.text() === "Edit")?.trigger("click");
    await items.find((item) => item.text() === "Copy")?.trigger("click");
    await items.find((item) => item.text() === "Delete")?.trigger("click");

    expect(wrapper.emitted("set-primary")).toHaveLength(1);
    expect(wrapper.emitted("edit")).toHaveLength(1);
    expect(wrapper.emitted("clone")).toHaveLength(1);
    expect(wrapper.emitted("delete")).toHaveLength(1);
  });

  it("does not render without menu manage permission", () => {
    utils.permission.setUserPermissions([]);
    const wrapper = mountOperations(primaryMenu);

    expect(wrapper.find("button").exists()).toBe(false);
  });
});
