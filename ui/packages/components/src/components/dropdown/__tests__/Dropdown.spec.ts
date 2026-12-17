/* eslint-disable vue/one-component-per-file -- Test-local trigger hosts keep the async and tooltip cases isolated. */
import { mount } from "@vue/test-utils";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
import {
  defineComponent,
  h,
  nextTick,
  onMounted,
  ref,
  Teleport,
  type VNode,
  withDirectives,
  withModifiers,
} from "vue";
import { VActionBar } from "../../action-bar";
import { VButton } from "../../button";
import { VDialog } from "../../dialog";
import { VDrawer } from "../../drawer";
import { VModal } from "../../modal";
import { VPopover } from "../../popover";
import { VTooltipComponent } from "../../tooltip";
import { vClosePopper } from "../closePopper";
import { VDropdown, VDropdownItem } from "../index";

class ResizeObserverMock {
  constructor(readonly callback: ResizeObserverCallback) {}

  observe() {
    this.callback([], this as unknown as ResizeObserver);
  }

  unobserve() {}

  disconnect() {}
}

async function settle() {
  await nextTick();
  await nextTick();
}

async function flushTimers() {
  await new Promise((resolve) => setTimeout(resolve, 0));
  await settle();
}

function isHidden(element: HTMLElement) {
  let current: HTMLElement | null = element;

  while (current) {
    if (current.style.display === "none") {
      return true;
    }

    current = current.parentElement;
  }

  return false;
}

function getMenus() {
  return Array.from(
    document.body.querySelectorAll<HTMLElement>("[role='menu']")
  ).filter((element) => !isHidden(element));
}

function getItems(role = "menuitem") {
  return Array.from(
    document.body.querySelectorAll<HTMLElement>(`[role='${role}']`)
  );
}

function dispatchKeydown(target: EventTarget, key: string, code = key) {
  target.dispatchEvent(
    new KeyboardEvent("keydown", {
      key,
      code,
      bubbles: true,
      cancelable: true,
    })
  );
}

async function clickElement(element: Element) {
  element.dispatchEvent(new MouseEvent("click", { bubbles: true }));
  await settle();
}

function mountDropdown(
  props: Record<string, unknown> = {},
  options: { autoHideItem?: boolean } = {}
) {
  const clicks: MouseEvent[] = [];
  const wrapper = mount(VDropdown, {
    props,
    slots: {
      default: () =>
        h(
          "button",
          {
            type: "button",
            "data-testid": "trigger",
          },
          "Open"
        ),
      popper: () => [
        h(
          VDropdownItem,
          {
            "data-testid": "first-item",
            onClick: (event: MouseEvent) => clicks.push(event),
          },
          () => "First"
        ),
        h(
          VDropdownItem,
          {
            "data-testid": "second-item",
            onClick: (event: MouseEvent) => clicks.push(event),
          },
          () => "Second"
        ),
        h(
          VDropdownItem,
          {
            "data-testid": "disabled-item",
            disabled: true,
            onClick: (event: MouseEvent) => clicks.push(event),
          },
          () => "Disabled"
        ),
        ...(options.autoHideItem
          ? [
              withDirectives(
                h(
                  "button",
                  {
                    type: "button",
                    "data-testid": "close-popper",
                  },
                  "Close"
                ),
                [[vClosePopper]]
              ),
            ]
          : []),
      ],
    },
    attachTo: document.body,
  });

  return { wrapper, clicks };
}

async function openDropdown(wrapper: ReturnType<typeof mount>) {
  await wrapper.get("[data-testid='trigger']").trigger("click");
  await settle();
  await flushTimers();
}

function createStandaloneDropdown() {
  return h(VDropdown, null, {
    default: () =>
      h(
        "button",
        {
          type: "button",
          "data-testid": "inner-trigger",
        },
        "更多"
      ),
    popper: () => [
      h(VDropdownItem, { "data-testid": "inner-item" }, () => "分组7"),
    ],
  });
}

function mountMenuWithOverlay(overlay: VNode) {
  return mount(VDropdown, {
    props: { unmountOnHide: false },
    slots: {
      default: () =>
        h(
          "button",
          { type: "button", "data-testid": "parent-trigger" },
          "Parent"
        ),
      popper: () => [overlay],
    },
    attachTo: document.body,
  });
}

beforeEach(() => {
  vi.stubGlobal("ResizeObserver", ResizeObserverMock);
  Element.prototype.scrollIntoView = vi.fn();
});

