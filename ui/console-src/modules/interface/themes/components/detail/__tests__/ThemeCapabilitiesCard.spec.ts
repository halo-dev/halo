import type { Theme } from "@halo-dev/api-client";
import { mount } from "@vue/test-utils";
import { describe, expect, it } from "vite-plus/test";
import { createI18n } from "vue-i18n";
import ThemeCapabilitiesCard from "../ThemeCapabilitiesCard.vue";

function createTestI18n() {
  return createI18n({
    legacy: false,
    locale: "en",
    messages: {
      en: {
        "core.common.text.none": "None",
        "core.theme.detail.capabilities.title": "Capabilities",
        "core.theme.detail.fields.custom_templates": "Custom Templates",
        "core.theme.detail.fields.page_layout": "Page Layout",
        "core.theme.detail.custom_templates.types.post": "Post Templates",
        "core.theme.detail.custom_templates.types.category":
          "Category Templates",
        "core.theme.detail.custom_templates.types.page":
          "Single Page Templates",
        "core.theme.detail.custom_templates.summary.post": "Posts {count}",
        "core.theme.detail.custom_templates.summary.category":
          "Categories {count}",
        "core.theme.detail.custom_templates.summary.page": "Pages {count}",
        "core.theme.page_layout.status.supported": "Supported",
        "core.theme.page_layout.status.missing": "Missing",
        "core.theme.page_layout.description.supported": "Valid layout.html",
        "core.theme.page_layout.description.missing": "Missing layout.html",
      },
    },
  });
}

function createTheme(overrides: Partial<Theme> = {}): Theme {
  return {
    apiVersion: "theme.halo.run/v1alpha1",
    kind: "Theme",
    metadata: { name: "theme-earth" },
    spec: {
      displayName: "Earth",
      author: { name: "Halo" },
      customTemplates: {
        post: [
          {
            name: "Wide Post",
            file: "post_wide.html",
            description: "Wide reading layout",
          },
          { name: "Gallery", file: "post_gallery.html" },
        ],
        category: [{ name: "Grid", file: "category_grid.html" }],
        page: [{ name: "About", file: "page_about.html" }],
      },
    },
    status: {
      pageLayout: {
        state: "SUPPORTED",
      },
    },
    ...overrides,
  };
}

describe("ThemeCapabilitiesCard", () => {
  it("keeps custom templates collapsed by default and expands grouped details on click", async () => {
    const wrapper = mount(ThemeCapabilitiesCard, {
      props: { theme: createTheme() },
      global: {
        plugins: [createTestI18n()],
      },
    });

    const trigger = wrapper.get("button[aria-expanded]");
    expect(trigger.attributes("aria-expanded")).toBe("false");
    expect(trigger.text()).toContain("Custom Templates");
    expect(trigger.text()).toContain("Posts 2");
    expect(trigger.text()).toContain("Categories 1");
    expect(trigger.text()).toContain("Pages 1");
    expect(trigger.text()).toContain("4");

    await trigger.trigger("click");

    expect(trigger.attributes("aria-expanded")).toBe("true");
    expect(wrapper.text()).toContain("Post Templates");
    expect(wrapper.text()).toContain("Category Templates");
    expect(wrapper.text()).toContain("Single Page Templates");
    expect(wrapper.text()).toContain("Wide Post");
    expect(wrapper.text()).toContain("post_wide.html");
    expect(wrapper.text()).toContain("Wide reading layout");
    expect(wrapper.text()).toContain("category_grid.html");
    expect(wrapper.text()).toContain("page_about.html");
  });

  it("renders flat non-expandable empty state when theme has no custom templates", () => {
    const theme = createTheme({
      spec: {
        displayName: "Minimal",
        author: { name: "Community" },
        customTemplates: { post: [], category: [], page: [] },
      },
      status: {
        pageLayout: {
          state: "MISSING",
          reason: "layout.html not found",
        },
      },
    });

    const wrapper = mount(ThemeCapabilitiesCard, {
      props: { theme },
      global: {
        plugins: [createTestI18n()],
      },
    });

    expect(wrapper.find("button[aria-expanded]").exists()).toBe(false);
    expect(wrapper.text()).toContain("Custom Templates");
    expect(wrapper.text()).toContain("None");
    expect(wrapper.text()).toContain("Page Layout");
    expect(wrapper.text()).toContain("Missing");
    expect(wrapper.text()).toContain("Missing layout.html");
    expect(wrapper.text()).toContain("layout.html not found");
  });
});
