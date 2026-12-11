import messages from "@intlify/unplugin-vue-i18n/messages";
import { flushPromises, mount } from "@vue/test-utils";
import { beforeEach, describe, expect, it, vi } from "vite-plus/test";
import { ref } from "vue";
import { createI18n } from "vue-i18n";
import { createMemoryHistory, createRouter } from "vue-router";
import SystemSettingCodeInjection from "../SystemSettingCodeInjection.vue";

const mocks = vi.hoisted(() => ({
  useSystemSetting: vi.fn(),
  useSystemConfigGroup: vi.fn(),
}));

vi.mock("../composables/use-system-config", () => ({
  useSystemSetting: mocks.useSystemSetting,
  useSystemConfigGroup: mocks.useSystemConfigGroup,
}));

vi.mock("@console/composables/use-unsaved-changes-guard", () => ({
  useUnsavedChangesGuard: () => ({ markSaved: vi.fn() }),
}));

const setting = {
  spec: {
    forms: [
      {
        group: "codeInjection",
        formSchema: [
          { $formkit: "code", name: "globalHead", label: "Global head" },
          { $formkit: "code", name: "footer", label: "Footer" },
        ],
      },
    ],
  },
};

async function mountPage(query: Record<string, string> = {}) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      {
        path: "/settings/code-injection",
        name: "SystemSettingCodeInjection",
        component: { template: "<div />" },
      },
    ],
  });
  await router.push({ path: "/settings/code-injection", query });
  await router.isReady();

  const wrapper = mount(SystemSettingCodeInjection, {
    global: {
      plugins: [router, createI18n({ legacy: false, locale: "en", messages })],
      mocks: { $formkit: { submit: vi.fn() } },
      stubs: {
        FormKit: { template: "<form><slot /></form>" },
        FormKitSchema: true,
        HasPermission: { template: "<div><slot /></div>" },
        VPageShell: { template: "<div><slot name='header' /><slot /></div>" },
        VPageHeader: {
          template: "<div><slot name='icon' /><slot name='actions' /></div>",
        },
        VLoading: true,
      },
    },
  });

  await flushPromises();

  return wrapper;
}

describe("SystemSettingCodeInjection", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.useSystemSetting.mockReturnValue({
      data: ref(setting),
      isLoading: ref(false),
    });
    mocks.useSystemConfigGroup.mockReturnValue({
      data: ref({ globalHead: "<script></script>", footer: "" }),
      isLoading: ref(false),
      save: vi.fn(),
    });
  });

  it("selects the slot of the deep link", async () => {
    const wrapper = await mountPage({ field: "footer" });

    expect(wrapper.get('button[aria-current="true"]').text()).toContain(
      "Footer"
    );
  });

  it("selects the first slot for an unknown deep link", async () => {
    const wrapper = await mountPage({ field: "unknown" });

    expect(wrapper.get('button[aria-current="true"]').text()).toContain(
      "Global head"
    );
  });

  it("selects the first slot without a deep link", async () => {
    const wrapper = await mountPage();

    expect(wrapper.get('button[aria-current="true"]').text()).toContain(
      "Global head"
    );
  });
});
