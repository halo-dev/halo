import type { FormKitFrameworkContext } from "@formkit/core";
import { coreApiClient, type Secret } from "@halo-dev/api-client";
import { utils } from "@halo-dev/ui-shared";
import messages from "@intlify/unplugin-vue-i18n/messages";
import { QueryClient, VueQueryPlugin } from "@tanstack/vue-query";
import { flushPromises, mount } from "@vue/test-utils";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
import { defineComponent, reactive } from "vue";
import { createI18n } from "vue-i18n";
import SecretSelect from "../SecretSelect.vue";

vi.mock("@halo-dev/api-client", () => ({
  coreApiClient: {
    secret: {
      getSecret: vi.fn(),
      listSecret: vi.fn(),
      createSecret: vi.fn(),
      patchSecret: vi.fn(),
      deleteSecret: vi.fn(),
    },
  },
  paginate: vi.fn(),
}));

const VButtonStub = defineComponent({
  name: "VButton",
  props: {
    label: { type: String, default: "" },
    disabled: { type: Boolean, default: false },
  },
  emits: ["click"],
  template: `<button type="button" :aria-label="label" :disabled="disabled" @click="$emit('click', $event)"><slot name="icon" /><slot /></button>`,
});

function notFoundError() {
  return { isAxiosError: true, response: { status: 404 } };
}

function createSecret(
  name: string,
  stringData: Record<string, string>,
  description?: string
): Secret {
  return {
    apiVersion: "v1alpha1",
    kind: "Secret",
    metadata: {
      name,
      annotations: description
        ? { "secret.halo.run/description": description }
        : undefined,
    },
    stringData,
    type: "Opaque",
  };
}

function mountSecretSelect(value: string | undefined) {
  const input = vi.fn();
  const context = reactive({
    _value: value,
    descriptionPreset: undefined,
    requiredKeys: [{ key: "apiKey" }],
    node: { input },
  });
  const queryClient = new QueryClient({
    defaultOptions: { queries: { networkMode: "always" } },
    logger: {
      log: () => undefined,
      warn: () => undefined,
      error: () => undefined,
    },
  });
  const wrapper = mount(SecretSelect, {
    props: {
      context: context as unknown as FormKitFrameworkContext,
    },
    global: {
      plugins: [
        [VueQueryPlugin, { queryClient }],
        createI18n({ legacy: false, locale: "zh-CN", messages }),
      ],
      stubs: {
        Button: VButtonStub,
        SecretCreationModal: true,
        SecretEditModal: true,
        SecretListModal: true,
      },
    },
  });
  return { wrapper, input, context };
}

describe("SecretSelect", () => {
  beforeEach(() => {
    utils.permission.setUserPermissions(["*"]);
    vi.mocked(coreApiClient.secret.getSecret).mockReset();
  });

  afterEach(() => {
    vi.clearAllMocks();
  });

  it("keeps the clear action available after the selected secret is deleted", async () => {
    vi.mocked(coreApiClient.secret.getSecret).mockRejectedValue(
      notFoundError()
    );

    const { wrapper, input, context } = mountSecretSelect("secret-deleted");

    await flushPromises();

    expect(coreApiClient.secret.getSecret).toHaveBeenCalledTimes(1);
    expect(coreApiClient.secret.getSecret).toHaveBeenCalledWith({
      name: "secret-deleted",
    });
    expect(wrapper.text()).toContain("所选密钥不存在或已被删除");
    expect(wrapper.text()).not.toContain("所选密钥还缺少字段：apiKey");
    expect(wrapper.find('button[aria-label="编辑密钥"]').exists()).toBe(false);
    expect(wrapper.find('button[aria-label="创建密钥"]').exists()).toBe(true);

    const clearButton = wrapper.find('button[aria-label="清除"]');
    expect(clearButton.exists()).toBe(true);
    await clearButton.trigger("click");

    expect(input).toHaveBeenCalledWith("");

    context._value = "";
    await flushPromises();

    expect(wrapper.find('button[aria-label="清除"]').exists()).toBe(false);
    expect(wrapper.text()).toContain(
      "当前没有选择密钥，你可以新建或者选择一个已有的密钥"
    );
  });

  it("does not report missing keys before the secret has loaded", async () => {
    let resolveSecret!: (response: { data: Secret }) => void;
    vi.mocked(coreApiClient.secret.getSecret).mockReturnValue(
      new Promise<{ data: Secret }>((resolve) => {
        resolveSecret = resolve;
      }) as never
    );

    const { wrapper } = mountSecretSelect("secret-existing");
    await flushPromises();

    expect(wrapper.text()).toContain("加载中");
    expect(wrapper.text()).not.toContain("所选密钥还缺少字段：apiKey");
    expect(wrapper.find('button[aria-label="清除"]').exists()).toBe(true);

    resolveSecret({
      data: createSecret("secret-existing", { otherKey: "value" }),
    });
    await flushPromises();

    expect(wrapper.text()).toContain("包含字段：otherKey");
    expect(wrapper.text()).toContain("所选密钥还缺少字段：apiKey");
  });

  it("shows the selected secret details when all required keys exist", async () => {
    vi.mocked(coreApiClient.secret.getSecret).mockResolvedValue({
      data: createSecret(
        "secret-existing",
        { apiKey: "value" },
        "DeepL API 密钥"
      ),
    } as never);

    const { wrapper } = mountSecretSelect("secret-existing");
    await flushPromises();

    expect(wrapper.text()).toContain("DeepL API 密钥");
    expect(wrapper.text()).toContain("包含字段：apiKey");
    expect(wrapper.text()).not.toContain("所选密钥还缺少字段：apiKey");
    expect(wrapper.find('button[aria-label="清除"]').exists()).toBe(true);
    expect(wrapper.find('button[aria-label="编辑密钥"]').exists()).toBe(true);
  });
});
