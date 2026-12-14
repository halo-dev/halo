import messages from "@intlify/unplugin-vue-i18n/messages";
import { mount } from "@vue/test-utils";
import { describe, expect, it } from "vite-plus/test";
import { createI18n } from "vue-i18n";
import DatabaseBackupNotice from "../DatabaseBackupNotice.vue";

function mountNotice(props: { compact?: boolean; hideTitle?: boolean } = {}) {
  return mount(DatabaseBackupNotice, {
    props,
    global: {
      plugins: [createI18n({ legacy: false, locale: "en", messages })],
    },
  });
}

describe("DatabaseBackupNotice", () => {
  it("renders a non-dismissible warning with the full scope and action", () => {
    const wrapper = mountNotice();

    expect(wrapper.classes()).toContain("alert-warning");
    expect(wrapper.text()).toContain(
      "Halo's built-in backup will no longer include database data"
    );
    expect(wrapper.text()).toContain("Starting with Halo 2.29");
    expect(wrapper.text()).toContain("mysqldump");
    expect(wrapper.find(".alert-close").exists()).toBe(false);
  });

  it("renders only the compact message in the create dialog", () => {
    const wrapper = mountNotice({ compact: true });

    expect(wrapper.find(".alert-title").exists()).toBe(false);
    expect(wrapper.text()).toContain(
      "this backup will no longer include database data"
    );
    expect(wrapper.text()).not.toContain("Themes, plugins, attachments");
  });

  it("hides its own title inside the acknowledgment dialog", () => {
    const wrapper = mountNotice({ hideTitle: true });

    expect(wrapper.find(".alert-title").exists()).toBe(false);
    expect(wrapper.text()).toContain("Starting with Halo 2.29");
  });
});
