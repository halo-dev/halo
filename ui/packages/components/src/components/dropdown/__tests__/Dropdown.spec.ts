import { mount } from "@vue/test-utils";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
import { h, nextTick, withDirectives, withModifiers } from "vue";
import { VButton } from "../../button";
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

function getMenus() {
  return Array.from(
    document.body.querySelectorAll<HTMLElement>("[role='menu']")
  );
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
    expect(
      document.body.querySelector(".v-popper__popper[aria-hidden='false']")
    ).not.toBeNull();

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

    (wrapper.vm as unknown as { hide: () => void }).hide();
    await settle();

    expect(wrapper.emitted("update:shown")?.at(-1)).toEqual([false]);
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

  it("opens a nested dropdown once from the keyboard", async () => {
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

    wrapper.unmount();
  }, 20_000);
});
