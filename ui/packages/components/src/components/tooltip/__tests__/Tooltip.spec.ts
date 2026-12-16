import { mount } from "@vue/test-utils";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
import { defineComponent, nextTick } from "vue";
import { VTooltipComponent, vTooltip } from "..";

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
  await new Promise((resolve) => setTimeout(resolve, 0));
  await nextTick();
  await new Promise((resolve) => setTimeout(resolve, 0));
}

async function wait(ms: number) {
  await new Promise((resolve) => setTimeout(resolve, ms));
  await settle();
}

function mountTooltip(props: Record<string, unknown> = {}) {
  return mount(VTooltipComponent, {
    props: {
      delay: 0,
      ...props,
    },
    slots: {
      default: `<button type="button" data-testid="trigger">Hover</button>`,
      popper: `<div data-testid="content">Tooltip content</div>`,
    },
    attachTo: document.body,
  });
}

function getComponentContent() {
  return document.body.querySelector("[data-testid='content']");
}

function findDirectiveContent(text: string) {
  return Array.from(
    document.body.querySelectorAll<HTMLElement>(".v-popper__inner")
  ).find((element) => element.textContent === text);
}

const DirectiveHost = defineComponent({
  directives: {
    tooltip: vTooltip,
  },
  props: {
    content: {
      type: [String, Number, Object],
      required: true,
    },
  },
  template: `<button type="button" data-testid="trigger" v-tooltip="content">Hover</button>`,
});

function mountDirective(content: string | number | Record<string, unknown>) {
  return mount(DirectiveHost, {
    props: { content },
    attachTo: document.body,
  });
}

beforeEach(() => {
  vi.stubGlobal("ResizeObserver", ResizeObserverMock);
});

