/* eslint-disable vue/one-component-per-file -- Test-local host components keep the nested-popover flows isolated. */
import { mount } from "@vue/test-utils";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
import { defineComponent, h, nextTick, ref } from "vue";
import { VButton } from "../../button";
import { VPopover } from "../index";

class ResizeObserverMock {
  constructor(readonly callback: ResizeObserverCallback) {}

  observe() {
    this.callback([], this as unknown as ResizeObserver);
  }

  unobserve() {}

  disconnect() {}
}

function mountPopover(
  props: Record<string, unknown> = {},
  options: { disabledTrigger?: boolean } = {}
) {
  return mount(VPopover, {
    props,
    slots: {
      default: `<button type="button"${
        options.disabledTrigger ? " disabled" : ""
      }>Open</button>`,
      content: `<div data-testid="popover-content">Rich content</div>`,
    },
    attachTo: document.body,
  });
}

function getContent() {
  return document.body.querySelector("[data-testid='popover-content']");
}

// Reka's Presence waits for a tick before unmounting the content.
async function settle() {
  await nextTick();
  await nextTick();
  // Reka 2.12 loads the modal/non-modal content through an async component.
  await new Promise((resolve) => setTimeout(resolve, 0));
}

beforeEach(() => {
  vi.stubGlobal("ResizeObserver", ResizeObserverMock);
});

afterEach(() => {
  document.body.innerHTML = "";
  vi.unstubAllGlobals();
});

