import { getNode } from "@formkit/core";
import { defaultConfig, plugin as FormKit } from "@formkit/vue";
import { flushPromises, mount } from "@vue/test-utils";
import { describe, expect, it } from "vite-plus/test";
import { defineComponent, h, nextTick, ref } from "vue";
import SearchInput from "../SearchInput.vue";

describe("SearchInput", () => {
  it("clears the input when modelValue is cleared externally", async () => {
    const value = ref("Halo");

    const Host = defineComponent({
      setup() {
        return () =>
          h(SearchInput, {
            modelValue: value.value,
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
