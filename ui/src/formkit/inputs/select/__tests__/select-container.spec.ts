import { flushPromises, mount } from "@vue/test-utils";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
import { defineComponent, ref } from "vue";
import SelectContainer from "../SelectContainer.vue";
import type { SelectOption } from "../types";

const options: SelectOption[] = [
  { label: "Empty", value: "" },
  { label: "Option 1", value: "1" },
  { label: "Option 2", value: "2" },
];

const SelectHarness = defineComponent({
  components: { SelectContainer },
  props: {
    multiple: {
      type: Boolean,
      default: false,
    },
    showSuffix: {
      type: Boolean,
      default: false,
    },
  },
  setup() {
    const selected = ref<SelectOption[]>([]);
    return { options, selected };
  },
  template: `
    <div class="formkit-inner">
      <SelectContainer
        :options="options"
        :selected="selected"
        :multiple="multiple"
        :max-count="multiple ? 2 : NaN"
        :searchable="multiple"
        :sortable="true"
        @update="selected = $event"
      />
      <button v-if="showSuffix" data-select-suffix>Settings</button>
    </div>
  `,
});

describe("select container", () => {
  beforeEach(() => {
    vi.stubGlobal(
      "ResizeObserver",
      class {
        observe() {}
        unobserve() {}
        disconnect() {}
      }
    );
    Element.prototype.scrollIntoView = vi.fn();
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("selects an option with an empty string value", async () => {
    const wrapper = mount(SelectContainer, {
      props: {
        options,
        selected: [],
        multiple: false,
        maxCount: NaN,
        sortable: true,
        placeholder: "Select",
      },
      global: {
        mocks: { $t: (key: string) => key },
        stubs: { VEmpty: true, VLoading: true },
      },
    });

    await wrapper.get(".select-container").trigger("click");
    await flushPromises();

    const items = Array.from(
      document.body.querySelectorAll<HTMLElement>(".select-option-item")
    );
    expect(items).toHaveLength(3);
    items[0].click();
    await flushPromises();

    expect(wrapper.emitted("update")?.at(-1)).toEqual([[options[0]]]);
    expect(wrapper.emitted("search")?.at(-1)?.[0]).toBe("");
    wrapper.unmount();
  });

  it("toggles the dropdown when the trigger is clicked", async () => {
    const wrapper = mount(SelectContainer, {
      props: {
        options,
        selected: [],
        multiple: false,
        maxCount: NaN,
        sortable: true,
        placeholder: "Select",
      },
      global: {
        mocks: { $t: (key: string) => key },
        stubs: { VEmpty: true, VLoading: true },
      },
    });

    const container = wrapper.get(".select-container");
    await container.trigger("click");
    await flushPromises();
    expect(wrapper.get("input").attributes("aria-expanded")).toBe("true");

    await container.trigger("click");
    await flushPromises();
    expect(wrapper.get("input").attributes("aria-expanded")).toBe("false");

    wrapper.unmount();
  });

  it("opens the dropdown when the search input is clicked", async () => {
    const wrapper = mount(SelectContainer, {
      props: {
        options,
        selected: [],
        multiple: false,
        maxCount: NaN,
        sortable: true,
        searchable: true,
        placeholder: "Select",
      },
      global: {
        mocks: { $t: (key: string) => key },
        stubs: { VEmpty: true, VLoading: true },
      },
    });

    await wrapper.get("input").trigger("click");
    await flushPromises();
    expect(wrapper.get("input").attributes("aria-expanded")).toBe("true");

    wrapper.unmount();
  });

  it("keeps the dropdown open when the search input is clicked again", async () => {
    const wrapper = mount(SelectContainer, {
      props: {
        options,
        selected: [],
        multiple: false,
        maxCount: NaN,
        sortable: true,
        searchable: true,
        placeholder: "Select",
      },
      global: {
        mocks: { $t: (key: string) => key },
        stubs: { VEmpty: true, VLoading: true },
      },
    });

    const input = wrapper.get("input");
    await input.trigger("click");
    await flushPromises();
    expect(input.attributes("aria-expanded")).toBe("true");

    await input.trigger("click");
    await flushPromises();
    expect(input.attributes("aria-expanded")).toBe("true");

    wrapper.unmount();
  });

  it("includes a suffix that mounts after the select in the dropdown width", async () => {
    const wrapper = mount(SelectHarness, {
      global: {
        mocks: { $t: (key: string) => key },
        stubs: { VEmpty: true, VLoading: true },
      },
    });

    await wrapper.setProps({ showSuffix: true });
    await flushPromises();
    await wrapper.get(".select-container").trigger("click");
    await flushPromises();

    const listbox =
      document.body.querySelector<HTMLElement>('[role="listbox"]');
    expect(listbox?.classList.contains("select-dropdown-with-suffix")).toBe(
      true
    );
    wrapper.unmount();
  });

  it("closes the dropdown on Escape without propagating to a parent modal", async () => {
    const wrapper = mount(SelectContainer, {
      attachTo: document.body,
      props: {
        options,
        selected: [],
        multiple: false,
        maxCount: NaN,
        sortable: true,
        placeholder: "Select",
      },
      global: {
        mocks: { $t: (key: string) => key },
        stubs: { VEmpty: true, VLoading: true },
      },
    });
    const parentKeydown = vi.fn();
    window.addEventListener("keydown", parentKeydown);

    try {
      await wrapper.get(".select-container").trigger("click");
      await flushPromises();

      const input = wrapper.get("input").element as HTMLInputElement;
      expect(input.getAttribute("aria-expanded")).toBe("true");
      const event = new KeyboardEvent("keydown", {
        key: "Escape",
        bubbles: true,
        cancelable: true,
      });
      input.dispatchEvent(event);
      await flushPromises();

      expect(event.defaultPrevented).toBe(true);
      expect(input.getAttribute("aria-expanded")).toBe("false");
      expect(parentKeydown).not.toHaveBeenCalled();
    } finally {
      window.removeEventListener("keydown", parentKeydown);
      wrapper.unmount();
    }
  });

  it("prevents Enter from submitting the form without a highlighted option", async () => {
    const wrapper = mount(SelectContainer, {
      props: {
        options: [],
        selected: [],
        multiple: false,
        maxCount: NaN,
        sortable: true,
        placeholder: "Select",
      },
      global: {
        mocks: { $t: (key: string) => key },
        stubs: { VEmpty: true, VLoading: true },
      },
    });

    await wrapper.get(".select-container").trigger("click");
    await flushPromises();

    const input = wrapper.get("input").element as HTMLInputElement;
    const event = new KeyboardEvent("keydown", {
      key: "Enter",
      bubbles: true,
      cancelable: true,
    });
    input.dispatchEvent(event);
    await flushPromises();

    expect(event.defaultPrevented).toBe(true);
    expect(input.getAttribute("aria-expanded")).toBe("true");
    wrapper.unmount();
  });

  it("does not intercept Enter during IME composition", async () => {
    const wrapper = mount(SelectContainer, {
      props: {
        options,
        selected: [],
        multiple: false,
        maxCount: NaN,
        sortable: true,
        placeholder: "Select",
      },
      global: {
        mocks: { $t: (key: string) => key },
        stubs: { VEmpty: true, VLoading: true },
      },
    });

    const input = wrapper.get("input").element as HTMLInputElement;
    const event = new KeyboardEvent("keydown", {
      key: "Enter",
      isComposing: true,
      bubbles: true,
      cancelable: true,
    });
    input.dispatchEvent(event);
    await flushPromises();

    expect(event.defaultPrevented).toBe(false);
    expect(input.getAttribute("aria-expanded")).toBe("false");
    wrapper.unmount();
  });

  it("lets buttons handle Enter without intercepting it", async () => {
    const wrapper = mount(SelectContainer, {
      props: {
        options,
        selected: [options[1]],
        multiple: true,
        maxCount: NaN,
        sortable: true,
        placeholder: "Select",
      },
      global: {
        mocks: { $t: (key: string) => key },
        stubs: { VEmpty: true, VLoading: true },
      },
    });

    const button = wrapper.get("button").element as HTMLButtonElement;
    const event = new KeyboardEvent("keydown", {
      key: "Enter",
      bubbles: true,
      cancelable: true,
    });
    button.dispatchEvent(event);
    await flushPromises();

    expect(event.defaultPrevented).toBe(false);
    wrapper.unmount();
  });

  it("keeps multiple selection open, toggles selections, and enforces maxCount", async () => {
    const wrapper = mount(SelectHarness, {
      props: {
        multiple: true,
      },
      global: {
        mocks: { $t: (key: string) => key },
        stubs: { VEmpty: true, VLoading: true },
      },
    });

    await wrapper.get(".select-container").trigger("click");
    await flushPromises();

    let items = Array.from(
      document.body.querySelectorAll<HTMLElement>(".select-option-item")
    );
    items[1].click();
    await flushPromises();

    items = Array.from(
      document.body.querySelectorAll<HTMLElement>(".select-option-item")
    );
    expect(items).toHaveLength(3);
    expect(wrapper.vm.selected).toEqual([options[1]]);

    items[2].click();
    await flushPromises();

    items = Array.from(
      document.body.querySelectorAll<HTMLElement>(".select-option-item")
    );
    expect(wrapper.vm.selected).toEqual([options[1], options[2]]);
    expect(items[0].getAttribute("aria-disabled")).toBe("true");

    items[0].click();
    await flushPromises();
    expect(wrapper.vm.selected).toEqual([options[1], options[2]]);

    items[1].click();
    await flushPromises();
    expect(wrapper.vm.selected).toEqual([options[2]]);
    wrapper.unmount();
  });
});
