import { defaultConfig, plugin as formKitPlugin } from "@formkit/vue";
import { flushPromises, mount } from "@vue/test-utils";
import { describe, expect, it } from "vite-plus/test";
import { defineComponent } from "vue";
import { createI18n } from "vue-i18n";
import { list } from "../list";
import { repeater } from "../repeater";

const formKitInputs = { list, repeater };

const i18n = createI18n({
  legacy: false,
  locale: "en",
  messages: {
    en: {
      "core.common.buttons.add": "Add",
    },
  },
});

describe.each([
  { type: "list", input: list },
  { type: "repeater", input: repeater },
])("$type add button", ({ type }) => {
  it("renders the translated label", async () => {
    const wrapper = mount(
      defineComponent({
        template: `
          <FormKit type="form" :actions="false">
            <FormKit type="${type}" name="items" :value="[]">
              <FormKit type="text" name="value" />
            </FormKit>
          </FormKit>
        `,
      }),
      {
        global: {
          plugins: [
            [formKitPlugin, defaultConfig({ inputs: formKitInputs })],
            i18n,
          ],
        },
      }
    );

    await flushPromises();

    expect(wrapper.text()).toContain("Add");
  });
});
