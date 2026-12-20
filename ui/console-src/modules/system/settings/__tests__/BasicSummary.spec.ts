import messages from "@intlify/unplugin-vue-i18n/messages";
import { mount } from "@vue/test-utils";
import { describe, expect, it } from "vite-plus/test";
import { createI18n } from "vue-i18n";
import BasicSummary from "../sections/BasicSummary.vue";

function mountSummary(data: Record<string, unknown>) {
  return mount(BasicSummary, {
    props: { data, schema: [] },
    global: {
      plugins: [createI18n({ legacy: false, locale: "en", messages })],
    },
  });
}

describe("BasicSummary", () => {
  it("shows both theme logos when a dark logo is configured", () => {
    const wrapper = mountSummary({
      title: "Halo",
      logo: "https://example.com/light.png",
      darkLogo: "https://example.com/dark.png",
    });

    expect(wrapper.get('[data-theme="light"] img').attributes("src")).toBe(
      "https://example.com/light.png"
    );
    expect(wrapper.get('[data-theme="dark"] img').attributes("src")).toBe(
      "https://example.com/dark.png"
    );
  });

  it("keeps the single preview when only a light logo is configured", () => {
    const wrapper = mountSummary({
      title: "Halo",
      logo: "https://example.com/light.png",
    });

    expect(wrapper.find('[data-theme="light"] img').exists()).toBe(true);
    expect(wrapper.find('[data-theme="dark"]').exists()).toBe(false);
  });

  it("falls back to the title initial without logos", () => {
    const wrapper = mountSummary({ title: "Halo" });

    expect(wrapper.get('[data-theme="light"]').text()).toBe("H");
    expect(wrapper.find('[data-theme="dark"]').exists()).toBe(false);
  });
});
