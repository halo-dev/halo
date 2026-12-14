<script lang="ts" setup>
import type { Menu } from "@halo-dev/api-client";
import {
  IconAddCircle,
  IconArrowDownLine,
  IconCheck,
  VDropdown,
  VDropdownDivider,
  VDropdownItem,
  VStatusDot,
  VTag,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { computed } from "vue";

const props = withDefaults(
  defineProps<{
    menus?: Menu[];
    selectedMenu?: Menu;
    menuItemCounts?: Record<string, number>;
    primaryMenuName?: string;
  }>(),
  {
    menus: () => [],
    selectedMenu: undefined,
    menuItemCounts: undefined,
    primaryMenuName: undefined,
  }
);

const emit = defineEmits<{
  (event: "select", menu: Menu): void;
  (event: "create"): void;
}>();

const canManage = computed(() => utils.permission.has(["system:menus:manage"]));

function getMenuItemCount(menu?: Menu) {
  if (!menu) {
    return 0;
  }

  return props.menuItemCounts?.[menu.metadata.name] || 0;
}

function isPrimary(menu: Menu) {
  return menu.metadata.name === props.primaryMenuName;
}

function shouldShowPrimaryTag(menu?: Menu) {
  return !!menu && isPrimary(menu);
}
</script>

<template>
  <VDropdown popper-class="w-72">
    <button
      type="button"
      class="group rounded-base focus-visible:ring-ring -ml-control-x-md h-control-md px-control-x-md hover:bg-surface-hover flex max-w-full min-w-0 cursor-pointer items-center gap-2 text-left transition-colors focus-visible:ring-2 focus-visible:outline-hidden"
      :aria-label="
        $t('core.menu.switcher.label', {
          name:
            selectedMenu?.spec.displayName ||
            $t('core.menu.switcher.placeholder'),
        })
      "
    >
      <span
        class="text-control-xl text-foreground min-w-0 truncate font-medium"
      >
        {{
          selectedMenu?.spec.displayName || $t("core.menu.switcher.placeholder")
        }}
      </span>
      <VTag
        v-if="shouldShowPrimaryTag(selectedMenu)"
        class="hidden shrink-0 sm:inline-flex!"
      >
        {{ $t("core.menu.list.fields.primary") }}
      </VTag>
      <span
        v-if="selectedMenu"
        class="text-foreground-muted hidden shrink-0 text-xs sm:inline!"
      >
        {{
          $t("core.menu.list.fields.items_count", {
            count: getMenuItemCount(selectedMenu),
          })
        }}
      </span>
      <span
        v-if="selectedMenu"
        class="text-foreground-muted shrink-0 text-xs sm:hidden!"
      >
        {{
          $t("core.menu.switcher.items_count", {
            count: getMenuItemCount(selectedMenu),
          })
        }}
      </span>
      <IconArrowDownLine
        class="text-foreground-subtle group-hover:text-foreground-secondary h-4 w-4 shrink-0 transition-transform"
      />
    </button>

    <template #popper>
      <VDropdownItem
        v-for="menu in menus"
        :key="menu.metadata.name"
        checkable
        :selected="selectedMenu?.metadata.name === menu.metadata.name"
        @click="emit('select', menu)"
      >
        <template #prefix-icon>
          <IconCheck
            v-if="selectedMenu?.metadata.name === menu.metadata.name"
            class="text-primary h-4 w-4 shrink-0"
          />
          <span v-else class="h-4 w-4 shrink-0"></span>
        </template>
        <span class="max-w-[8.5rem] truncate">
          {{ menu.spec.displayName }}
        </span>
        <VTag v-if="shouldShowPrimaryTag(menu)" class="shrink-0">
          {{ $t("core.menu.list.fields.primary") }}
        </VTag>
        <template #suffix-icon>
          <VStatusDot
            v-if="menu.metadata.deletionTimestamp"
            class="shrink-0"
            :label="$t('core.common.status.deleting')"
            state="warning"
            animate
          />
          <span v-else class="text-foreground-muted text-xs whitespace-nowrap">
            {{
              $t("core.menu.list.fields.items_count", {
                count: getMenuItemCount(menu),
              })
            }}
          </span>
        </template>
      </VDropdownItem>

      <VDropdownDivider v-if="canManage" />
      <VDropdownItem v-if="canManage" @click="emit('create')">
        <template #prefix-icon>
          <IconAddCircle class="h-4 w-4 shrink-0" />
        </template>
        {{ $t("core.menu.operations.create_menu.button") }}
      </VDropdownItem>
    </template>
  </VDropdown>
</template>
