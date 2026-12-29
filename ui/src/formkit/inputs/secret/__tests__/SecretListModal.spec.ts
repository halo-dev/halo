/* eslint-disable vue/one-component-per-file -- Test-local stubs isolate the modal from portal rendering. */
import type { Secret } from "@halo-dev/api-client";
import { paginate } from "@halo-dev/api-client";
import { QueryClient, VueQueryPlugin } from "@tanstack/vue-query";
import { flushPromises, mount } from "@vue/test-utils";
import { afterEach, describe, expect, it, vi } from "vite-plus/test";
import { defineComponent, h } from "vue";
import SecretListModal from "../components/SecretListModal.vue";

vi.mock("@halo-dev/api-client", () => ({
  paginate: vi.fn(),
  coreApiClient: {
    secret: {
      listSecret: vi.fn(),
      createSecret: vi.fn(),
      patchSecret: vi.fn(),
      deleteSecret: vi.fn(),
    },
  },
}));

const VModalStub = defineComponent({
  name: "VModal",
  emits: ["close"],
  setup(_, { emit, expose, slots }) {
    expose({
      close: () => emit("close"),
    });

    return () => h("div", [slots.default?.(), slots.footer?.()]);
  },
});

const VButtonStub = defineComponent({
  name: "VButton",
  props: {
    disabled: { type: Boolean, default: false },
  },
  emits: ["click"],
  template: `<button type="button" :disabled="disabled" @click="$emit('click', $event)"><slot /></button>`,
});

function mountModal(selectedSecretName: string, secrets: Secret[]) {
  vi.mocked(paginate).mockResolvedValue(secrets as never);
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
    logger: {
      log: () => undefined,
      warn: () => undefined,
      error: () => undefined,
    },
  });
  return mount(SecretListModal, {
    props: {
      selectedSecretName,
    },
    global: {
      plugins: [[VueQueryPlugin, { queryClient }]],
      stubs: {
        Modal: VModalStub,
        Button: VButtonStub,
        Empty: true,
        EntityContainer: true,
        Loading: true,
        Space: { template: "<div><slot /></div>" },
        SecretCreationModal: true,
        SecretListItem: true,
      },
      mocks: {
        $t: (key: string) => key,
      },
    },
  });
}

function findConfirmButton(wrapper: ReturnType<typeof mount>) {
  const button = wrapper
    .findAll("button")
    .find((item) => item.text().includes("core.common.buttons.confirm"));
  expect(button).toBeTruthy();
  return button!;
}

describe("SecretListModal", () => {
  afterEach(() => {
    vi.clearAllMocks();
  });

  it("disables confirm when the selected secret no longer exists", async () => {
    const wrapper = mountModal("secret-deleted", [
      { metadata: { name: "secret-other" } } as Secret,
    ]);
    await flushPromises();

    expect(findConfirmButton(wrapper).attributes("disabled")).toBeDefined();
    wrapper.unmount();
  });

  it("enables confirm and emits the selected secret when it exists", async () => {
    const wrapper = mountModal("secret-existing", [
      { metadata: { name: "secret-existing" } } as Secret,
    ]);
    await flushPromises();

    const confirmButton = findConfirmButton(wrapper);
    expect(confirmButton.attributes("disabled")).toBeUndefined();

    await confirmButton.trigger("click");

    expect(wrapper.emitted("select")?.[0]).toEqual(["secret-existing"]);
    wrapper.unmount();
  });
});
