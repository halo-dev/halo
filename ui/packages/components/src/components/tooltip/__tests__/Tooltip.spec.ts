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
    document.body.querySelectorAll<HTMLElement>(
      ".v-popper--theme-tooltip .v-popper__inner"
    )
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
});
