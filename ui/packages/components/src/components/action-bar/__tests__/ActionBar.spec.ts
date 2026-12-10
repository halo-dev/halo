import { enableAutoUnmount, mount } from "@vue/test-utils";
import { afterEach, beforeEach, describe, expect, it } from "vite-plus/test";
import { h, nextTick } from "vue";
import { setComponentsLocale } from "../../../locales";
import { VActionBar } from "../index";

enableAutoUnmount(afterEach);

beforeEach(() => {
  setComponentsLocale("en");
});

afterEach(() => {
  setComponentsLocale("en");
  document.body.innerHTML = "";
});

function actionBar() {
  return document.body.querySelector<HTMLElement>(".action-bar");
}

describe("ActionBar", () => {
  it("renders nothing while closed", () => {
    mount(VActionBar, {
      attachTo: document.body,
      props: { open: false, count: 0 },
    });

    expect(actionBar()).toBeNull();
  });

  it("defers teleport mounting until opened", async () => {
    const wrapper = mount(VActionBar, {
      attachTo: document.body,
      props: {
        open: false,
        count: 0,
        teleportTo: "#deferred-modal-target",
      },
    });

    expect(actionBar()).toBeNull();

    const target = document.createElement("div");
    target.id = "deferred-modal-target";
    document.body.appendChild(target);

    await wrapper.setProps({ open: true, count: 1 });
    await nextTick();

    expect(target.querySelector(".action-bar")).not.toBeNull();
    expect(target.querySelector(".action-bar")?.classList).toContain(
      "action-bar--contained"
    );
  });

  it("renders the selection count and actions", () => {
    mount(VActionBar, {
      attachTo: document.body,
      props: { open: true, count: 3 },
      slots: {
        default: () => h("button", { class: "test-action" }, "Delete"),
      },
    });

    expect(actionBar()?.textContent).toContain("3");
    expect(actionBar()?.textContent).toContain("selected");
    expect(actionBar()?.querySelector(".test-action")).not.toBeNull();
    expect(
      actionBar()?.querySelector('[role="status"] .sr-only')?.textContent
    ).toBe("3 selected");
  });

  it("uses the singular label for one item", () => {
    setComponentsLocale("es");

    mount(VActionBar, {
      attachTo: document.body,
      props: { open: true, count: 1 },
    });

    expect(
      actionBar()?.querySelector('[role="status"] .sr-only')?.textContent
    ).toBe("1 seleccionado");
  });

  it("renders a select-all toggle when allSelected is provided", async () => {
    const wrapper = mount(VActionBar, {
      attachTo: document.body,
      props: { open: true, count: 2, allSelected: false },
    });

    const toggle = actionBar()?.querySelector<HTMLButtonElement>(
      ".action-bar__select-all"
    );
    expect(toggle?.textContent?.trim()).toBe("Select all");

    toggle?.click();
    await nextTick();
    expect(wrapper.emitted("toggle-select-all")).toHaveLength(1);

    await wrapper.setProps({ allSelected: true });
    expect(toggle?.textContent?.trim()).toBe("Deselect all");
  });

  it("omits the summary when count is not provided", () => {
    mount(VActionBar, {
      attachTo: document.body,
      props: { open: true },
      slots: {
        default: () => h("button", { class: "test-action" }, "Save"),
      },
    });

    expect(actionBar()?.querySelector(".action-bar__summary")).toBeNull();
    expect(actionBar()?.querySelector('[role="status"]')).toBeNull();
    expect(
      actionBar()?.querySelector('[role="toolbar"]')?.getAttribute("aria-label")
    ).toBe("Actions");
    expect(
      actionBar()?.querySelector<HTMLButtonElement>(
        'button[aria-label="Close"]'
      )
    ).not.toBeNull();
  });

  it("can stay available above its own modal", () => {
    mount(VActionBar, {
      attachTo: document.body,
      props: { open: true, count: 1, hideOnModal: false },
    });

    expect(actionBar()?.classList).toContain("action-bar--keep-on-modal");
  });

  it("teleports into a custom container in contained mode", async () => {
    const target = document.createElement("div");
    target.id = "action-bar-target";
    document.body.appendChild(target);

    mount(VActionBar, {
      attachTo: document.body,
      props: {
        open: true,
        count: 1,
        teleportTo: "#action-bar-target",
      },
    });
    await nextTick();

    const bar = target.querySelector(".action-bar");
    expect(bar).not.toBeNull();
    expect(bar?.classList).toContain("action-bar--contained");
  });

  it("renders a custom summary without a count", () => {
    mount(VActionBar, {
      attachTo: document.body,
      props: { open: true },
      slots: {
        default: () => h("button", { class: "test-action" }, "Save"),
        summary: () =>
          h("span", { class: "custom-summary" }, "Unsaved changes"),
      },
    });

    expect(actionBar()?.querySelector(".custom-summary")?.textContent).toBe(
      "Unsaved changes"
    );
    expect(actionBar()?.querySelector(".action-bar__count")).toBeNull();
  });

  it("emits close from the close button", async () => {
    const wrapper = mount(VActionBar, {
      attachTo: document.body,
      props: { open: true, count: 2 },
    });

    await actionBar()
      ?.querySelector<HTMLButtonElement>('button[aria-label="Clear selection"]')
      ?.click();

    expect(wrapper.emitted("close")).toHaveLength(1);
  });

  it("emits close on Escape even when focus is on a checkbox outside the bar", async () => {
    const checkbox = document.createElement("input");
    checkbox.type = "checkbox";
    document.body.appendChild(checkbox);
    checkbox.focus();

    const wrapper = mount(VActionBar, {
      attachTo: document.body,
      props: { open: true, count: 2 },
    });

    checkbox.dispatchEvent(
      new KeyboardEvent("keydown", { key: "Escape", bubbles: true })
    );
    await nextTick();

    expect(wrapper.emitted("close")).toHaveLength(1);
  });

  it("ignores Escape while typing inside a text input", async () => {
    const input = document.createElement("input");
    input.type = "text";
    document.body.appendChild(input);
    input.focus();

    const wrapper = mount(VActionBar, {
      attachTo: document.body,
      props: { open: true, count: 2 },
    });

    input.dispatchEvent(
      new KeyboardEvent("keydown", { key: "Escape", bubbles: true })
    );
    await nextTick();

    expect(wrapper.emitted("close")).toBeUndefined();
  });

  it("leaves Escape to an open menu or modal", async () => {
    const wrapper = mount(VActionBar, {
      attachTo: document.body,
      props: { open: true, count: 2 },
    });
    const menu = document.createElement("div");
    menu.setAttribute("role", "menu");
    menu.setAttribute("data-state", "open");
    document.body.appendChild(menu);

    actionBar()
      ?.querySelector(".action-bar__surface")
      ?.dispatchEvent(
        new KeyboardEvent("keydown", { key: "Escape", bubbles: true })
      );
    await nextTick();

    expect(wrapper.emitted("close")).toBeUndefined();

    menu.remove();
    const modal = document.createElement("div");
    modal.className = "modal-content";
    modal.setAttribute("data-state", "open");
    document.body.appendChild(modal);

    window.dispatchEvent(
      new KeyboardEvent("keydown", { key: "Escape", bubbles: true })
    );
    await nextTick();

    expect(wrapper.emitted("close")).toBeUndefined();
  });

  it("handles Escape inside its own modal but yields to a stacked modal", async () => {
    const hostModal = document.createElement("div");
    hostModal.className = "modal-content";
    hostModal.setAttribute("data-state", "open");
    document.body.appendChild(hostModal);

    const wrapper = mount(VActionBar, {
      attachTo: document.body,
      props: {
        open: true,
        count: 1,
        hideOnModal: false,
        teleportTo: '.modal-content[data-state="open"]',
      },
    });
    await nextTick();

    const stackedModal = document.createElement("div");
    stackedModal.className = "modal-content";
    stackedModal.setAttribute("data-state", "open");
    document.body.appendChild(stackedModal);

    window.dispatchEvent(
      new KeyboardEvent("keydown", { key: "Escape", bubbles: true })
    );
    await nextTick();
    expect(wrapper.emitted("close")).toBeUndefined();

    stackedModal.remove();
    window.dispatchEvent(
      new KeyboardEvent("keydown", { key: "Escape", bubbles: true })
    );
    await nextTick();
    expect(wrapper.emitted("close")).toHaveLength(1);
  });

  it("moves focus between toolbar buttons with arrow keys", async () => {
    mount(VActionBar, {
      attachTo: document.body,
      props: { open: true, count: 2 },
      slots: {
        default: () => h("button", { class: "first-action" }, "First"),
      },
    });

    const first =
      actionBar()?.querySelector<HTMLButtonElement>(".first-action");
    const close = actionBar()?.querySelector<HTMLButtonElement>(
      'button[aria-label="Clear selection"]'
    );

    first?.focus();
    expect(document.activeElement).toBe(first);

    actionBar()
      ?.querySelector(".action-bar__surface")
      ?.dispatchEvent(
        new KeyboardEvent("keydown", { key: "ArrowRight", bubbles: true })
      );
    await nextTick();

    expect(document.activeElement).toBe(close);
  });
});