afterEach(() => {
  document.body.innerHTML = "";
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

describe("Dropdown", () => {
  it("opens on trigger click and exposes menu semantics", async () => {
    const { wrapper } = mountDropdown({
      class: "custom-dropdown",
      style: "color: red;",
    });
    const trigger = wrapper.get("[data-testid='trigger']");

    expect(trigger.classes()).toContain("custom-dropdown");
    expect(trigger.attributes("style")).toContain("color: red");
    expect(trigger.attributes("aria-haspopup")).toBe("menu");
    expect(trigger.attributes("aria-expanded")).toBe("false");
    expect(getMenus()).toHaveLength(0);

    await openDropdown(wrapper);

    expect(wrapper.emitted("update:shown")?.[0]).toEqual([true]);
    expect(wrapper.emitted("show")).toHaveLength(1);
    expect(wrapper.emitted("apply-show")).toHaveLength(1);
    expect(trigger.attributes("aria-expanded")).toBe("true");
    expect(getMenus()).toHaveLength(1);
    expect(getItems()).toHaveLength(3);
    expect(getItems()[0].getAttribute("role")).toBe("menuitem");
    expect(getMenus()[0].classList).toContain("v-dropdown-content");
    expect(getMenus()[0].getAttribute("data-halo-overlay")).toBe("dropdown");

    wrapper.unmount();
  }, 15_000);

  it("opens from a VButton trigger without losing the native click event", async () => {
    const parentClick = vi.fn();
    const bodyClick = vi.fn();
    document.body.addEventListener("click", bodyClick);

    const wrapper = mount(VDropdown, {
      attrs: {
        class: "custom-dropdown",
        onClick: withModifiers(parentClick, ["stop"]),
      },
      slots: {
        default: () =>
          h(VButton, { "data-testid": "button-trigger" }, () => "Open"),
        popper: () => [
          h(VDropdownItem, { onClick: () => undefined }, () => "Action"),
        ],
      },
      attachTo: document.body,
    });
    const trigger = wrapper.get("[data-testid='button-trigger']");

    expect(trigger.classes()).toContain("custom-dropdown");

    await trigger.trigger("click");
    await settle();
    await flushTimers();

    expect(parentClick).toHaveBeenCalledOnce();
    expect(bodyClick).not.toHaveBeenCalled();
    expect(getMenus()).toHaveLength(1);
    expect(trigger.attributes("aria-expanded")).toBe("true");

    wrapper.unmount();
    document.body.removeEventListener("click", bodyClick);
  }, 15_000);

  it("opens when the trigger stops click propagation", async () => {
    const wrapper = mount(VDropdown, {
      slots: {
        default: () =>
          h(
            "button",
            {
              type: "button",
              "data-testid": "trigger",
              onClick: withModifiers(() => undefined, ["stop"]),
            },
            "Open"
          ),
        popper: () => [
          h(VDropdownItem, { onClick: () => undefined }, () => "Action"),
        ],
      },
      attachTo: document.body,
    });

    await openDropdown(wrapper);

    expect(
      wrapper.get("[data-testid='trigger']").attributes("aria-expanded")
    ).toBe("true");
    expect(getMenus()).toHaveLength(1);

    wrapper.unmount();
  }, 15_000);

  it("opens from a component trigger wrapped in a tooltip", async () => {
    const TooltipTrigger = defineComponent({
      inheritAttrs: false,
      setup(_, { attrs }) {
        return () =>
          h(
            VTooltipComponent,
            { title: "Tooltip" },
            {
              default: () =>
                h(
                  "button",
                  {
                    ...attrs,
                    type: "button",
                    "data-testid": "tooltip-trigger",
                  },
                  "Open"
                ),
            }
          );
      },
    });

    const wrapper = mount(VDropdown, {
      slots: {
        default: () => h(TooltipTrigger),
        popper: () => [
          h(VDropdownItem, { onClick: () => undefined }, () => "Action"),
        ],
      },
      attachTo: document.body,
    });
    const trigger = wrapper.get("[data-testid='tooltip-trigger']");

    await trigger.trigger("click");
    await settle();
    await flushTimers();

    expect(trigger.attributes("aria-expanded")).toBe("true");
    expect(getMenus()).toHaveLength(1);

    wrapper.unmount();
  }, 15_000);

  it("opens from a component whose root is an SVG element", async () => {
    const SvgTrigger = defineComponent({
      inheritAttrs: false,
      setup(_, { attrs }) {
        return () =>
          h(
            "svg",
            {
              ...attrs,
              "data-testid": "svg-trigger",
              viewBox: "0 0 10 10",
            },
            [h("path", { d: "M0 0h10v10H0z" })]
          );
      },
    });

    const wrapper = mount(VDropdown, {
      slots: {
        default: () =>
          h(SvgTrigger, {
            onClick: withModifiers(() => undefined, ["stop"]),
          }),
        popper: () => [
          h(VDropdownItem, { onClick: () => undefined }, () => "Action"),
        ],
      },
      attachTo: document.body,
    });
    const trigger = wrapper.get("[data-testid='svg-trigger']");

    await trigger.trigger("click");
    await settle();
    await flushTimers();

    expect(trigger.attributes("aria-expanded")).toBe("true");
    expect(getMenus()).toHaveLength(1);

    wrapper.unmount();
  }, 15_000);

  it("opens when the trigger element is rendered after mount", async () => {
    const DelayedTrigger = defineComponent({
      inheritAttrs: false,
      setup(_, { attrs }) {
        const ready = ref(false);

        onMounted(() => {
          setTimeout(() => {
            ready.value = true;
          }, 0);
        });

        return () =>
          ready.value
            ? h(
                "button",
                {
                  ...attrs,
                  type: "button",
                  "data-testid": "delayed-trigger",
                },
                "Open"
              )
            : h("span", "Loading");
      },
    });

    const wrapper = mount(VDropdown, {
      slots: {
        default: () => h(DelayedTrigger),
        popper: () => [
          h(VDropdownItem, { onClick: () => undefined }, () => "Action"),
        ],
      },
      attachTo: document.body,
    });

    await flushTimers();

    const trigger = wrapper.get("[data-testid='delayed-trigger']");

    await trigger.trigger("click");
    await settle();
    await flushTimers();

    expect(trigger.attributes("aria-expanded")).toBe("true");
    expect(getMenus()).toHaveLength(1);

    wrapper.unmount();
  }, 15_000);

  it("emits apply-show after the menu content mounts", async () => {
    const menuCounts: number[] = [];
    const wrapper = mount(VDropdown, {
      attrs: {
        onApplyShow: () => menuCounts.push(getMenus().length),
      },
      slots: {
        default: () =>
          h("button", { "data-testid": "trigger", type: "button" }, "Open"),
        popper: () => [
          h(VDropdownItem, { onClick: () => undefined }, () => "Action"),
        ],
      },
      attachTo: document.body,
    });

    await openDropdown(wrapper);

    expect(menuCounts).toEqual([1]);

    wrapper.unmount();
  });

  it("stays programmatic when triggers is empty", async () => {
    const { wrapper } = mountDropdown({ triggers: [] });

    await wrapper.get("[data-testid='trigger']").trigger("click");
    await settle();

    expect(getMenus()).toHaveLength(0);
    expect(wrapper.emitted("update:shown")).toBeUndefined();

    await wrapper.setProps({ shown: true });
    await settle();

    expect(getMenus()).toHaveLength(1);

    wrapper.unmount();
  });

  it("keeps click as a fallback for hover triggers", async () => {
    const { wrapper } = mountDropdown({ triggers: ["hover"] });

    await openDropdown(wrapper);

    expect(getMenus()).toHaveLength(1);

    wrapper.unmount();
  });

  it("applies a directive on the component root", async () => {
    const directive = {
      mounted: (element: HTMLElement) => element.remove(),
    };
    const wrapper = mount({
      render: () =>
        withDirectives(
          h(VDropdown, null, {
            default: () =>
              h(
                "button",
                { type: "button", "data-testid": "guarded-trigger" },
                "Open"
              ),
          }),
          [[directive]]
        ),
    });

    await settle();

    expect(
      document.body.querySelector("[data-testid='guarded-trigger']")
    ).toBeNull();

    wrapper.unmount();
  });

  it("opens when a VDropdownItem is used as the trigger", async () => {
    const wrapper = mount(VDropdown, {
      slots: {
        default: () =>
          h(
            VDropdownItem,
            { "data-testid": "item-trigger" },
            () => "More actions"
          ),
        popper: () => [
          h(VDropdownItem, { onClick: () => undefined }, () => "Action"),
        ],
      },
      attachTo: document.body,
    });

    const trigger = wrapper.get("[data-testid='item-trigger']");

    expect(trigger.attributes("role")).toBe("button");
    expect(trigger.attributes("tabindex")).toBe("0");

    await trigger.trigger("click");
    await settle();

    expect(getMenus()).toHaveLength(1);

    wrapper.unmount();
  });

  it("moves the highlighted item with arrow, Home and End keys", async () => {
    const { wrapper } = mountDropdown();
    await openDropdown(wrapper);

    const menu = getMenus()[0];
    const items = getItems();

    expect(document.activeElement).toBe(menu);

    dispatchKeydown(menu, "ArrowDown");
    await settle();

    expect(document.activeElement).toBe(items[0]);
    expect(items[0].hasAttribute("data-highlighted")).toBe(true);

    dispatchKeydown(items[0], "ArrowDown");
    await settle();

    expect(document.activeElement).toBe(items[1]);
    expect(items[1].hasAttribute("data-highlighted")).toBe(true);

    dispatchKeydown(items[1], "ArrowUp");
    await settle();

    expect(document.activeElement).toBe(items[0]);

    dispatchKeydown(items[0], "End");
    await settle();

    // Disabled items are skipped.
    expect(document.activeElement).toBe(items[1]);

    dispatchKeydown(items[1], "Home");
    await settle();

    expect(document.activeElement).toBe(items[0]);

    wrapper.unmount();
  }, 15_000);

  it("moves focus between plain menu items rendered by consumers", async () => {
    const wrapper = mount(VDropdown, {
      slots: {
        default: () =>
          h("button", { type: "button", "data-testid": "trigger" }, "Open"),
        popper: () => [
          h("button", { role: "menuitem", type: "button" }, "First"),
          h("button", { role: "menuitem", type: "button" }, "Second"),
          h("button", { role: "menuitem", type: "button" }, "Third"),
        ],
      },
      attachTo: document.body,
    });

    await openDropdown(wrapper);

    const menu = getMenus()[0];
    const items = getItems();

    dispatchKeydown(menu, "ArrowDown");
    await settle();
    expect(document.activeElement).toBe(items[0]);

    dispatchKeydown(items[0], "ArrowDown");
    await settle();
    expect(document.activeElement).toBe(items[1]);

    dispatchKeydown(items[1], "End");
    await settle();
    expect(document.activeElement).toBe(items[2]);

    dispatchKeydown(items[2], "Home");
    await settle();
    expect(document.activeElement).toBe(items[0]);

    dispatchKeydown(items[0], "ArrowUp");
    await settle();
    expect(document.activeElement).toBe(items[2]);

    wrapper.unmount();
  }, 15_000);

  it("navigates and activates plain buttons rendered by consumers", async () => {
    const clicks: string[] = [];
    const wrapper = mount(VDropdown, {
      slots: {
        default: () =>
          h("button", { type: "button", "data-testid": "trigger" }, "Open"),
        popper: () => [
          h(
            "button",
            {
              type: "button",
              "data-testid": "first-button",
              onClick: () => clicks.push("first"),
            },
            "First"
          ),
          h(
            "button",
            {
              type: "button",
              "data-testid": "second-button",
              onClick: () => clicks.push("second"),
            },
            "Second"
          ),
        ],
      },
      attachTo: document.body,
    });

    await openDropdown(wrapper);

    const menu = getMenus()[0];
    const items = getItems("menuitem");
    const buttons = Array.from(menu.querySelectorAll("button"));

    expect(items).toHaveLength(0);
    expect(buttons).toHaveLength(2);

    dispatchKeydown(menu, "ArrowDown");
    await settle();
    expect(document.activeElement).toBe(buttons[0]);

    dispatchKeydown(buttons[0], "ArrowDown");
    await settle();
    expect(document.activeElement).toBe(buttons[1]);

    dispatchKeydown(buttons[1], "Enter");
    await settle();
    expect(clicks).toEqual(["second"]);

    dispatchKeydown(buttons[1], "ArrowUp");
    await settle();
    dispatchKeydown(buttons[0], " ", "Space");
    await settle();
    expect(clicks).toEqual(["second", "first"]);

    wrapper.unmount();
  }, 15_000);

  it("activates items with Enter and Space, then restores focus", async () => {
    const { wrapper, clicks } = mountDropdown();
    const trigger = wrapper.get("[data-testid='trigger']");

    await openDropdown(wrapper);
    dispatchKeydown(getMenus()[0], "ArrowDown");
    await settle();
    dispatchKeydown(getItems()[0], "Enter");
    await settle();
    await flushTimers();

    expect(clicks).toHaveLength(1);
    expect(getMenus()).toHaveLength(0);
    expect(document.activeElement).toBe(trigger.element);

    await openDropdown(wrapper);
    dispatchKeydown(getMenus()[0], "ArrowDown");
    await settle();
    dispatchKeydown(getItems()[0], "ArrowDown");
    await settle();
    dispatchKeydown(getItems()[1], " ", "Space");
    await settle();
    await flushTimers();

    expect(clicks).toHaveLength(2);
    expect(getMenus()).toHaveLength(0);
    expect(document.activeElement).toBe(trigger.element);

    wrapper.unmount();
  }, 20_000);

  it("closes on Escape and returns focus to the trigger", async () => {
    const { wrapper } = mountDropdown();
    const trigger = wrapper.get("[data-testid='trigger']");

    await openDropdown(wrapper);

    window.dispatchEvent(
      new KeyboardEvent("keydown", {
        key: "Escape",
        code: "Escape",
        bubbles: true,
        cancelable: true,
      })
    );
    await settle();
    await flushTimers();

    expect(wrapper.emitted("update:shown")?.at(-1)).toEqual([false]);
    expect(getMenus()).toHaveLength(0);
    expect(document.activeElement).toBe(trigger.element);

    wrapper.unmount();
  }, 15_000);

  it("does not activate a disabled item", async () => {
    const { wrapper, clicks } = mountDropdown();
    await openDropdown(wrapper);

    const disabledItem = document.body.querySelector<HTMLElement>(
      "[data-testid='disabled-item']"
    );

    expect(disabledItem).not.toBeNull();
    expect(disabledItem?.getAttribute("aria-disabled")).toBe("true");

    await clickElement(disabledItem as HTMLElement);

    expect(clicks).toHaveLength(0);
    expect(getMenus()).toHaveLength(1);

    wrapper.unmount();
  });

  it("supports hide and a controlled shown prop", async () => {
    const { wrapper } = mountDropdown({ shown: false });

    expect(getMenus()).toHaveLength(0);

    await wrapper.setProps({ shown: true });
    await settle();
    await flushTimers();

    expect(getMenus()).toHaveLength(1);

    await wrapper.setProps({ shown: false });
    await settle();

    expect(getMenus()).toHaveLength(0);

    await openDropdown(wrapper);
    expect(wrapper.emitted("update:shown")?.at(-1)).toEqual([true]);
    expect(getMenus()).toHaveLength(0);

    (wrapper.vm as unknown as { hide: () => void }).hide();
    await settle();

    expect(wrapper.emitted("update:shown")?.at(-1)).toEqual([false]);
    expect(getMenus()).toHaveLength(0);

    wrapper.unmount();
  }, 15_000);

  it("keeps the menu open when the controlled parent rejects closing", async () => {
    const { wrapper } = mountDropdown({ shown: true });
    await settle();
    await flushTimers();
    expect(getMenus()).toHaveLength(1);

    window.dispatchEvent(
      new KeyboardEvent("keydown", {
        key: "Escape",
        code: "Escape",
        bubbles: true,
        cancelable: true,
      })
    );
    await settle();

    expect(wrapper.emitted("update:shown")?.at(-1)).toEqual([false]);
    expect(getMenus()).toHaveLength(1);

    (wrapper.vm as unknown as { hide: () => void }).hide();
    await settle();

    expect(wrapper.emitted("update:shown")?.at(-1)).toEqual([false]);
    expect(getMenus()).toHaveLength(1);

    wrapper.unmount();
  }, 15_000);

  it("stays closed when the controlled parent rejects opening", async () => {
    const { wrapper } = mountDropdown({ shown: false });

    await wrapper.get("[data-testid='trigger']").trigger("click");
    await settle();

    expect(wrapper.emitted("update:shown")?.at(-1)).toEqual([true]);
    expect(getMenus()).toHaveLength(0);

    (wrapper.vm as unknown as { show: () => void }).show();
    await settle();

    expect(wrapper.emitted("update:shown")?.at(-1)).toEqual([true]);
    expect(getMenus()).toHaveLength(0);

    wrapper.unmount();
  }, 15_000);

  it("marks checkable items as radio menu items", async () => {
    const wrapper = mount(VDropdown, {
      props: { shown: true },
      slots: {
        default: () => h("button", { type: "button" }, "Open"),
        popper: () => [
          h(
            VDropdownItem,
            { checkable: true, selected: true },
            () => "Ascending"
          ),
          h(
            VDropdownItem,
            { checkable: true, selected: false },
            () => "Descending"
          ),
        ],
      },
      attachTo: document.body,
    });

    await settle();
    await flushTimers();

    const items = getItems("menuitemradio");

    expect(items).toHaveLength(2);
    expect(items[0].getAttribute("aria-checked")).toBe("true");
    expect(items[1].getAttribute("aria-checked")).toBe("false");
    expect(items[0].classList).toContain("dropdown-item-wrapper--default");
    expect(items[0].classList).toContain(
      "dropdown-item-wrapper--default--selected"
    );

    wrapper.unmount();
  });

  it("renders the arrow by default and allows hiding it", async () => {
    const { wrapper } = mountDropdown();

    await openDropdown(wrapper);
    expect(document.body.querySelector(".v-dropdown-arrow")).not.toBeNull();

    wrapper.unmount();

    const { wrapper: withoutArrow } = mountDropdown({ arrow: false });

    await openDropdown(withoutArrow);
    expect(document.body.querySelector(".v-dropdown-arrow")).toBeNull();

    withoutArrow.unmount();
  });

  it("keeps the menu open on outside interaction when auto-hide is false", async () => {
    const { wrapper } = mountDropdown({ autoHide: false });
    await openDropdown(wrapper);

    const outside = document.createElement("input");
    document.body.appendChild(outside);

    outside.focus();
    await flushTimers();

    expect(getMenus()).toHaveLength(1);

    document.body.dispatchEvent(
      new MouseEvent("pointerdown", { bubbles: true })
    );
    await flushTimers();

    expect(getMenus()).toHaveLength(1);

    await wrapper.setProps({ autoHide: true });
    document.body.dispatchEvent(
      new MouseEvent("pointerdown", { bubbles: true })
    );
    await flushTimers();

    expect(getMenus()).toHaveLength(0);

    outside.remove();
    wrapper.unmount();
  }, 15_000);

  it("closes through the vClosePopper directive", async () => {
    const { wrapper } = mountDropdown({}, { autoHideItem: true });
    await openDropdown(wrapper);

    const closeButton = document.body.querySelector<HTMLElement>(
      "[data-testid='close-popper']"
    );

    expect(closeButton).not.toBeNull();
    await clickElement(closeButton as HTMLElement);

    expect(getMenus()).toHaveLength(0);

    wrapper.unmount();
  });

  it("keeps the parent menu open for a nested dropdown and closes both on selection", async () => {
    const nestedClicks = vi.fn();
    const wrapper = mount(VDropdown, {
      slots: {
        default: () =>
          h(
            "button",
            { type: "button", "data-testid": "parent-trigger" },
            "Parent"
          ),
        popper: () => [
          h(
            VDropdown,
            { triggers: ["click"] },
            {
              default: () =>
                h(
                  VDropdownItem,
                  { "data-testid": "nested-trigger" },
                  () => "More actions"
                ),
              popper: () => [
                h(
                  VDropdownItem,
                  {
                    "data-testid": "nested-item",
                    onClick: nestedClicks,
                  },
                  () => "Nested action"
                ),
              ],
            }
          ),
        ],
      },
      attachTo: document.body,
    });

    await wrapper.get("[data-testid='parent-trigger']").trigger("click");
    await settle();
    await flushTimers();
    expect(getMenus()).toHaveLength(1);

    const nestedTrigger = document.body.querySelector<HTMLElement>(
      "[data-testid='nested-trigger']"
    );

    expect(nestedTrigger).not.toBeNull();
    await clickElement(nestedTrigger as HTMLElement);
    await flushTimers();
    expect(getMenus()).toHaveLength(2);

    const nestedItem = document.body.querySelector<HTMLElement>(
      "[data-testid='nested-item']"
    );

    expect(nestedItem).not.toBeNull();
    await clickElement(nestedItem as HTMLElement);
    await flushTimers();

    expect(nestedClicks).toHaveBeenCalledOnce();
    expect(getMenus()).toHaveLength(0);

    wrapper.unmount();
  }, 20_000);

  it("opens a standalone dropdown inside a modal rendered from a menu item", async () => {
    const ModalHost = defineComponent({
      setup() {
        const visible = ref(false);

        return () =>
          h("div", [
            h(
              VDropdownItem,
              {
                "data-testid": "open-modal",
                onClick: () => {
                  visible.value = true;
                },
              },
              () => "从附件库选择"
            ),
            visible.value
              ? h(
                  VModal,
                  { title: "选择附件", mountToBody: true },
                  {
                    default: () =>
                      h(VDropdown, null, {
                        default: () =>
                          h(
                            "button",
                            {
                              type: "button",
                              "data-testid": "inner-trigger",
                            },
                            "更多"
                          ),
                        popper: () => [
                          h(
                            VDropdownItem,
                            { "data-testid": "inner-item" },
                            () => "分组7"
                          ),
                        ],
                      }),
                  }
                )
              : null,
          ]);
      },
    });

    const wrapper = mount(VDropdown, {
      props: { unmountOnHide: false },
      slots: {
        default: () =>
          h(
            "button",
            { type: "button", "data-testid": "parent-trigger" },
            "Parent"
          ),
        popper: () => [h(ModalHost)],
      },
      attachTo: document.body,
    });

    await wrapper.get("[data-testid='parent-trigger']").trigger("click");
    await settle();
    await flushTimers();

    const openModal = document.body.querySelector<HTMLElement>(
      "[data-testid='open-modal']"
    );
    expect(openModal).not.toBeNull();
    await clickElement(openModal as HTMLElement);
    await flushTimers();

    const innerTrigger = document.body.querySelector<HTMLElement>(
      "[data-testid='inner-trigger']"
    );
    expect(innerTrigger).not.toBeNull();
    expect(innerTrigger?.getAttribute("role")).toBeNull();

    await clickElement(innerTrigger as HTMLElement);
    await flushTimers();

    const innerItem = document.body.querySelector<HTMLElement>(
      "[data-testid='inner-item']"
    );
    expect(innerItem).not.toBeNull();
    expect(innerItem?.getAttribute("role")).toBe("menuitem");

    wrapper.unmount();
  }, 20_000);

  it.each([
    {
      name: "drawer",
      overlay: () =>
        h(
          VDrawer,
          { title: "选择附件", visible: true },
          { default: () => createStandaloneDropdown() }
        ),
    },
    {
      name: "dialog",
      overlay: () =>
        h(
          VDialog,
          { title: "选择附件", defaultVisible: true },
          { default: () => createStandaloneDropdown() }
        ),
    },
    {
      name: "popover",
      overlay: () =>
        h(
          VPopover,
          { open: true },
          {
            default: () => h("button", { type: "button" }, "Open"),
            content: () => createStandaloneDropdown(),
          }
        ),
    },
    {
      name: "action bar",
      overlay: () =>
        h(
          VActionBar,
          { open: true },
          { default: () => createStandaloneDropdown() }
        ),
    },
  ])(
    "opens a standalone dropdown inside a $name rendered from a menu",
    async ({ overlay }) => {
      const wrapper = mountMenuWithOverlay(overlay());

      await wrapper.get("[data-testid='parent-trigger']").trigger("click");
      await settle();
      await flushTimers();

      const innerTrigger = document.body.querySelector<HTMLElement>(
        "[data-testid='inner-trigger']"
      );
      expect(innerTrigger).not.toBeNull();
      expect(innerTrigger?.getAttribute("role")).toBeNull();

      await clickElement(innerTrigger as HTMLElement);
      await flushTimers();

      const innerItem = document.body.querySelector<HTMLElement>(
        "[data-testid='inner-item']"
      );
      expect(innerItem).not.toBeNull();
      expect(innerItem?.getAttribute("role")).toBe("menuitem");

      wrapper.unmount();
    },
    20_000
  );

  it("exposes submenu semantics on the nested trigger", async () => {
    const wrapper = mount(VDropdown, {
      slots: {
        default: () =>
          h(
            "button",
            { type: "button", "data-testid": "parent-trigger" },
            "Parent"
          ),
        popper: () => [
          h(
            VDropdown,
            { triggers: ["click"] },
            {
              default: () =>
                h(
                  VDropdownItem,
                  { "data-testid": "nested-trigger" },
                  () => "More actions"
                ),
              popper: () => [
                h(
                  VDropdownItem,
                  { "data-testid": "nested-item" },
                  () => "Nested action"
                ),
              ],
            }
          ),
        ],
      },
      attachTo: document.body,
    });

    await wrapper.get("[data-testid='parent-trigger']").trigger("click");
    await settle();
    await flushTimers();

    const nestedTrigger = document.body.querySelector<HTMLElement>(
      "[data-testid='nested-trigger']"
    );

    expect(nestedTrigger).not.toBeNull();
    expect(nestedTrigger?.getAttribute("role")).toBe("menuitem");
    expect(nestedTrigger?.getAttribute("aria-haspopup")).toBe("menu");
    expect(nestedTrigger?.getAttribute("aria-expanded")).toBe("false");
    await clickElement(nestedTrigger as HTMLElement);
    await flushTimers();

    expect(getMenus()).toHaveLength(2);
    expect(nestedTrigger?.getAttribute("aria-expanded")).toBe("true");
    expect(nestedTrigger?.getAttribute("aria-controls")).toBe(getMenus()[1].id);

    wrapper.unmount();
  }, 20_000);

  it("opens a nested dropdown after hovering its trigger", async () => {
    const wrapper = mount(VDropdown, {
      slots: {
        default: () =>
          h(
            "button",
            { type: "button", "data-testid": "hover-parent-trigger" },
            "Parent"
          ),
        popper: () => [
          h(
            VDropdown,
            { triggers: ["click"] },
            {
              default: () =>
                h(
                  VDropdownItem,
                  { "data-testid": "hover-nested-trigger" },
                  () => "More actions"
                ),
              popper: () => [
                h(
                  VDropdownItem,
                  { "data-testid": "hover-nested-item" },
                  () => "Nested action"
                ),
              ],
            }
          ),
        ],
      },
      attachTo: document.body,
    });

    await wrapper.get("[data-testid='hover-parent-trigger']").trigger("click");
    await settle();
    await flushTimers();

    const nestedTrigger = document.body.querySelector<HTMLElement>(
      "[data-testid='hover-nested-trigger']"
    );

    expect(nestedTrigger).not.toBeNull();
    const pointerMove = new MouseEvent("pointermove", { bubbles: true });
    Object.defineProperty(pointerMove, "pointerType", { value: "mouse" });
    nestedTrigger?.dispatchEvent(pointerMove);
    await new Promise((resolve) => setTimeout(resolve, 150));
    await settle();

    expect(getMenus()).toHaveLength(2);
    expect(nestedTrigger?.getAttribute("aria-expanded")).toBe("true");

    wrapper.unmount();
  }, 20_000);

  it("places a nested dropdown beside its trigger as a submenu", async () => {
    const wrapper = mount(VDropdown, {
      slots: {
        default: () =>
          h(
            "button",
            { type: "button", "data-testid": "submenu-parent-trigger" },
            "Parent"
          ),
        popper: () => [
          h(
            VDropdown,
            { triggers: ["click"] },
            {
              default: () =>
                h(
                  VDropdownItem,
                  { "data-testid": "submenu-nested-trigger" },
                  () => "More actions"
                ),
              popper: () => [
                h(
                  VDropdownItem,
                  { "data-testid": "submenu-nested-item" },
                  () => "Nested action"
                ),
              ],
            }
          ),
        ],
      },
      attachTo: document.body,
    });

    await wrapper
      .get("[data-testid='submenu-parent-trigger']")
      .trigger("click");
    await settle();
    await flushTimers();

    const nestedTrigger = document.body.querySelector<HTMLElement>(
      "[data-testid='submenu-nested-trigger']"
    );

    expect(nestedTrigger).not.toBeNull();
    await clickElement(nestedTrigger as HTMLElement);
    await flushTimers();

    const menus = getMenus();

    expect(menus).toHaveLength(2);
    expect(menus[1].getAttribute("data-side")).toBe("right");
    expect(menus[1].getAttribute("data-align")).toBe("start");

    wrapper.unmount();
  }, 20_000);

  it("opens and closes a nested dropdown with arrow keys", async () => {
    const wrapper = mount(VDropdown, {
      slots: {
        default: () =>
          h(
            "button",
            { type: "button", "data-testid": "keyboard-parent-trigger" },
            "Parent"
          ),
        popper: () => [
          h(
            VDropdown,
            { triggers: ["click"] },
            {
              default: () =>
                h(
                  VDropdownItem,
                  { "data-testid": "keyboard-nested-trigger" },
                  () => "More actions"
                ),
              popper: () => [
                h(
                  VDropdownItem,
                  { "data-testid": "keyboard-nested-item" },
                  () => "Nested action"
                ),
              ],
            }
          ),
        ],
      },
      attachTo: document.body,
    });

    await wrapper
      .get("[data-testid='keyboard-parent-trigger']")
      .trigger("click");
    await settle();
    await flushTimers();
    expect(getMenus()).toHaveLength(1);

    const nestedTrigger = document.body.querySelector<HTMLElement>(
      "[data-testid='keyboard-nested-trigger']"
    );

    expect(nestedTrigger).not.toBeNull();
    nestedTrigger?.focus();
    dispatchKeydown(nestedTrigger as HTMLElement, "Enter");
    await settle();
    await flushTimers();

    expect(getMenus()).toHaveLength(2);
    expect(nestedTrigger?.getAttribute("aria-expanded")).toBe("true");

    dispatchKeydown(getMenus()[1], "ArrowLeft");
    await settle();
    await flushTimers();

    expect(getMenus()).toHaveLength(1);
    expect(nestedTrigger?.getAttribute("aria-expanded")).toBe("false");

    nestedTrigger?.focus();
    dispatchKeydown(nestedTrigger as HTMLElement, "ArrowRight");
    await settle();
    await flushTimers();

    expect(getMenus()).toHaveLength(2);
    expect(nestedTrigger?.getAttribute("aria-expanded")).toBe("true");

    wrapper.unmount();
  }, 20_000);

  it("keeps popper content and its state when unmount on hide is disabled", async () => {
    const Counter = defineComponent({
      name: "DropdownCounter",
      setup() {
        const count = ref(0);

        return () =>
          h(
            "button",
            {
              type: "button",
              "data-testid": "counter",
              onClick: () => count.value++,
            },
            String(count.value)
          );
      },
    });

    const wrapper = mount(VDropdown, {
      props: { unmountOnHide: false },
      slots: {
        default: () =>
          h("button", { type: "button", "data-testid": "trigger" }, "Open"),
        popper: () => h(Counter),
      },
      attachTo: document.body,
    });

    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("click");
    await settle();
    await flushTimers();

    const counter = document.body.querySelector<HTMLElement>(
      "[data-testid='counter']"
    );

    expect(counter).not.toBeNull();
    await clickElement(counter as HTMLElement);
    expect(counter?.textContent).toBe("1");

    await trigger.trigger("click");
    await settle();
    await new Promise((resolve) => setTimeout(resolve, 200));
    await settle();

    expect(getMenus()).toHaveLength(0);
    expect(
      document.body.querySelector("[data-testid='counter']")
    ).not.toBeNull();

    await trigger.trigger("click");
    await settle();
    await flushTimers();

    expect(
      document.body.querySelector("[data-testid='counter']")?.textContent
    ).toBe("1");

    wrapper.unmount();
  }, 15_000);

  it("returns focus to the trigger when kept content closes", async () => {
    const wrapper = mount(VDropdown, {
      props: { unmountOnHide: false },
      slots: {
        default: () =>
          h("button", { type: "button", "data-testid": "trigger" }, "Open"),
        popper: () => [
          h(VDropdownItem, { onClick: () => undefined }, () => "Action"),
        ],
      },
      attachTo: document.body,
    });

    await openDropdown(wrapper);

    const item = document.body.querySelector<HTMLElement>("[role='menuitem']");

    expect(item).not.toBeNull();
    item?.focus();

    window.dispatchEvent(
      new KeyboardEvent("keydown", {
        key: "Escape",
        code: "Escape",
        bubbles: true,
        cancelable: true,
      })
    );
    await settle();
    await flushTimers();

    expect(getMenus()).toHaveLength(0);
    expect(document.activeElement).toBe(
      wrapper.get("[data-testid='trigger']").element
    );

    wrapper.unmount();
  }, 15_000);

  it("keeps a dialog opened from a menu item mounted when unmount on hide is disabled", async () => {
    const DialogHost = defineComponent({
      name: "DropdownDialogHost",
      setup() {
        const visible = ref(false);

        return () => [
          h(
            VDropdownItem,
            { onClick: () => (visible.value = true) },
            () => "Sync"
          ),
          visible.value
            ? h(
                Teleport,
                { to: "body" },
                h("div", { "data-testid": "dialog" }, "Dialog")
              )
            : null,
        ];
      },
    });

    const wrapper = mount(VDropdown, {
      props: { unmountOnHide: false },
      slots: {
        default: () =>
          h("button", { type: "button", "data-testid": "trigger" }, "Open"),
        popper: () => h(DialogHost),
      },
      attachTo: document.body,
    });

    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("click");
    await settle();
    await flushTimers();

    const item = document.body.querySelector<HTMLElement>("[role='menuitem']");

    expect(item).not.toBeNull();
    await clickElement(item as HTMLElement);
    await settle();

    expect(getMenus()).toHaveLength(0);
    expect(
      document.body.querySelector("[data-testid='dialog']")
    ).not.toBeNull();

    await new Promise((resolve) => setTimeout(resolve, 200));
    await settle();

    expect(
      document.body.querySelector("[data-testid='dialog']")
    ).not.toBeNull();

    await trigger.trigger("click");
    await settle();
    await flushTimers();

    expect(
      document.body.querySelector("[data-testid='dialog']")
    ).not.toBeNull();

    wrapper.unmount();

    expect(document.body.querySelector("[data-testid='dialog']")).toBeNull();
  }, 15_000);

  it("unmounts popper content by default", async () => {
    const Counter = defineComponent({
      name: "DropdownCounter",
      setup() {
        const count = ref(0);

        return () =>
          h(
            "button",
            {
              type: "button",
              "data-testid": "counter",
              onClick: () => count.value++,
            },
            String(count.value)
          );
      },
    });

    const wrapper = mount(VDropdown, {
      slots: {
        default: () =>
          h("button", { type: "button", "data-testid": "trigger" }, "Open"),
        popper: () => h(Counter),
      },
      attachTo: document.body,
    });

    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("click");
    await settle();
    await flushTimers();

    const counter = document.body.querySelector<HTMLElement>(
      "[data-testid='counter']"
    );

    expect(counter).not.toBeNull();
    await clickElement(counter as HTMLElement);
    expect(counter?.textContent).toBe("1");

    await trigger.trigger("click");
    await settle();
    await flushTimers();

    expect(getMenus()).toHaveLength(0);
    expect(document.body.querySelector("[data-testid='counter']")).toBeNull();

    await trigger.trigger("click");
    await settle();
    await flushTimers();

    expect(
      document.body.querySelector("[data-testid='counter']")?.textContent
    ).toBe("0");

    wrapper.unmount();
  }, 15_000);

  for (const unmountOnHide of [true, false]) {
    it(`lets Escape close the enclosing modal after a menu was opened (unmountOnHide: ${unmountOnHide})`, async () => {
      const modalUpdates: boolean[] = [];
      const Host = defineComponent({
        name: "DropdownInModal",
        setup() {
          return () =>
            h(
              VModal,
              {
                visible: true,
                title: "Dropdown",
                "onUpdate:visible": (value: boolean) =>
                  modalUpdates.push(value),
              },
              {
                default: () =>
                  h(
                    VDropdown,
                    { unmountOnHide },
                    {
                      default: () =>
                        h(
                          "button",
                          {
                            type: "button",
                            "data-testid": "modal-trigger",
                          },
                          "Open"
                        ),
                      popper: () => [
                        h(
                          VDropdownItem,
                          { onClick: () => undefined },
                          () => "Item"
                        ),
                      ],
                    }
                  ),
              }
            );
        },
      });

      const wrapper = mount(Host, { attachTo: document.body });

      await settle();
      await flushTimers();

      const trigger = document.body.querySelector<HTMLElement>(
        "[data-testid='modal-trigger']"
      );

      expect(trigger).not.toBeNull();
      trigger?.click();
      await settle();
      await flushTimers();

      expect(getMenus()).toHaveLength(1);

      window.dispatchEvent(
        new KeyboardEvent("keydown", {
          key: "Escape",
          code: "Escape",
          bubbles: true,
          cancelable: true,
        })
      );
      await settle();
      await flushTimers();

      expect(getMenus()).toHaveLength(0);
      expect(modalUpdates).toHaveLength(0);

      window.dispatchEvent(
        new KeyboardEvent("keydown", {
          key: "Escape",
          code: "Escape",
          bubbles: true,
          cancelable: true,
        })
      );
      await new Promise((resolve) => setTimeout(resolve, 400));
      await settle();

      expect(modalUpdates).toEqual([false]);

      wrapper.unmount();
    }, 20_000);
  }
});
