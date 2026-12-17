<script lang="ts" setup>
import type { Menu, MenuItem, MenuItemTreeNode } from "@halo-dev/api-client";
import { consoleApiClient, coreApiClient } from "@halo-dev/api-client";
import {
  Dialog,
  IconAddCircle,
  IconList,
  IconListSettings,
  IconMore,
  Toast,
  VButton,
  VCard,
  VDropdown,
  VDropdownItem,
  VEmpty,
  VLoading,
  VPageShell,
  VPageHeader,
  VSpace,
  VStatusDot,
  VTag,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { Draggable } from "@he-tree/vue";
import "@he-tree/vue/style/default.css";
import { useQuery, useQueryClient } from "@tanstack/vue-query";
import { cloneDeep } from "es-toolkit";
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";
import MenuEditingModal from "./components/MenuEditingModal.vue";
import MenuItemEditingModal from "./components/MenuItemEditingModal.vue";
import MenuOperations from "./components/MenuOperations.vue";
import MenuSwitcher from "./components/MenuSwitcher.vue";
import { useMenus } from "./composables/useMenus";
import {
  buildMenuItemPositionRequest,
  flattenMenuItemTreeNodes,
  getMenuItemTreeNodeChildrenNames,
} from "./utils";

const { t } = useI18n();
const queryClient = useQueryClient();

const menuTreeItems = ref<MenuItemTreeNode[]>([]);
const previousMenuTreeItems = ref<MenuItemTreeNode[]>([]);
const selectedMenu = ref<Menu>();
const selectedMenuItem = ref<MenuItem>();
const selectedParentMenuItem = ref<MenuItem>();
const menuItemEditingModal = ref();

const {
  menus,
  isLoading: isMenusLoading,
  refetch: refetchMenus,
  menuItemCounts,
  primaryMenuName,
  selectedMenuToUpdate,
  menuEditingModal,
  handleSelect: handleSelectMenu,
  handleCloneMenu,
  handleDeleteMenu,
  handleOpenEditingModal: handleOpenMenuEditingModal,
  handleSetPrimaryMenu,
} = useMenus(selectedMenu);

const handleEditSelectedMenu = () => {
  if (selectedMenu.value) {
    handleOpenMenuEditingModal(selectedMenu.value);
  }
};

const handleCloneSelectedMenu = () => {
  if (selectedMenu.value) {
    handleCloneMenu(selectedMenu.value);
  }
};

const handleDeleteSelectedMenu = () => {
  if (selectedMenu.value) {
    handleDeleteMenu(selectedMenu.value);
  }
};

const handleSetPrimarySelectedMenu = () => {
  if (selectedMenu.value) {
    handleSetPrimaryMenu(selectedMenu.value);
  }
};

const {
  data: menuItemTree,
  isLoading: isMenuTreeLoading,
  refetch,
} = useQuery<MenuItemTreeNode[]>({
  queryKey: ["menu-item-tree", selectedMenu],
  queryFn: async () => {
    const menuName = selectedMenu.value?.metadata.name;
    if (!menuName) {
      return [];
    }

    const { data } = await consoleApiClient.menuItem.listMenuItemTree({
      menuName,
    });
    return data;
  },
  onSuccess(data) {
    menuTreeItems.value = data;
    previousMenuTreeItems.value = cloneDeep(data);
  },
  refetchInterval(data) {
    const deletingMenuItems = flattenMenuItemTreeNodes(data || []).filter(
      (node) => !!node.menuItem.metadata.deletionTimestamp
    );
    return deletingMenuItems?.length ? 1000 : false;
  },
  enabled: computed(() => !!selectedMenu.value),
});

const handleOpenEditingModal = (node: MenuItemTreeNode) => {
  coreApiClient.menuItem
    .getMenuItem({
      name: node.menuItem.metadata.name,
    })
    .then((response) => {
      selectedMenuItem.value = response.data;
      menuItemEditingModal.value = true;
    });
};

const handleOpenCreateByParentModal = (node: MenuItemTreeNode) => {
  selectedParentMenuItem.value = node.menuItem;
  menuItemEditingModal.value = true;
};

const onMenuItemEditingModalClose = () => {
  selectedParentMenuItem.value = undefined;
  selectedMenuItem.value = undefined;
  menuItemEditingModal.value = false;
};

const onMenuItemSaved = async (
  _menuItem: MenuItem,
  updatedMenuItemTree?: MenuItemTreeNode[]
) => {
  if (!selectedMenu.value) {
    return;
  }

  await queryClient.invalidateQueries({ queryKey: ["menu-item-counts"] });
  await queryClient.invalidateQueries({ queryKey: ["menus"] });
  if (updatedMenuItemTree) {
    queryClient.setQueryData(
      ["menu-item-tree", selectedMenu],
      updatedMenuItemTree
    );
    menuTreeItems.value = updatedMenuItemTree;
    previousMenuTreeItems.value = cloneDeep(updatedMenuItemTree);
    return;
  }

  await refetch();
};

const positionUpdating = ref(false);

async function handleUpdatePosition() {
  if (positionUpdating.value) {
    return;
  }

  const selectedMenuName = selectedMenu.value?.metadata.name;
  if (!selectedMenuName) {
    return;
  }

  const positionRequest = buildMenuItemPositionRequest(
    previousMenuTreeItems.value,
    menuTreeItems.value
  );
  if (!positionRequest) {
    previousMenuTreeItems.value = cloneDeep(menuTreeItems.value);
    return;
  }

  try {
    positionUpdating.value = true;
    const { data } = await consoleApiClient.menuItem.updateMenuItemPosition({
      name: positionRequest.name,
      menuItemPositionRequest: {
        menuName: selectedMenuName,
        parentName: positionRequest.parentName,
        beforeName: positionRequest.beforeName,
      },
    });
    menuTreeItems.value = data;
    previousMenuTreeItems.value = cloneDeep(data);
  } catch (e) {
    console.error("Failed to update menu items", e);
    await refetch();
  } finally {
    await queryClient.invalidateQueries({ queryKey: ["menus"] });
    positionUpdating.value = false;
  }
}

const handleDelete = async (node: MenuItemTreeNode) => {
  Dialog.info({
    title: t("core.menu.operations.delete_menu_item.title"),
    description: t("core.menu.operations.delete_menu_item.description"),
    confirmType: "danger",
    onConfirm: async () => {
      await coreApiClient.menuItem.deleteMenuItem({
        name: node.menuItem.metadata.name,
      });

      const childrenNames = getMenuItemTreeNodeChildrenNames(node);

      if (childrenNames.length) {
        const deleteChildrenRequests = childrenNames.map((name) =>
          coreApiClient.menuItem.deleteMenuItem({
            name,
          })
        );
        await Promise.all(deleteChildrenRequests);
      }

      await refetch();

      await queryClient.invalidateQueries({ queryKey: ["menu-item-counts"] });
      await queryClient.invalidateQueries({ queryKey: ["menus"] });

      Toast.success(t("core.common.toast.delete_success"));
    },
  });
};

const TargetRef = {
  Post: t("core.menu.menu_item_editing_modal.fields.ref_kind.options.post"),
  SinglePage: t(
    "core.menu.menu_item_editing_modal.fields.ref_kind.options.single_page"
  ),
  Category: t(
    "core.menu.menu_item_editing_modal.fields.ref_kind.options.category"
  ),
  Tag: t("core.menu.menu_item_editing_modal.fields.ref_kind.options.tag"),
};

function getMenuItemRefDisplayName(node: MenuItemTreeNode) {
  const { kind } = node.menuItem.spec.targetRef || {};

  if (kind && TargetRef[kind]) {
    return TargetRef[kind];
  }

  return undefined;
}
</script>
<template>
  <MenuEditingModal
    v-if="menuEditingModal"
    :menu="selectedMenuToUpdate"
    @close="menuEditingModal = false"
    @created="handleSelectMenu"
  />
  <MenuItemEditingModal
    v-if="menuItemEditingModal && selectedMenu"
    :menu-item="selectedMenuItem"
    :menu-item-tree="menuItemTree || []"
    :parent-menu-item="selectedParentMenuItem"
    :menu="selectedMenu"
    @close="onMenuItemEditingModalClose"
    @saved="onMenuItemSaved"
  />
  <VPageShell>
    <template #header>
      <VPageHeader :title="$t('core.menu.title')">
        <template #icon>
          <IconListSettings />
        </template>
      </VPageHeader>
    </template>

    <VCard v-if="isMenusLoading" flush>
      <VLoading />
    </VCard>
    <VCard v-else-if="!menus?.length" flush>
      <VEmpty
        :message="$t('core.menu.empty.message')"
        :title="$t('core.menu.empty.title')"
      >
        <template #actions>
          <VSpace>
            <VButton
              v-permission="['system:menus:manage']"
              color="primary"
              @click="handleOpenMenuEditingModal()"
            >
              <template #icon>
                <IconAddCircle />
              </template>
              {{ $t("core.menu.operations.create_menu.button") }}
            </VButton>
            <VButton size="sm" @click="refetchMenus()">
              {{ $t("core.common.buttons.refresh") }}
            </VButton>
          </VSpace>
        </template>
      </VEmpty>
    </VCard>
    <VCard v-else flush>
      <template #toolbar>
        <div class="flex min-w-0 items-center justify-between gap-2">
          <div class="flex min-w-0 flex-1 items-center gap-1">
            <MenuSwitcher
              :menus="menus"
              :selected-menu="selectedMenu"
              :menu-item-counts="menuItemCounts"
              :primary-menu-name="primaryMenuName"
              @select="handleSelectMenu"
              @create="handleOpenMenuEditingModal()"
            />
            <MenuOperations
              v-if="selectedMenu"
              :menu="selectedMenu"
              :primary-menu-name="primaryMenuName"
              @edit="handleEditSelectedMenu"
              @clone="handleCloneSelectedMenu"
              @delete="handleDeleteSelectedMenu"
              @set-primary="handleSetPrimarySelectedMenu"
            />
          </div>
          <VButton
            v-permission="['system:menus:manage']"
            color="primary"
            class="shrink-0"
            :disabled="!selectedMenu"
            @click="menuItemEditingModal = true"
          >
            <template #icon>
              <IconAddCircle />
            </template>
            <span class="hidden sm:inline!">
              {{ $t("core.menu.operations.create_menu_item.button") }}
            </span>
            <span class="sm:hidden!">{{ $t("core.common.buttons.new") }}</span>
          </VButton>
        </div>
      </template>
      <VLoading v-if="isMenuTreeLoading" />
      <VEmpty
        v-else-if="!selectedMenu"
        :message="$t('core.menu.select_menu_empty.message')"
        :title="$t('core.menu.select_menu_empty.title')"
      />
      <Transition v-else-if="!menuItemTree?.length" appear name="fade">
        <VEmpty
          :message="$t('core.menu.menu_item_empty.message')"
          :title="$t('core.menu.menu_item_empty.title')"
        >
          <template #actions>
            <VSpace>
              <VButton
                v-permission="['system:menus:manage']"
                color="primary"
                @click="menuItemEditingModal = true"
              >
                <template #icon>
                  <IconAddCircle />
                </template>
                {{ $t("core.menu.operations.create_menu_item.button") }}
              </VButton>
              <VButton @click="refetch()">
                {{ $t("core.common.buttons.refresh") }}
              </VButton>
            </VSpace>
          </template>
        </VEmpty>
      </Transition>
      <Transition v-else appear name="fade">
        <Draggable
          v-model="menuTreeItems"
          :class="{
            'cursor-progress opacity-60': positionUpdating,
          }"
          :disable-drag="positionUpdating"
          trigger-class="drag-element"
          :indent="40"
          @after-drop="handleUpdatePosition"
        >
          <template #default="{ node }">
            <div
              class="group hover:bg-surface-hover relative flex w-full items-center justify-between px-4 py-3"
            >
              <div class="min-w-0 flex-1 shrink">
                <div
                  v-permission="['system:menus:manage']"
                  class="drag-element bg-surface-muted hover:bg-surface-hover absolute inset-y-0 left-0 hidden w-3.5 cursor-move items-center transition-all group-hover:flex! [@media(hover:none)]:flex!"
                >
                  <IconList class="h-3.5 w-3.5" />
                </div>
                <div class="flex flex-col gap-1">
                  <div class="inline-flex items-center gap-2">
                    <span class="text-foreground truncate text-sm font-medium">
                      {{
                        node.menuItem.status?.displayName ||
                        node.menuItem.spec.displayName
                      }}
                    </span>
                    <VTag v-if="getMenuItemRefDisplayName(node)">
                      {{ getMenuItemRefDisplayName(node) }}
                    </VTag>
                  </div>
                  <a
                    v-if="node.menuItem.status?.href"
                    :href="node.menuItem.status?.href"
                    :title="node.menuItem.status?.href"
                    target="_blank"
                    class="text-foreground-muted group-hover:text-foreground max-w-full self-start truncate rounded-xs text-xs"
                  >
                    {{ node.menuItem.status?.href }}
                  </a>
                </div>
              </div>
              <div class="flex flex-none items-center gap-6">
                <VStatusDot
                  v-if="node.menuItem.metadata.deletionTimestamp"
                  :label="$t('core.common.status.deleting')"
                  color="warning"
                  animate
                />
                <VDropdown v-if="utils.permission.has(['system:menus:manage'])">
                  <div @click.stop>
                    <VButton
                      size="sm"
                      variant="ghost"
                      :label="$t('core.common.buttons.more')"
                    >
                      <template #icon>
                        <IconMore />
                      </template>
                    </VButton>
                  </div>
                  <template #popper>
                    <VDropdownItem @click="handleOpenEditingModal(node)">
                      {{ $t("core.common.buttons.edit") }}
                    </VDropdownItem>
                    <VDropdownItem @click="handleOpenCreateByParentModal(node)">
                      {{ $t("core.menu.operations.add_sub_menu_item.button") }}
                    </VDropdownItem>
                    <VDropdownItem type="danger" @click="handleDelete(node)">
                      {{ $t("core.common.buttons.delete") }}
                    </VDropdownItem>
                  </template>
                </VDropdown>
              </div>
            </div>
          </template>
        </Draggable>
      </Transition>
    </VCard>
  </VPageShell>
</template>
<style scoped>
@reference "../../../../src/styles/tailwind.css";

:deep(.vtlist-inner) {
  @apply divide-border divide-y;
}
:deep(.he-tree-drag-placeholder) {
  height: 60px;
  border: 1px dashed var(--ui-color-primary);
  background-color: color-mix(
    in oklab,
    var(--ui-color-primary) 12%,
    transparent
  );
}
</style>
