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
      "built-in backups will not include posts, pages, comments, users, or settings"
    );
    expect(wrapper.text()).toContain("still includes that content");
    expect(wrapper.text()).toContain("copy the db directory");
    expect(wrapper.text()).toContain("mysqldump");
    expect(wrapper.text()).toContain(
      "Halo's built-in restore will not bring it back"
    );
    expect(wrapper.find(".alert-close").exists()).toBe(false);
  });

  it("renders only the compact message in the create dialog", () => {
    const wrapper = mountNotice({ compact: true });

    expect(wrapper.find(".alert-title").exists()).toBe(false);
    expect(wrapper.text()).toContain(
      "This backup still includes posts, pages, comments, users, and settings"
    );
    expect(wrapper.text()).toContain("new built-in backups will not");
    expect(wrapper.text()).not.toContain("copy the db directory");
  });

  it("hides its own title inside the acknowledgment dialog", () => {
    const wrapper = mountNotice({ hideTitle: true });

    expect(wrapper.find(".alert-title").exists()).toBe(false);
    expect(wrapper.text()).toContain("still includes that content");
    expect(wrapper.text()).toContain("Starting with Halo 2.29");
  });
});
