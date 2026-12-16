import type { Theme } from "@halo-dev/api-client";
import { mount } from "@vue/test-utils";
import { describe, expect, it, vi } from "vite-plus/test";
import { ref } from "vue";
import { createI18n } from "vue-i18n";
import ThemeDetail from "../ThemeDetail.vue";

vi.mock("../composables/use-theme", () => ({
  useThemeLifeCycle: () => ({
    isActivated: ref(true),
    isActivationKnown: ref(true),
    getFailedMessage: () => undefined,
    handleResetSettingConfig: vi.fn(),
  }),
  useThemeConfigFile: () => ({
    handleExportThemeConfiguration: vi.fn(),
    openSelectImportFileDialog: vi.fn(),
  }),
}));

function createTestI18n() {
  return createI18n({
    legacy: false,
    locale: "en",
    missingWarn: false,
    fallbackWarn: false,
    messages: {
      en: {
        "core.common.status.activated": "Activated",
        "core.common.status.not_activated": "Not activated",
        "core.common.text.none": "None",
        "core.theme.detail.capabilities.title": "Capabilities",
        "core.theme.detail.metadata.title": "Details & Storage",
        "core.theme.detail.fields.author": "Author",
        "core.theme.detail.fields.homepage": "Website",
        "core.theme.detail.fields.repo": "Source Repository",
        "core.theme.detail.fields.issues": "Issues feedback",
        "core.theme.detail.fields.license": "License",
        "core.theme.detail.fields.version": "Version",
        "core.theme.detail.fields.requires": "Requires",
        "core.theme.detail.fields.storage_location": "Storage Location",
        "core.theme.detail.fields.custom_templates": "Custom Templates",
        "core.theme.detail.fields.page_layout": "Page Layout",
        "core.theme.detail.custom_templates.summary.post": "Posts {count}",
        "core.theme.detail.custom_templates.types.post": "Post Templates",
        "core.theme.page_layout.status.supported": "Supported",
        "core.theme.page_layout.description.supported": "Valid layout.html",
      },
    },
  });
}

describe("ThemeDetail", () => {
  it("renders hero metadata links, collapsed capabilities card, and storage card", () => {
    const selectedTheme = ref<Theme>({
      apiVersion: "theme.halo.run/v1alpha1",
      kind: "Theme",
      metadata: { name: "theme-earth" },
      spec: {
        displayName: "Earth",
        version: "1.12.0",
        requires: ">=2.20.0",
        description: "Official default theme",
        author: { name: "Halo", website: "https://halo.run" },
        homepage: "https://www.halo.run/store/apps/app-earth",
        repo: "https://github.com/halo-dev/theme-earth",
        issues: "https://github.com/halo-dev/theme-earth/issues",
        license: [{ name: "GPL-3.0", url: "https://www.gnu.org/licenses/" }],
        customTemplates: {
          post: [{ name: "Wide Post", file: "post_wide.html" }],
        },
      },
      status: {
        location: "/root/.halo2/themes/theme-earth",
        pageLayout: { state: "SUPPORTED" },
      },
    });

    const wrapper = mount(ThemeDetail, {
      global: {
        plugins: [createTestI18n()],
        directives: { permission: () => {} },
        provide: {
          selectedTheme,
          themesModal: ref(false),
        },
      },
    });

    expect(wrapper.text()).toContain("Earth");
    expect(wrapper.text()).toContain("1.12.0");
    expect(wrapper.text()).toContain("Activated");
    expect(wrapper.text()).toContain("Official default theme");
    expect(wrapper.text()).toContain("Halo");
    expect(wrapper.text()).toContain("GPL-3.0");
    expect(wrapper.text()).toContain("Capabilities");
    expect(wrapper.text()).toContain("Details & Storage");
    expect(wrapper.text()).toContain("theme-earth");
    expect(wrapper.text()).toContain(">=2.20.0");
    expect(wrapper.text()).toContain("/root/.halo2/themes/theme-earth");

    const links = wrapper.findAll("a").map((link) => link.attributes("href"));
    expect(links).toEqual([
      "https://halo.run",
      "https://www.gnu.org/licenses/",
      "https://www.halo.run/store/apps/app-earth",
      "https://github.com/halo-dev/theme-earth",
      "https://github.com/halo-dev/theme-earth/issues",
    ]);

    expect(
      wrapper.get("button[aria-expanded]").attributes("aria-expanded")
    ).toBe("false");
  });

  it("renders author and license as plain text when URLs are omitted", () => {
    const selectedTheme = ref<Theme>({
      apiVersion: "theme.halo.run/v1alpha1",
      kind: "Theme",
      metadata: { name: "theme-minimal" },
      spec: {
        displayName: "Minimal",
        author: { name: "Local Author" },
        license: [{ name: "MIT" }],
      },
    });

    const wrapper = mount(ThemeDetail, {
      global: {
        plugins: [createTestI18n()],
        directives: { permission: () => {} },
        provide: {
          selectedTheme,
          themesModal: ref(false),
        },
      },
    });

    expect(wrapper.findAll("a")).toHaveLength(0);
    expect(wrapper.text()).toContain("Local Author");
    expect(wrapper.text()).toContain("MIT");
  });
});
