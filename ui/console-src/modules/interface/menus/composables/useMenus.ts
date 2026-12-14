import type {
  Menu,
  MenuItem,
  MenuItemV1alpha1ApiListMenuItemRequest,
  MenuV1alpha1ApiListMenuRequest,
} from "@halo-dev/api-client";
import {
  consoleApiClient,
  coreApiClient,
  paginate,
} from "@halo-dev/api-client";
import { Dialog, Toast } from "@halo-dev/components";
import { useQuery, useQueryClient } from "@tanstack/vue-query";
import { useRouteQuery } from "@vueuse/router";
import { cloneDeep } from "es-toolkit";
import { ref, watch, type Ref } from "vue";
import { useI18n } from "vue-i18n";
import {
  buildMenuItemHierarchyPatch,
  findDefaultMenu,
  findFallbackMenuAfterDelete,
  resolveClonedParentName,
} from "../utils";

interface SystemMenuConfig {
  primary: string;
}

export function useMenus(selectedMenu: Ref<Menu | undefined>) {
  const { t } = useI18n();
  const queryClient = useQueryClient();

  const selectedMenuToUpdate = ref<Menu>();
  const menuEditingModal = ref(false);

  const {
    data: menus,
    isLoading,
    refetch,
  } = useQuery<Menu[]>({
    queryKey: ["menus"],
    queryFn: async () => {
      return await paginate<MenuV1alpha1ApiListMenuRequest, Menu>(
        (params) => coreApiClient.menu.listMenu(params),
        {
          size: 1000,
        }
      );
    },
    onSuccess(data) {
      if (!selectedMenu.value) {
        return;
      }

      const updatedMenu = data?.find(
        (menu) => menu.metadata.name === selectedMenu.value?.metadata.name
      );
      if (updatedMenu) {
        selectedMenu.value = updatedMenu;
      }
    },
    refetchInterval(data) {
      const hasDeletingMenu = data?.some(
        (menu) => !!menu.metadata.deletionTimestamp
      );
      return hasDeletingMenu ? 1000 : false;
    },
  });

  const { data: menuItemCounts, refetch: refetchMenuItemCounts } = useQuery<
    Record<string, number>
  >({
    queryKey: ["menu-item-counts"],
    queryFn: async () => {
      const items = await paginate<
        MenuItemV1alpha1ApiListMenuItemRequest,
        MenuItem
      >((params) => coreApiClient.menuItem.listMenuItem(params), {
        size: 1000,
      });

      return items.reduce<Record<string, number>>((counts, item) => {
        const menuName = item.spec.menuName;
        if (menuName) {
          counts[menuName] = (counts[menuName] || 0) + 1;
        }
        return counts;
      }, {});
    },
  });

  async function listMenuItemsByMenuName(menuName: string) {
    return await paginate<MenuItemV1alpha1ApiListMenuItemRequest, MenuItem>(
      (params) => coreApiClient.menuItem.listMenuItem(params),
      {
        fieldSelector: [`spec.menuName=${menuName}`],
        size: 1000,
      }
    );
  }

  const menuQuery = useRouteQuery<string | undefined>("menu");

  const handleSelect = (menu: Menu) => {
    selectedMenu.value = menu;
    menuQuery.value = menu.metadata.name;
  };

  const handleSelectAfterDelete = (menu: Menu, menuList: Menu[]) => {
    if (selectedMenu.value?.metadata.name !== menu.metadata.name) {
      return;
    }

    const fallbackMenu = findFallbackMenuAfterDelete(
      menuList,
      menu.metadata.name
    );
    selectedMenu.value = fallbackMenu;
    menuQuery.value = fallbackMenu?.metadata.name;
  };

  const handleCloneMenu = async (menu: Menu) => {
    Dialog.info({
      title: t("core.menu.operations.clone.title"),
      description: t("core.menu.operations.clone.description", {
        name: menu.spec.displayName,
      }),
      onConfirm: async () => {
        try {
          const originalItems = await listMenuItemsByMenuName(
            menu.metadata.name
          );

          const newMenu = cloneDeep(menu);
          newMenu.metadata.name = "";
          newMenu.metadata.generateName = "menu-";
          newMenu.spec.menuItems = [];

          const { data: createdMenu } = await coreApiClient.menu.createMenu({
            menu: newMenu,
          });

          if (originalItems.length) {
            const oldToNewNameMap = new Map<string, string>();

            const createNewItemPromises = originalItems.map((originalItem) => {
              const newItem = cloneDeep(originalItem);
              newItem.metadata.name = "";
              newItem.metadata.generateName = "menu-item-";
              newItem.spec.menuName = createdMenu.metadata.name;
              newItem.spec.parent = undefined;
              newItem.spec.children = undefined;
              return coreApiClient.menuItem
                .createMenuItem({ menuItem: newItem })
                .then((res) => {
                  oldToNewNameMap.set(
                    originalItem.metadata.name,
                    res.data.metadata.name
                  );
                  return res.data;
                });
            });

            await Promise.all(createNewItemPromises);

            const patchPromises: Promise<unknown>[] = [];
            for (const originalItem of originalItems) {
              const newName = oldToNewNameMap.get(originalItem.metadata.name);
              const clonedParentName = resolveClonedParentName(
                originalItem,
                oldToNewNameMap
              );
              if (newName) {
                patchPromises.push(
                  coreApiClient.menuItem.patchMenuItem({
                    name: newName,
                    jsonPatchInner: buildMenuItemHierarchyPatch(
                      {
                        ...originalItem,
                        spec: {
                          ...originalItem.spec,
                          menuName: createdMenu.metadata.name,
                          parent: clonedParentName,
                        },
                      },
                      createdMenu.metadata.name
                    ),
                  })
                );
              }
            }
            await Promise.all(patchPromises);
          }

          Toast.success(t("core.common.toast.copy_success"));
          await refetch();
          await refetchMenuItemCounts();
        } catch (e) {
          console.error("Failed to clone menu", e);
          Toast.error((e as Error).message);
        }
      },
    });
  };

  const handleDeleteMenu = async (menu: Menu) => {
    Dialog.warning({
      title: t("core.menu.operations.delete_menu.title"),
      description: t("core.menu.operations.delete_menu.description"),
      confirmType: "danger",
      onConfirm: async () => {
        let deleted = false;
        try {
          await consoleApiClient.menu.deleteMenu({
            name: menu.metadata.name,
          });
          deleted = true;

          Toast.success(t("core.common.toast.delete_success"));
        } catch (e) {
          console.error("Failed to delete menu", e);
        } finally {
          const { data } = await refetch();
          if (deleted) {
            handleSelectAfterDelete(menu, data || menus.value || []);
          }
          await refetchMenuItemCounts();
        }
      },
    });
  };

  const handleOpenEditingModal = (menu?: Menu) => {
    selectedMenuToUpdate.value = menu;
    menuEditingModal.value = true;
  };

  const { data: primaryMenuName, isLoading: isPrimaryMenuNameLoading } =
    useQuery({
      queryKey: ["primary-menu-name"],
      queryFn: async () => {
        const { data } =
          await consoleApiClient.configMap.system.getSystemConfigByGroup({
            group: "menu",
          });

        const { primary } = (data as SystemMenuConfig) || {};

        return primary;
      },
    });

  watch(
    [menus, primaryMenuName, isPrimaryMenuNameLoading],
    ([menuList, primaryName, isPrimaryLoading]) => {
      if (selectedMenu.value || !menuList?.length || isPrimaryLoading) {
        return;
      }

      const menu = findDefaultMenu(menuList, menuQuery.value, primaryName);
      if (menu) {
        handleSelect(menu);
      }
    },
    { immediate: true }
  );

  const handleSetPrimaryMenu = async (menu: Menu) => {
    await consoleApiClient.configMap.system.updateSystemConfigByGroup({
      group: "menu",
      body: {
        primary: menu.metadata.name,
      },
    });

    queryClient.setQueryData(["primary-menu-name"], menu.metadata.name);

    Toast.success(t("core.menu.operations.set_primary.toast_success"));
  };

  return {
    menus,
    isLoading,
    refetch,
    menuItemCounts,
    primaryMenuName,
    selectedMenuToUpdate,
    menuEditingModal,
    handleSelect,
    handleCloneMenu,
    handleDeleteMenu,
    handleOpenEditingModal,
    handleSetPrimaryMenu,
  };
}
