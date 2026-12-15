import type { Menu, MenuItem } from "@halo-dev/api-client";
import { Dialog } from "@halo-dev/components";
import { beforeEach, describe, expect, it, vi } from "vite-plus/test";
import { ref } from "vue";
import { useMenus } from "../useMenus";

const mocks = vi.hoisted(() => ({
  paginate: vi.fn(),
  createMenu: vi.fn(),
  createMenuItem: vi.fn(),
  patchMenuItem: vi.fn(),
  toastSuccess: vi.fn(),
  toastError: vi.fn(),
  refetch: vi.fn(),
}));

vi.mock("@halo-dev/api-client", () => ({
  consoleApiClient: {
    configMap: {
      system: {
        getSystemConfigByGroup: vi.fn(),
        updateSystemConfigByGroup: vi.fn(),
      },
    },
    menu: {
      deleteMenu: vi.fn(),
    },
  },
  coreApiClient: {
    menu: {
      listMenu: vi.fn(),
      createMenu: mocks.createMenu,
    },
    menuItem: {
      listMenuItem: vi.fn(),
      createMenuItem: mocks.createMenuItem,
      patchMenuItem: mocks.patchMenuItem,
    },
  },
  paginate: mocks.paginate,
}));

vi.mock("@halo-dev/components", () => ({
  Dialog: {
    info: vi.fn(),
    warning: vi.fn(),
  },
  Toast: {
    success: mocks.toastSuccess,
    error: mocks.toastError,
  },
}));

vi.mock("@tanstack/vue-query", async () => {
  const { ref: vueRef } = await import("vue");

  return {
    useQuery: () => ({
      data: vueRef(undefined),
      isLoading: vueRef(false),
      refetch: mocks.refetch,
    }),
    useQueryClient: () => ({
      invalidateQueries: vi.fn(),
      setQueryData: vi.fn(),
    }),
  };
});

vi.mock("@vueuse/router", async () => {
  const { ref: vueRef } = await import("vue");

  return {
    useRouteQuery: () => vueRef(undefined),
  };
});

vi.mock("vue-i18n", () => ({
  useI18n: () => ({
    t: (key: string) => key,
  }),
}));

const sourceMenu: Menu = {
  apiVersion: "v1alpha1",
  kind: "Menu",
  metadata: { name: "primary" },
  spec: {
    displayName: "Primary",
    menuItems: ["categories", "home"],
  },
};

const categoriesItem: MenuItem = {
  apiVersion: "v1alpha1",
  kind: "MenuItem",
  metadata: { name: "categories" },
  spec: {
    displayName: "Categories",
    menuName: "primary",
    children: ["home"],
    priority: 1,
  },
};

const homeItem: MenuItem = {
  apiVersion: "v1alpha1",
  kind: "MenuItem",
  metadata: { name: "home" },
  spec: {
    displayName: "Home",
    menuName: "primary",
    parent: "categories",
    children: [],
    priority: 0,
  },
};

describe("useMenus", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.paginate.mockResolvedValue([categoriesItem, homeItem]);
    mocks.createMenu.mockResolvedValue({
      data: {
        apiVersion: "v1alpha1",
        kind: "Menu",
        metadata: { name: "cloned-menu" },
        spec: { displayName: "Primary" },
      } satisfies Menu,
    });
    mocks.createMenuItem.mockImplementation(
      ({ menuItem }: { menuItem: MenuItem }) =>
        Promise.resolve({
          data: {
            ...menuItem,
            metadata: {
              ...menuItem.metadata,
              name: `new-${menuItem.spec.displayName?.toLowerCase()}`,
            },
          },
        })
    );
    mocks.patchMenuItem.mockResolvedValue({ data: {} });
    mocks.refetch.mockResolvedValue({ data: [] });
  });

  it("clones menu hierarchy without writing deprecated fields", async () => {
    const { handleCloneMenu } = useMenus(ref(sourceMenu));

    await handleCloneMenu(sourceMenu);
    const onConfirm = vi.mocked(Dialog.info).mock.calls[0][0].onConfirm;
    expect(onConfirm).toBeTypeOf("function");
    await onConfirm?.();

    const clonedMenu = mocks.createMenu.mock.calls[0][0].menu as Menu;
    expect(clonedMenu.metadata).toMatchObject({
      name: "",
      generateName: "menu-",
    });
    expect(clonedMenu.spec).toEqual({ displayName: "Primary" });
    expect(clonedMenu.spec).not.toHaveProperty("menuItems");

    const clonedItems = mocks.createMenuItem.mock.calls.map(
      (call) => call[0].menuItem as MenuItem
    );
    expect(clonedItems).toHaveLength(2);
    for (const clonedItem of clonedItems) {
      expect(clonedItem.metadata.name).toBe("");
      expect(clonedItem.metadata.generateName).toBe("menu-item-");
      expect(clonedItem.spec.menuName).toBe("cloned-menu");
      expect(clonedItem.spec.parent).toBeUndefined();
      expect(clonedItem.spec).not.toHaveProperty("children");
    }

    expect(mocks.patchMenuItem).toHaveBeenCalledWith({
      name: "new-categories",
      jsonPatchInner: [
        { op: "add", path: "/spec/priority", value: 1 },
        { op: "add", path: "/spec/menuName", value: "cloned-menu" },
      ],
    });
    expect(mocks.patchMenuItem).toHaveBeenCalledWith({
      name: "new-home",
      jsonPatchInner: [
        { op: "add", path: "/spec/priority", value: 0 },
        { op: "add", path: "/spec/menuName", value: "cloned-menu" },
        { op: "add", path: "/spec/parent", value: "new-categories" },
      ],
    });
    expect(mocks.refetch).toHaveBeenCalled();
    expect(mocks.toastSuccess).toHaveBeenCalledWith(
      "core.common.toast.copy_success"
    );
    expect(mocks.toastError).not.toHaveBeenCalled();
  });
});
