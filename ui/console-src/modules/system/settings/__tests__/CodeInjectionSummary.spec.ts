import messages from "@intlify/unplugin-vue-i18n/messages";
import { mount, RouterLinkStub } from "@vue/test-utils";
import { describe, expect, it } from "vite-plus/test";
import { createI18n } from "vue-i18n";
import CodeInjectionSummary from "../sections/CodeInjectionSummary.vue";

const schema = [
  {
    $formkit: "code",
    name: "globalHead",
    label: "Global head",
    help: "Injected into the head of every page",
  },
  { $formkit: "code", name: "footer", label: "Footer" },
];

function mountSummary(data: Record<string, unknown>) {
  return mount(CodeInjectionSummary, {
    props: { data, schema },
    global: {
      plugins: [createI18n({ legacy: false, locale: "en", messages })],
      stubs: { RouterLink: RouterLinkStub },
    },
  });
}

describe("CodeInjectionSummary", () => {
  it("links every slot to its editor", () => {
    const wrapper = mountSummary({ globalHead: "<script></script>" });

    expect(
      wrapper.findAllComponents(RouterLinkStub).map((link) => link.props("to"))
    ).toEqual([
      { name: "SystemSettingCodeInjection", query: { field: "globalHead" } },
      { name: "SystemSettingCodeInjection", query: { field: "footer" } },
    ]);
  });

  it("shows the help of a slot and the size of its code", () => {
    const wrapper = mountSummary({
      globalHead: "<script></script>\n<style></style>",
    });

    expect(wrapper.text()).toContain("Injected into the head of every page");
    expect(wrapper.text()).toContain("2 lines");
    expect(wrapper.text()).toContain("Not set");
  });
});
