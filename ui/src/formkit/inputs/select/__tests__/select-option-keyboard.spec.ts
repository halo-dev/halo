import { flushPromises, mount } from "@vue/test-utils";
import { ComboboxContent, ComboboxInput, ComboboxRoot } from "reka-ui";
import { describe, expect, it, vi } from "vite-plus/test";
import { defineComponent, ref } from "vue";
import SelectOption from "../SelectOption.vue";
import type { SelectOption as SelectOptionType } from "../types";

const options: SelectOptionType[] = [
  { label: "Option 1", value: "1" },
  { label: "Option 2", value: "2" },
];

const ComboboxHarness = defineComponent({
  components: { ComboboxContent, ComboboxInput, ComboboxRoot, SelectOption },
  setup() {
    const open = ref(true);
    const value = ref<SelectOptionType | null>(null);

    return { open, options, value };
  },
  template: `
    <ComboboxRoot
      v-model:open="open"
      v-model="value"
      :ignore-filter="true"
    >
      <ComboboxInput aria-label="Options" />
      <ComboboxContent position="inline">
        <SelectOption
          :options="options"
          :selected-options="value ? [value] : []"
          :multiple="false"
          :max-count="NaN"
          :next-loading="false"
        />
      </ComboboxContent>
    </ComboboxRoot>
  `,
});

describe("select option keyboard", () => {
  it("selects the highlighted option with Enter", async () => {
    vi.stubGlobal(
      "ResizeObserver",
      class {
        observe() {}
        unobserve() {}
        disconnect() {}
      }
    );
    Element.prototype.scrollIntoView = vi.fn();

    const wrapper = mount(ComboboxHarness, { attachTo: document.body });
    await flushPromises();

    const input = wrapper.get("input");
    expect(input.attributes("role")).toBe("combobox");
    expect(input.attributes("aria-expanded")).toBe("true");
    expect(wrapper.findAll('[role="option"]')).toHaveLength(2);

    await input.trigger("keydown", { key: "Enter" });
    await flushPromises();

    expect(wrapper.vm.value).toEqual(options[0]);
    expect(wrapper.vm.open).toBe(false);

    wrapper.vm.open = true;
    await flushPromises();

    expect(
      wrapper.findAll('[role="option"]')[0].attributes("aria-selected")
    ).toBe("true");

    wrapper.unmount();
    vi.unstubAllGlobals();
  });

  it("does not select an option when Enter is pressed outside the combobox", async () => {
    const wrapper = mount(ComboboxHarness, { attachTo: document.body });
    const button = document.createElement("button");
    document.body.appendChild(button);

    button.dispatchEvent(
      new KeyboardEvent("keydown", { key: "Enter", bubbles: true })
    );
    await flushPromises();

    expect(wrapper.vm.value).toBeNull();
    button.remove();
    wrapper.unmount();
  });
});
