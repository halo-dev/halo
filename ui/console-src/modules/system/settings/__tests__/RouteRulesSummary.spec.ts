import messages from "@intlify/unplugin-vue-i18n/messages";
import { mount } from "@vue/test-utils";
import { describe, expect, it } from "vite-plus/test";
import { createI18n } from "vue-i18n";
import RouteRulesSummary from "../sections/RouteRulesSummary.vue";

const schema = [
  {
    $formkit: "select",
    name: "post",
    label: "Post permalink",
    options: [
      { label: "/archives/{slug}", value: "/archives/{slug}" },
      { label: "/{year}/{slug}", value: "/{year:\\d{4}}/{slug}" },
    ],
  },
  {
    $formkit: "text",
    name: "categories",
    label: "Categories prefix",
    value: "categories",
  },
  { $formkit: "text", name: "tags", label: "Tags prefix", value: "tags" },
  {
    $formkit: "text",
    name: "archives",
    label: "Archives prefix",
    value: "archives",
  },
  {
    $formkit: "checkbox",
    name: "disableThemePreview",
    label: "Disable theme preview",
    value: false,
  },
];

function mountSummary(data: Record<string, unknown>) {
  return mount(RouteRulesSummary, {
    props: { data, schema },
    global: {
      plugins: [createI18n({ legacy: false, locale: "en", messages })],
    },
  });
}

describe("RouteRulesSummary", () => {
  it("highlights the placeholders of the post permalink", () => {
    const wrapper = mountSummary({ post: "/{year:\\d{4}}/{slug}" });

    expect(
      wrapper
        .findAll("span")
        .filter((node) => node.classes().includes("bg-primary-soft"))
        .map((node) => node.text())
    ).toEqual(["{year}", "{slug}"]);
    expect(wrapper.text()).toContain("/{year}/{slug}");
    expect(wrapper.text()).toMatch(/\/\d{4}\/hello-halo/);
  });

  it("renders a pattern that looks like markup as text", () => {
    const wrapper = mountSummary({
      post: "/archives/<img src=x onerror=alert(1)>",
    });

    expect(wrapper.find("img").exists()).toBe(false);
    expect(wrapper.text()).toContain("/archives/<img src=x onerror=alert(1)>");
  });

  it("shows the prefixes and the theme preview state", () => {
    const wrapper = mountSummary({
      post: "/archives/{slug}",
      categories: "categories",
      tags: "tags",
      archives: "archives",
    });

    expect(wrapper.text()).toContain("/categories");
    expect(wrapper.text()).toContain("/tags");
    expect(wrapper.text()).toContain("/archives");
    expect(wrapper.text()).toContain("Theme preview");
    expect(wrapper.text()).toContain("Enabled");
  });

  it("reports a disabled theme preview", () => {
    const wrapper = mountSummary({
      post: "/archives/{slug}",
      disableThemePreview: true,
    });

    expect(wrapper.text()).toContain("Disabled");
  });
});