afterEach(() => {
  document.body.innerHTML = "";
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe("VTooltipComponent", () => {
  it("opens on hover and closes when the pointer leaves", async () => {
    const wrapper = mountTooltip();
    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("pointermove");
    await settle();

    expect(getComponentContent()?.textContent).toBe("Tooltip content");
    expect(trigger.attributes("data-state")).toBe("delayed-open");
    expect(wrapper.emitted("update:shown")?.[0]).toEqual([true]);

    await trigger.trigger("pointerleave");
    await settle();

    expect(getComponentContent()).toBeNull();
    expect(wrapper.emitted("update:shown")?.[1]).toEqual([false]);

    wrapper.unmount();
  });

  it("opens on focus and supports the exposed show/hide methods", async () => {
    const wrapper = mountTooltip();
    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("focus");
    await settle();

    expect(getComponentContent()?.textContent).toBe("Tooltip content");
    expect(trigger.attributes("data-state")).toBe("instant-open");

    (wrapper.vm as unknown as { hide: () => void }).hide();
    await settle();

    expect(getComponentContent()).toBeNull();

    (wrapper.vm as unknown as { show: () => void }).show();
    await settle();

    expect(getComponentContent()).not.toBeNull();

    wrapper.unmount();
  });

  it("does not open while disabled", async () => {
    const wrapper = mountTooltip({ disabled: true });
    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("focus");
    await settle();

    expect(getComponentContent()).toBeNull();

    wrapper.unmount();
  });

  it("supports controlled shown state", async () => {
    const wrapper = mountTooltip({ shown: true });

    await settle();

    expect(getComponentContent()?.textContent).toBe("Tooltip content");

    await wrapper.setProps({ shown: false });
    await settle();

    expect(getComponentContent()).toBeNull();

    wrapper.unmount();
  });

  it("keeps a controlled tooltip open when the parent rejects hiding", async () => {
    const wrapper = mountTooltip({ shown: true });

    await settle();
    expect(getComponentContent()).not.toBeNull();

    (wrapper.vm as unknown as { hide: () => void }).hide();
    await settle();

    expect(wrapper.emitted("update:shown")?.at(-1)).toEqual([false]);
    expect(getComponentContent()).not.toBeNull();

    wrapper.unmount();
  });

  it("stays closed when the controlled parent rejects opening", async () => {
    const wrapper = mountTooltip({ shown: false });
    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("focus");
    await settle();

    expect(wrapper.emitted("update:shown")?.at(-1)).toEqual([true]);
    expect(getComponentContent()).toBeNull();

    wrapper.unmount();
  });

  it("hides a disabled controlled tooltip without changing shown", async () => {
    const wrapper = mountTooltip({ shown: true });

    await settle();
    expect(getComponentContent()).not.toBeNull();

    await wrapper.setProps({ disabled: true });
    await settle();

    expect(getComponentContent()).toBeNull();
    expect(wrapper.emitted("update:shown")).toBeUndefined();

    await wrapper.setProps({ disabled: false });
    await settle();

    expect(getComponentContent()).not.toBeNull();

    wrapper.unmount();
  });

  it("renders the arrow by default and allows hiding it", async () => {
    const wrapper = mountTooltip();

    await wrapper.get("[data-testid='trigger']").trigger("focus");
    await settle();

    expect(document.body.querySelector(".v-tooltip-arrow")).not.toBeNull();

    wrapper.unmount();

    const withoutArrow = mountTooltip({ arrow: false });

    await withoutArrow.get("[data-testid='trigger']").trigger("focus");
    await settle();

    expect(document.body.querySelector(".v-tooltip-arrow")).toBeNull();

    withoutArrow.unmount();
  });

  it("warns and disables native triggers for unsupported click trigger", async () => {
    const warn = vi.spyOn(console, "warn").mockImplementation(() => {});
    const wrapper = mountTooltip({ triggers: ["click"] });
    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("pointermove");
    await settle();
    expect(getComponentContent()).toBeNull();

    await trigger.trigger("focus");
    await settle();
    expect(getComponentContent()).toBeNull();

    await trigger.trigger("click");
    await settle();

    expect(getComponentContent()).toBeNull();
    expect(warn).toHaveBeenCalledWith(expect.stringContaining("VPopover"));

    (wrapper.vm as unknown as { show: () => void }).show();
    await settle();
    expect(getComponentContent()).not.toBeNull();

    wrapper.unmount();
    warn.mockRestore();
  });

  it("keeps native triggers disabled when triggers is empty", async () => {
    const wrapper = mountTooltip({ triggers: [] });
    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("pointermove");
    await settle();
    expect(getComponentContent()).toBeNull();

    await trigger.trigger("focus");
    await settle();
    expect(getComponentContent()).toBeNull();

    (wrapper.vm as unknown as { show: () => void }).show();
    await settle();
    expect(getComponentContent()).not.toBeNull();

    wrapper.unmount();
  });

  it("keeps hover triggers working without warnings", async () => {
    const warn = vi.spyOn(console, "warn").mockImplementation(() => {});
    const wrapper = mountTooltip({ triggers: ["hover"] });
    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("pointermove");
    await settle();

    expect(getComponentContent()).not.toBeNull();
    expect(warn).not.toHaveBeenCalled();

    wrapper.unmount();
    warn.mockRestore();
  });

  it("closes on outside pointer down by default", async () => {
    const wrapper = mountTooltip();
    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("focus");
    await settle();
    expect(getComponentContent()).not.toBeNull();

    document.body.dispatchEvent(
      new Event("pointerdown", { bubbles: true, cancelable: true })
    );
    await settle();

    expect(getComponentContent()).toBeNull();

    wrapper.unmount();
  });

  it("supports disabling outside auto hide while keeping Escape", async () => {
    const wrapper = mountTooltip({ autoHide: false });
    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("focus");
    await settle();

    document.body.dispatchEvent(
      new Event("pointerdown", { bubbles: true, cancelable: true })
    );
    await settle();

    expect(getComponentContent()).not.toBeNull();

    await trigger.trigger("blur");
    await settle();

    expect(getComponentContent()).not.toBeNull();

    document.dispatchEvent(
      new KeyboardEvent("keydown", { key: "Escape", bubbles: true })
    );
    await settle();
    expect(getComponentContent()).toBeNull();

    await trigger.trigger("focus");
    await settle();

    await wrapper.setProps({
      autoHide: (event: Event) =>
        (event.target as HTMLElement).id !== "keep-open",
    });

    const keepOpen = document.createElement("div");
    keepOpen.id = "keep-open";
    document.body.appendChild(keepOpen);
    keepOpen.dispatchEvent(
      new Event("pointerdown", { bubbles: true, cancelable: true })
    );
    await settle();
    expect(getComponentContent()).not.toBeNull();

    document.body.dispatchEvent(
      new Event("pointerdown", { bubbles: true, cancelable: true })
    );
    await settle();
    expect(getComponentContent()).toBeNull();

    wrapper.unmount();
  });

  it("warns for deprecated compatibility props", () => {
    const warn = vi.spyOn(console, "warn").mockImplementation(() => {});
    const wrapper = mountTooltip({
      popperTriggers: ["hover"],
      handleResize: false,
      instantMove: true,
      eagerMount: true,
      disposeTimeout: 150,
      showTriggers: ["hover"],
      hideTriggers: ["blur"],
    });

    for (const prop of [
      "popperTriggers",
      "handleResize",
      "instantMove",
      "eagerMount",
      "disposeTimeout",
      "showTriggers",
      "hideTriggers",
    ]) {
      expect(warn).toHaveBeenCalledWith(expect.stringContaining(prop));
    }

    wrapper.unmount();
    warn.mockRestore();
  });
});

describe("vTooltip directive", () => {
  it("shows string content and removes it on leave", async () => {
    const wrapper = mountDirective({ content: "Hello", delay: 0 });
    const trigger = wrapper.get("[data-testid='trigger']");

    expect(trigger.classes()).toContain("v-popper--has-tooltip");

    await trigger.trigger("mouseenter");
    await settle();

    expect(findDirectiveContent("Hello")).toBeTruthy();

    await trigger.trigger("mouseleave");
    await settle();

    expect(findDirectiveContent("Hello")).toBeFalsy();

    wrapper.unmount();
  });

  it("renders html content", async () => {
    const wrapper = mountDirective({
      content: "<strong>Hello</strong>",
      html: true,
      delay: 0,
    });
    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("mouseenter");
    await settle();

    const content = findDirectiveContent("Hello");

    expect(content?.querySelector("strong")).toBeTruthy();

    wrapper.unmount();
  });

  it("resolves async content functions", async () => {
    const wrapper = mountDirective({
      content: async () => "Async content",
      delay: 0,
    });
    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("mouseenter");
    await settle();

    expect(findDirectiveContent("Async content")).toBeTruthy();

    wrapper.unmount();
  });

  it("does not open while disabled", async () => {
    const wrapper = mountDirective({
      content: "Hidden",
      disabled: true,
      delay: 0,
    });
    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("mouseenter");
    await settle();

    expect(findDirectiveContent("Hidden")).toBeFalsy();

    wrapper.unmount();
  });

  it("supports the shown option", async () => {
    const wrapper = mountDirective({ content: "Shown", shown: true });

    await settle();

    expect(findDirectiveContent("Shown")).toBeTruthy();

    wrapper.unmount();
  });

  it("updates content reactively", async () => {
    const wrapper = mountDirective({ content: "One", delay: 0 });
    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("mouseenter");
    await settle();
    expect(findDirectiveContent("One")).toBeTruthy();

    await wrapper.setProps({
      content: { content: "Two", delay: 0 },
    });
    await settle();

    expect(findDirectiveContent("One")).toBeFalsy();
    expect(findDirectiveContent("Two")).toBeTruthy();

    wrapper.unmount();
  });

  it("removes the teleported content when the host unmounts", async () => {
    const wrapper = mountDirective({ content: "Bye", delay: 0 });
    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("mouseenter");
    await settle();
    expect(findDirectiveContent("Bye")).toBeTruthy();

    wrapper.unmount();
    await settle();

    expect(findDirectiveContent("Bye")).toBeFalsy();
  });

  it("toggles content on repeated clicks when click is both show and hide trigger", async () => {
    const wrapper = mountDirective({
      content: "Toggle",
      triggers: ["click"],
      delay: 0,
    });
    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("click");
    await settle();
    expect(findDirectiveContent("Toggle")).toBeTruthy();

    await trigger.trigger("click");
    await settle();
    expect(findDirectiveContent("Toggle")).toBeFalsy();

    await trigger.trigger("click");
    await settle();
    expect(findDirectiveContent("Toggle")).toBeTruthy();

    wrapper.unmount();
  });

  it("keeps click toggling after the pointerdown that precedes a real click", async () => {
    const wrapper = mountDirective({
      content: "Toggle",
      triggers: ["click"],
      delay: 0,
    });
    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("click");
    await settle();
    expect(findDirectiveContent("Toggle")).toBeTruthy();

    await trigger.trigger("pointerdown");
    await settle();
    expect(findDirectiveContent("Toggle")).toBeTruthy();

    await trigger.trigger("click");
    await settle();
    expect(findDirectiveContent("Toggle")).toBeFalsy();

    wrapper.unmount();
  });

  it("toggles the dropdown theme on click", async () => {
    const wrapper = mountDirective({
      content: "Dropdown",
      theme: "dropdown",
      delay: 0,
    });
    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("click");
    await settle();
    expect(findDirectiveContent("Dropdown")).toBeTruthy();

    await trigger.trigger("click");
    await settle();
    expect(findDirectiveContent("Dropdown")).toBeFalsy();

    wrapper.unmount();
  });

  it("supports custom showTriggers and hideTriggers functions", async () => {
    const wrapper = mountDirective({
      content: "Composed",
      triggers: ["hover"],
      showTriggers: (triggers: string[]) => [...triggers, "click"],
      hideTriggers: (triggers: string[]) => [...triggers, "click"],
      delay: 0,
    });
    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("mouseenter");
    await settle();
    expect(findDirectiveContent("Composed")).toBeTruthy();

    await trigger.trigger("mouseleave");
    await settle();
    expect(findDirectiveContent("Composed")).toBeFalsy();

    await trigger.trigger("click");
    await settle();
    expect(findDirectiveContent("Composed")).toBeTruthy();

    await trigger.trigger("click");
    await settle();
    expect(findDirectiveContent("Composed")).toBeFalsy();

    wrapper.unmount();
  });

  it("supports custom showTriggers and hideTriggers arrays", async () => {
    const wrapper = mountDirective({
      content: "Arrays",
      triggers: ["hover"],
      showTriggers: ["click"],
      hideTriggers: ["click"],
      delay: 0,
    });
    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("mouseenter");
    await settle();
    expect(findDirectiveContent("Arrays")).toBeFalsy();

    await trigger.trigger("click");
    await settle();
    expect(findDirectiveContent("Arrays")).toBeTruthy();

    await trigger.trigger("click");
    await settle();
    expect(findDirectiveContent("Arrays")).toBeFalsy();

    wrapper.unmount();
  });

  it("combines a custom showTriggers function with default hideTriggers", async () => {
    const wrapper = mountDirective({
      content: "Default hide",
      triggers: ["hover"],
      showTriggers: (triggers: string[]) => [...triggers, "click"],
      delay: 0,
    });
    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("click");
    await settle();
    expect(findDirectiveContent("Default hide")).toBeTruthy();

    await trigger.trigger("click");
    await settle();
    expect(findDirectiveContent("Default hide")).toBeFalsy();

    wrapper.unmount();
  });

  it("honors show and hide delays when toggling on click", async () => {
    const wrapper = mountDirective({
      content: "Delayed",
      triggers: ["click"],
      delay: { show: 30, hide: 40 },
    });
    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("click");
    await nextTick();
    expect(findDirectiveContent("Delayed")).toBeFalsy();

    await wait(40);
    expect(findDirectiveContent("Delayed")).toBeTruthy();

    await trigger.trigger("click");
    await nextTick();
    expect(findDirectiveContent("Delayed")).toBeTruthy();

    await wait(50);
    expect(findDirectiveContent("Delayed")).toBeFalsy();

    wrapper.unmount();
  });

  it("closes a click-triggered tooltip on Escape", async () => {
    const wrapper = mountDirective({
      content: "Escape",
      triggers: ["click"],
      delay: 0,
    });
    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("click");
    await settle();
    expect(findDirectiveContent("Escape")).toBeTruthy();

    await trigger.trigger("keydown", { key: "Escape" });
    await settle();
    expect(findDirectiveContent("Escape")).toBeFalsy();

    wrapper.unmount();
  });

  it("keeps click as a hide-only trigger for hover tooltips", async () => {
    const wrapper = mountDirective({ content: "Hover", delay: 0 });
    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("mouseenter");
    await settle();
    expect(findDirectiveContent("Hover")).toBeTruthy();

    await trigger.trigger("click");
    await settle();
    expect(findDirectiveContent("Hover")).toBeFalsy();

    await trigger.trigger("click");
    await settle();
    expect(findDirectiveContent("Hover")).toBeFalsy();

    wrapper.unmount();
  });

  it("keeps focus, touch and pointer trigger behavior", async () => {
    const focusWrapper = mountDirective({
      content: "Focus",
      triggers: ["focus"],
      delay: 0,
    });
    const focusTrigger = focusWrapper.get("[data-testid='trigger']");

    await focusTrigger.trigger("focus");
    await settle();
    expect(findDirectiveContent("Focus")).toBeTruthy();

    await focusTrigger.trigger("blur");
    await settle();
    expect(findDirectiveContent("Focus")).toBeFalsy();
    focusWrapper.unmount();

    const touchWrapper = mountDirective({
      content: "Touch",
      triggers: ["touch"],
      delay: 0,
    });
    const touchTrigger = touchWrapper.get("[data-testid='trigger']");

    await touchTrigger.trigger("touchstart");
    await settle();
    expect(findDirectiveContent("Touch")).toBeTruthy();

    await touchTrigger.trigger("touchend");
    await settle();
    expect(findDirectiveContent("Touch")).toBeFalsy();
    touchWrapper.unmount();

    const pointerWrapper = mountDirective({
      content: "Pointer",
      triggers: ["pointer"],
      delay: 0,
    });
    const pointerTrigger = pointerWrapper.get("[data-testid='trigger']");

    await pointerTrigger.trigger("pointerdown");
    await settle();
    expect(findDirectiveContent("Pointer")).toBeTruthy();

    await pointerTrigger.trigger("pointerup");
    await settle();
    expect(findDirectiveContent("Pointer")).toBeFalsy();
    pointerWrapper.unmount();
  });

  it("shows zero content from options, shorthand values and shown state", async () => {
    const optionsWrapper = mountDirective({ content: 0, delay: 0 });
    const optionsTrigger = optionsWrapper.get("[data-testid='trigger']");

    await optionsTrigger.trigger("mouseenter");
    await settle();
    expect(findDirectiveContent("0")).toBeTruthy();
    optionsWrapper.unmount();

    const shownWrapper = mountDirective({ content: 0, shown: true });
    await settle();
    expect(findDirectiveContent("0")).toBeTruthy();
    shownWrapper.unmount();

    vi.useFakeTimers();
    const shorthandWrapper = mountDirective(0);
    const shorthandTrigger = shorthandWrapper.get("[data-testid='trigger']");
    await shorthandTrigger.trigger("mouseenter");
    await nextTick();
    vi.advanceTimersByTime(200);
    await nextTick();
    vi.useRealTimers();
    await settle();
    expect(findDirectiveContent("0")).toBeTruthy();
    shorthandWrapper.unmount();
  });

  it("does not render for null, undefined, false or empty content", async () => {
    for (const content of [null, undefined, false, ""]) {
      const wrapper = mountDirective({ content, delay: 0 });
      const trigger = wrapper.get("[data-testid='trigger']");

      expect(trigger.classes()).not.toContain("v-popper--has-tooltip");

      await trigger.trigger("mouseenter");
      await settle();
      expect(document.body.querySelector(".v-popper__popper")).toBeNull();

      wrapper.unmount();
    }
  });

  it("shows zero and html content returned asynchronously", async () => {
    const numericWrapper = mountDirective({
      content: async () => 0,
      delay: 0,
    });
    const numericTrigger = numericWrapper.get("[data-testid='trigger']");

    await numericTrigger.trigger("mouseenter");
    await settle();
    expect(findDirectiveContent("0")).toBeTruthy();
    numericWrapper.unmount();

    const htmlWrapper = mountDirective({
      content: async () => "<em>Async HTML</em>",
      html: true,
      delay: 0,
    });
    const htmlTrigger = htmlWrapper.get("[data-testid='trigger']");

    await htmlTrigger.trigger("mouseenter");
    await settle();
    const content = findDirectiveContent("Async HTML");
    expect(content?.querySelector("em")).toBeTruthy();
    htmlWrapper.unmount();
  });

  it("ignores stale async content after the content changes", async () => {
    let resolveFirst!: (value: string) => void;
    const first = new Promise<string>((resolve) => {
      resolveFirst = resolve;
    });
    const wrapper = mountDirective({
      content: async () => first,
      delay: 0,
    });
    const trigger = wrapper.get("[data-testid='trigger']");

    await trigger.trigger("mouseenter");
    await nextTick();

    await wrapper.setProps({
      content: { content: async () => "Fresh", delay: 0 },
    });
    await settle();
    expect(findDirectiveContent("Fresh")).toBeTruthy();

    resolveFirst("Stale");
    await settle();

    expect(findDirectiveContent("Fresh")).toBeTruthy();
    expect(findDirectiveContent("Stale")).toBeFalsy();

    wrapper.unmount();
  });
});