describe("Popover", () => {
  it("opens on trigger click and marks the trigger expanded", async () => {
    const wrapper = mountPopover();
    const trigger = wrapper.get("button");

    expect(trigger.attributes("aria-haspopup")).toBe("dialog");
    expect(trigger.attributes("aria-expanded")).toBe("false");
    expect(getContent()).toBeNull();

    await trigger.trigger("click");
    await settle();

    expect(wrapper.emitted("update:open")?.[0]).toEqual([true]);
    expect(trigger.attributes("aria-expanded")).toBe("true");
    expect(getContent()?.textContent).toBe("Rich content");

    wrapper.unmount();
  }, 15_000);

  it("renders the arrow by default and allows hiding it", async () => {
    const wrapper = mountPopover();

    await wrapper.get("button").trigger("click");
    await settle();

    expect(document.body.querySelector(".v-popover-arrow")).not.toBeNull();
    expect(
      document.body.querySelector(".v-popover-content[data-state='open']")
    ).not.toBeNull();
    expect(
      document.body
        .querySelector(".v-popover-content[data-state='open']")
        ?.getAttribute("data-halo-overlay")
    ).toBe("popover");

    wrapper.unmount();

    const withoutArrow = mountPopover({ arrow: false });

    await withoutArrow.get("button").trigger("click");
    await settle();

    expect(document.body.querySelector(".v-popover-arrow")).toBeNull();

    withoutArrow.unmount();
  });

  it("reflects a controlled open prop", async () => {
    const wrapper = mountPopover({ open: false });

    expect(getContent()).toBeNull();

    await wrapper.setProps({ open: true });
    await settle();

    expect(getContent()).not.toBeNull();

    await wrapper.setProps({ open: false });
    await settle();

    expect(getContent()).toBeNull();

    wrapper.unmount();
  });

  it("closes on Escape", async () => {
    const wrapper = mountPopover();

    await wrapper.get("button").trigger("click");
    await settle();
    expect(getContent()).not.toBeNull();

    document.dispatchEvent(
      new KeyboardEvent("keydown", { key: "Escape", bubbles: true })
    );
    await settle();

    expect(wrapper.emitted("update:open")?.at(-1)).toEqual([false]);
    expect(getContent()).toBeNull();

    wrapper.unmount();
  });

  it("closes when focus moves outside unless closeOnFocusOutside is false", async () => {
    const outside = document.createElement("input");
    document.body.appendChild(outside);

    async function moveFocusOutside() {
      // Reka checks focus outside in a timeout.
      await new Promise((resolve) => setTimeout(resolve, 0));
      await settle();
    }

    const wrapper = mountPopover();

    await wrapper.get("button").trigger("click");
    await settle();
    expect(getContent()).not.toBeNull();

    outside.focus();
    await moveFocusOutside();

    expect(wrapper.emitted("update:open")?.at(-1)).toEqual([false]);
    expect(getContent()).toBeNull();

    wrapper.unmount();

    const sticky = mountPopover({ open: true, closeOnFocusOutside: false });

    await settle();
    expect(getContent()).not.toBeNull();

    outside.focus();
    await moveFocusOutside();

    expect(sticky.emitted("update:open")).toBeUndefined();
    expect(getContent()).not.toBeNull();

    sticky.unmount();
    outside.remove();
  }, 20_000);

  it("exposes show and hide", async () => {
    const wrapper = mountPopover();

    (wrapper.vm as unknown as { show: () => void }).show();
    await settle();

    expect(getContent()).not.toBeNull();

    (wrapper.vm as unknown as { hide: () => void }).hide();
    await settle();

    expect(getContent()).toBeNull();

    wrapper.unmount();
  });

  it("keeps the type prop of a VButton trigger", async () => {
    const wrapper = mount(VPopover, {
      slots: {
        default: () => h(VButton, { type: "primary" }, () => "Open"),
        content: `<div>Rich content</div>`,
      },
      attachTo: document.body,
    });

    expect(wrapper.get("button").classes()).toContain("btn-primary");

    wrapper.unmount();
  });

  it("does not open when disabled", async () => {
    const wrapper = mountPopover({ disabled: true }, { disabledTrigger: true });

    await wrapper.get("button").trigger("click");
    await settle();

    expect(wrapper.emitted("update:open")).toBeUndefined();
    expect(getContent()).toBeNull();

    wrapper.unmount();
  });

  it("stays closed when disabled even with a wrapped trigger or show()", async () => {
    const wrapper = mount(VPopover, {
      props: { disabled: true },
      slots: {
        default: `<div><button type="button">Open</button></div>`,
        content: `<div data-testid="popover-content">Rich content</div>`,
      },
      attachTo: document.body,
    });

    await wrapper.get("button").trigger("click");
    await settle();

    expect(wrapper.emitted("update:open")).toBeUndefined();
    expect(getContent()).toBeNull();

    (wrapper.vm as unknown as { show: () => void }).show();
    await settle();

    expect(wrapper.emitted("update:open")).toBeUndefined();
    expect(getContent()).toBeNull();

    wrapper.unmount();
  });

  it("closes when its trigger leaves the document", async () => {
    const wrapper = mountPopover();

    (wrapper.vm as unknown as { show: () => void }).show();
    await settle();
    expect(getContent()).not.toBeNull();

    wrapper.get("button").element.remove();
    await new Promise((resolve) => setTimeout(resolve, 0));
    await settle();

    expect(wrapper.emitted("update:open")?.at(-1)).toEqual([false]);
    expect(getContent()).toBeNull();

    wrapper.unmount();
  });

  it("stays open when the controlled parent rejects closing", async () => {
    const wrapper = mountPopover({ open: true });
    await settle();
    expect(getContent()).not.toBeNull();

    document.dispatchEvent(
      new KeyboardEvent("keydown", { key: "Escape", bubbles: true })
    );
    await settle();

    expect(wrapper.emitted("update:open")?.at(-1)).toEqual([false]);
    expect(getContent()).not.toBeNull();
    expect(wrapper.get("button").attributes("aria-expanded")).toBe("true");

    (wrapper.vm as unknown as { hide: () => void }).hide();
    await settle();

    expect(wrapper.emitted("update:open")?.at(-1)).toEqual([false]);
    expect(getContent()).not.toBeNull();

    wrapper.unmount();
  });

  it("stays closed when the controlled parent rejects opening", async () => {
    const wrapper = mountPopover({ open: false });

    await wrapper.get("button").trigger("click");
    await settle();

    expect(wrapper.emitted("update:open")?.[0]).toEqual([true]);
    expect(getContent()).toBeNull();
    expect(wrapper.get("button").attributes("aria-expanded")).toBe("false");

    (wrapper.vm as unknown as { show: () => void }).show();
    await settle();

    expect(wrapper.emitted("update:open")?.at(-1)).toEqual([true]);
    expect(getContent()).toBeNull();

    wrapper.unmount();
  });

  it("keeps the panel open when the trigger is replaced", async () => {
    const wrapper = mountPopover({ open: true });
    await settle();

    const trigger = wrapper.get("button").element;
    const panelId = trigger.getAttribute("aria-controls");
    expect(panelId).toBeTruthy();

    // Reka binds the replacement through `aria-controls`, so the panel keeps a
    // valid anchor.
    const replacement = document.createElement("button");
    replacement.type = "button";
    replacement.setAttribute("aria-controls", panelId as string);
    document.body.appendChild(replacement);

    trigger.remove();
    await new Promise((resolve) => setTimeout(resolve, 0));
    await settle();

    expect(wrapper.emitted("update:open")).toBeUndefined();
    expect(getContent()).not.toBeNull();

    wrapper.unmount();
  });

  it("keeps a parent panel open while a nested panel is used", async () => {
    const Host = defineComponent({
      components: { VPopover },
      setup() {
        return { parentOpen: ref(true), childOpen: ref(true) };
      },
      template: `
        <VPopover v-model:open="parentOpen">
          <button type="button">Parent</button>
          <template #content>
            <div data-testid="parent-content">
              <VPopover v-model:open="childOpen">
                <button type="button">Child</button>
                <template #content>
                  <div data-testid="child-content">Child panel</div>
                </template>
              </VPopover>
            </div>
          </template>
        </VPopover>
      `,
    });

    const wrapper = mount(Host, { attachTo: document.body });
    await settle();
    // Reka registers its document listeners on a later tick.
    await new Promise((resolve) => setTimeout(resolve, 0));

    document
      .querySelector("[data-testid='child-content']")
      ?.dispatchEvent(new MouseEvent("pointerdown", { bubbles: true }));
    await settle();

    expect(wrapper.vm.parentOpen).toBe(true);
    expect(wrapper.vm.childOpen).toBe(true);

    document.body.dispatchEvent(
      new MouseEvent("pointerdown", { bubbles: true })
    );
    await settle();

    expect(wrapper.vm.parentOpen).toBe(false);
    expect(wrapper.vm.childOpen).toBe(false);

    wrapper.unmount();
  });

  it("renders trigger and content slot props", async () => {
    const Host = defineComponent({
      components: { VPopover },
      setup() {
        const open = ref(false);

        return { open };
      },
      template: `
        <VPopover v-model:open="open">
          <button type="button">
            {{ open ? "Open" : "Closed" }}
          </button>
          <template #content="{ close }">
            <button data-testid="popover-content" type="button" @click="close">
              Close
            </button>
          </template>
        </VPopover>
      `,
    });

    const wrapper = mount(Host, { attachTo: document.body });

    await wrapper.get("button").trigger("click");
    await settle();

    expect(wrapper.get("button").text()).toBe("Open");

    getContent()?.dispatchEvent(new MouseEvent("click", { bubbles: true }));
    await settle();

    expect(wrapper.get("button").text()).toBe("Closed");

    wrapper.unmount();
  });
});
