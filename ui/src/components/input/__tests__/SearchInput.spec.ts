import { getNode } from "@formkit/core";
import { defaultConfig, plugin as FormKit } from "@formkit/vue";
import { flushPromises, mount } from "@vue/test-utils";
import { describe, expect, it } from "vite-plus/test";
import { defineComponent, h, nextTick, ref } from "vue";
import SearchInput from "../SearchInput.vue";

function mountSearchInput(initialValue: string, sync = false) {
  const value = ref(initialValue);

  const Host = defineComponent({
    setup() {
      return () =>
        h(SearchInput, {
          modelValue: value.value,
          sync,
          "onUpdate:modelValue": (next: string) => {
            value.value = next;
          },
        });
    },
  });

  const wrapper = mount(Host, {
    attachTo: document.body,
    global: {
      plugins: [[FormKit, defaultConfig]],
      mocks: {
        $t: (key: string) => key,
      },
    },
  });

  return { value, wrapper };
}

describe("SearchInput", () => {
  it("clears the input after mounting with a keyword", async () => {
    const { value, wrapper } = mountSearchInput("Halo", true);

    await nextTick();

    const input = wrapper.get<HTMLInputElement>('input[name="keyword"]');
    expect(input.element.value).toBe("Halo");

    await wrapper
      .get('button[aria-label="core.common.buttons.clear"]')
      .trigger("click");
    await flushPromises();

    expect(value.value).toBe("");
    expect(input.element.value).toBe("");

    wrapper.unmount();
  });

  it("clears the input when modelValue is cleared externally", async () => {
    const { value, wrapper } = mountSearchInput("Halo");

    await nextTick();

    const input = wrapper.get<HTMLInputElement>('input[name="keyword"]');
    const node = getNode(input.attributes("id") as string);
    await node?.input("Halo");

    expect(input.element.value).toBe("Halo");

    value.value = "";
    await flushPromises();

    expect(input.element.value).toBe("");

    wrapper.unmount();
  });
});
