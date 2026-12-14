import messages from "@intlify/unplugin-vue-i18n/messages";
import { mount } from "@vue/test-utils";
import { beforeEach, describe, expect, it, vi } from "vite-plus/test";
import { ref } from "vue";
import { createI18n } from "vue-i18n";
import SeoSummary from "../sections/SeoSummary.vue";

const mocks = vi.hoisted(() => ({
  useSystemConfigGroup: vi.fn(),
}));

vi.mock("../composables/use-system-config", () => ({
  useSystemConfigGroup: mocks.useSystemConfigGroup,
}));

vi.mock("@halo-dev/ui-shared", () => ({
  stores: {
    globalInfo: () => ({
      globalInfo: ref({ externalUrl: "https://halo.run" }),
    }),
  },
}));

function mountSummary(data: Record<string, unknown>, previewOnly = false) {
  return mount(SeoSummary, {
    props: { data, schema: [], previewOnly },
    global: {
      plugins: [createI18n({ legacy: false, locale: "en", messages })],
    },
  });
}

describe("SeoSummary", () => {
  beforeEach(() => {
    mocks.useSystemConfigGroup.mockReturnValue({
      data: ref({ title: "Halo", subtitle: "A site" }),
    });
  });

  it("lists the indexing state, the search preview and the keywords", () => {
    const wrapper = mountSummary({
      description: "A description",
      keywords: "halo, cms",
    });

    expect(wrapper.text()).toContain("Search engine indexing");
    expect(wrapper.text()).toContain("Allowed");
    expect(wrapper.text()).toContain("Site keywords");
    expect(wrapper.text()).toContain("halo");
    expect(wrapper.text()).toContain("cms");
    expect(wrapper.text()).toContain("A description");
    expect(wrapper.text()).toContain("Halo - A site");
  });

  it("warns when search engines are blocked", () => {
    const wrapper = mountSummary({ blockSpiders: true });

    expect(wrapper.text()).toContain("Blocked");
    expect(wrapper.text()).not.toContain("Allowed");
    expect(wrapper.text()).toContain("No site description");
  });

  it("renders only the search preview while editing", () => {
    const wrapper = mountSummary(
      { description: "A description", keywords: "halo" },
      true
    );

    expect(wrapper.text()).not.toContain("Search engine indexing");
    expect(wrapper.text()).not.toContain("Site keywords");
    expect(wrapper.text()).toContain("A description");
  });
});
