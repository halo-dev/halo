import type { Menu, MenuItemTreeNode } from "@halo-dev/api-client";
import messages from "@intlify/unplugin-vue-i18n/messages";
import { mount } from "@vue/test-utils";
import { beforeEach, describe, expect, it, vi } from "vite-plus/test";
import { nextTick, ref, type Ref } from "vue";
import { createI18n } from "vue-i18n";
import Menus from "../Menus.vue";

const mocks = vi.hoisted(() => ({
  useMenus: vi.fn(),
  useQuery: vi.fn(),
  invalidateQueries: vi.fn(),
  setQueryData: vi.fn(),
}));

vi.mock("@tanstack/vue-query", () => ({
  useQuery: mocks.useQuery,
  useQueryClient: () => ({
    invalidateQueries: mocks.invalidateQueries,
    setQueryData: mocks.setQueryData,
  }),
}));

vi.mock("../composables/useMenus", () => ({
  useMenus: mocks.useMenus,
}));

vi.mock("@halo-dev/api-client", () => ({
  consoleApiClient: {
    menuItem: {
      listMenuItemTree: vi.fn(),
      updateMenuItemPosition: vi.fn(),
    },
  },
  coreApiClient: {
    menuItem: {
      getMenuItem: vi.fn(),
      deleteMenuItem: vi.fn(),
    },
  },
}));

vi.mock("@halo-dev/ui-shared", () => ({
  utils: { permission: { has: () => true } },
}));

vi.mock("@he-tree/vue", () => ({
  Draggable: { template: "<div />" },
}));

const i18n = createI18n({
  legacy: false,
  locale: "en",
  messages,
});

function createMenu(name: string, displayName: string): Menu {
  return {
    apiVersion: "v1alpha1",
    kind: "Menu",
    metadata: { name },
    spec: { displayName, menuItems: [] },
  } as Menu;
}

describe("Menus", () => {
  const menus = ref<Menu[]>([]);
  const menusLoading = ref(false);
  const menuTree = ref<MenuItemTreeNode[]>();
  const menuTreeLoading = ref(true);
  let selectedMenu: Ref<Menu | undefined>;
  let wrapper: ReturnType<typeof mountMenus>;

  function mountMenus() {
    selectedMenu = ref();

    mocks.useMenus.mockImplementation(
      (componentSelectedMenu: Ref<Menu | undefined>) => {
        selectedMenu = componentSelectedMenu;
        return {
          menus,
          isLoading: menusLoading,
          refetch: vi.fn(),
          menuItemCounts: ref({}),
          primaryMenuName: ref(),
          selectedMenuToUpdate: ref(),
          menuEditingModal: ref(false),
          handleSelect: vi.fn(),
          handleCloneMenu: vi.fn(),
          handleDeleteMenu: vi.fn(),
          handleOpenEditingModal: vi.fn(),
          handleSetPrimaryMenu: vi.fn(),
        };
      }
    );

    mocks.useQuery.mockReturnValue({
      data: menuTree,
      isLoading: menuTreeLoading,
      refetch: vi.fn(),
    });

    return mount(Menus, {
      global: {
        plugins: [i18n],
        directives: {
          permission: {},
        },
      },
    });
  }

  beforeEach(() => {
    vi.clearAllMocks();
    menus.value = [createMenu("primary", "Primary")];
    menusLoading.value = false;
    menuTree.value = undefined;
    menuTreeLoading.value = true;
    wrapper = mountMenus();
  });

  it("shows loading instead of the select-menu empty state before the first menu is selected", () => {
    expect(selectedMenu.value).toBeUndefined();
    expect(wrapper.find(".card-body svg.animate-spin").exists()).toBe(true);
    expect(wrapper.text()).not.toContain(
      "Choose a menu from the switcher above to edit its items."
    );
  });

  it("shows the menu item empty state only after the menu tree has loaded", async () => {
    selectedMenu.value = menus.value[0];
    menuTreeLoading.value = false;
    menuTree.value = [];
    await nextTick();

    expect(wrapper.find(".card-body svg.animate-spin").exists()).toBe(false);
    expect(wrapper.text()).toContain("There are no menu items currently.");
  });
});
