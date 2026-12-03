<script lang="ts" setup>
import type { Menu } from "@halo-dev/api-client";
import { IconMore, VDropdown, VDropdownItem } from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { computed } from "vue";

const props = withDefaults(
  defineProps<{
    menu?: Menu;
    primaryMenuName?: string;
  }>(),
  {
    menu: undefined,
    primaryMenuName: undefined,
  }
);

const emit = defineEmits<{
  (event: "edit"): void;
  (event: "clone"): void;
  (event: "delete"): void;
  (event: "set-primary"): void;
}>();

const canManage = computed(() => utils.permission.has(["system:menus:manage"]));

const isPrimary = computed(
  () => props.menu?.metadata.name === props.primaryMenuName
);
</script>

<template>
  <VDropdown v-if="menu && canManage">
    <button
      type="button"
      class="rounded-base focus-visible:ring-ring h-control-md w-control-md inline-flex shrink-0 cursor-pointer items-center justify-center text-gray-500 transition-colors hover:bg-gray-100 hover:text-gray-900 focus-visible:ring-2 focus-visible:outline-hidden"
      :aria-label="$t('core.menu.operations.menu_actions')"
    >
      <IconMore class="h-4 w-4" />
    </button>
    <template #popper>
      <VDropdownItem v-if="!isPrimary" @click="emit('set-primary')">
        {{ $t("core.menu.operations.set_primary.button") }}
      </VDropdownItem>
      <VDropdownItem @click="emit('edit')">
        {{ $t("core.common.buttons.edit") }}
      </VDropdownItem>
      <VDropdownItem @click="emit('clone')">
        {{ $t("core.common.buttons.copy") }}
      </VDropdownItem>
      <VDropdownItem
        :disabled="isPrimary"
        type="danger"
        @click="emit('delete')"
      >
        {{ $t("core.common.buttons.delete") }}
      </VDropdownItem>
    </template>
  </VDropdown>
</template>
