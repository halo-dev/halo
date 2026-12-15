import type { Menu } from "@halo-dev/api-client";
import { Toast } from "@halo-dev/components";
import { enableAutoUnmount, mount } from "@vue/test-utils";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
import MenuEditingModal from "../MenuEditingModal.vue";

const apiMocks = vi.hoisted(() => ({
  createMenu: vi.fn(),
  invalidateQueries: vi.fn(),
}));

vi.mock("@halo-dev/api-client", () => ({
  coreApiClient: {
    menu: {
      createMenu: apiMocks.createMenu,
      updateMenu: vi.fn(),
    },
  },
}));

vi.mock("@tanstack/vue-query", () => ({
  useQueryClient: () => ({
    invalidateQueries: apiMocks.invalidateQueries,
  }),
}));

vi.mock("@/formkit/utils/focus", () => ({
  setFocus: vi.fn(),
}));

vi.mock("vue-i18n", () => ({
  useI18n: () => ({
    t: (key: string) => key,
  }),
}));

describe("MenuEditingModal", () => {
  enableAutoUnmount(afterEach);

  beforeEach(() => {
    vi.clearAllMocks();
    vi.spyOn(Toast, "success").mockImplementation(() => "");
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("creates a menu without deprecated menuItems", async () => {
    const createdMenu: Menu = {
      apiVersion: "v1alpha1",
      kind: "Menu",
      metadata: { name: "menu-created" },
      spec: { displayName: "New menu" },
    };
    apiMocks.createMenu.mockResolvedValue({ data: createdMenu });

    const wrapper = mount(MenuEditingModal, {
      global: {
        mocks: {
          $t: (key: string) => key,
        },
        stubs: {
          FormKit: { template: "<form><slot /></form>" },
          SubmitButton: true,
          VButton: true,
          VModal: {
            template: '<div><slot /><slot name="footer" /></div>',
            methods: { close() {} },
          },
          VSpace: { template: "<div><slot /></div>" },
        },
      },
    });
    const state = wrapper.vm.$.setupState as {
      formState: Menu;
      handleSaveMenu: () => Promise<void>;
    };

    expect(state.formState.spec).not.toHaveProperty("menuItems");
    state.formState.spec.displayName = "New menu";
    await state.handleSaveMenu();

    expect(apiMocks.createMenu).toHaveBeenCalledTimes(1);
    const createdPayload = apiMocks.createMenu.mock.calls[0][0].menu as Menu;
    expect(createdPayload).toMatchObject({
      apiVersion: "v1alpha1",
      kind: "Menu",
      metadata: { name: "", generateName: "menu-" },
      spec: { displayName: "New menu" },
    });
    expect(createdPayload.spec).not.toHaveProperty("menuItems");
    expect(wrapper.emitted("created")).toEqual([[createdMenu]]);
    expect(apiMocks.invalidateQueries).toHaveBeenCalledWith({
      queryKey: ["menus"],
    });
  });
});
