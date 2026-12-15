import { VModal } from "@halo-dev/components";
import messages from "@intlify/unplugin-vue-i18n/messages";
import { mount } from "@vue/test-utils";
import { describe, expect, it } from "vite-plus/test";
import { nextTick } from "vue";
import { createI18n } from "vue-i18n";
import DatabaseBackupNoticeModal from "../DatabaseBackupNoticeModal.vue";

function mountModal(visible = true) {
  return mount(DatabaseBackupNoticeModal, {
    props: { visible },
    attachTo: document.body,
    global: {
      plugins: [createI18n({ legacy: false, locale: "en", messages })],
    },
  });
}

describe("DatabaseBackupNoticeModal", () => {
  it("requires acknowledgment and cannot be dismissed through modal controls", async () => {
    const wrapper = mountModal();

    await nextTick();
    await nextTick();

    const modal = wrapper.findComponent(VModal);
    expect(modal.props("showClose")).toBe(false);
    expect(modal.props("closeOnEsc")).toBe(false);
    expect(wrapper.text()).toContain("still includes that content");
    expect(wrapper.text()).toContain("copy the db directory");
    expect(wrapper.text()).toContain(
      "Halo's built-in restore will not bring it back"
    );
    expect(wrapper.find('[aria-label="Close"]').exists()).toBe(false);

    const acknowledgeButton = wrapper
      .findAll("button")
      .find((button) => button.text() === "I understand");

    expect(acknowledgeButton).toBeDefined();

    await acknowledgeButton?.trigger("click");

    expect(wrapper.emitted("acknowledge")).toHaveLength(1);
  });
});
