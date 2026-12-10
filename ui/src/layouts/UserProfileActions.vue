<script lang="ts" setup>
import {
  Dialog,
  IconAccountCircleLine,
  IconCheck,
  IconExchange,
  IconLogoutCircleRLine,
  IconSettings3Line,
  VButton,
  VDropdown,
  VDropdownDivider,
  VDropdownItem,
} from "@halo-dev/components";
import { stores } from "@halo-dev/ui-shared";
import { storeToRefs } from "pinia";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import RiMoonLine from "~icons/ri/moon-line";
import RiSunLine from "~icons/ri/sun-line";
import { themePresets, useThemeStore, type ThemePreset } from "@/stores/theme";
import { isConsoleAccessDisallowed } from "@/utils/role";

const props = defineProps<{
  platform?: "console" | "uc";
}>();

const { t } = useI18n();

const { currentUser } = storeToRefs(stores.currentUser());
const themeStore = useThemeStore();

const presetLabelKeys: Record<ThemePreset, string> = {
  default: /* @x18n-key */ "core.sidebar.operations.theme.default",
  catppuccin: /* @x18n-key */ "core.sidebar.operations.theme.catppuccin",
};

const presetItems = computed(() =>
  themePresets.map((preset) => ({
    value: preset,
    label: t(presetLabelKeys[preset]),
  }))
);

const handleLogout = () => {
  Dialog.warning({
    title: t("core.sidebar.operations.logout.title"),
    description: t("core.sidebar.operations.logout.description"),
    onConfirm: async () => {
      window.location.href = "/logout";
    },
  });
};

const disallowAccessConsole = computed(() =>
  isConsoleAccessDisallowed(currentUser.value?.roles)
);

const actions = computed(() => {
  const items = [
    {
      label: t("core.sidebar.operations.logout.tooltip"),
      icon: IconLogoutCircleRLine,
      onClick: handleLogout,
    },
  ];

  if (currentUser.value?.impersonator) {
    items.unshift({
      label: t("core.impersonation.operations.exit.tooltip"),
      icon: IconExchange,
      onClick: () => {
        window.location.href = "/logout/impersonate";
      },
    });
  }

  if (props.platform === "console") {
    items.unshift({
      label: t("core.sidebar.operations.profile.tooltip"),
      icon: IconAccountCircleLine,
      onClick: () => {
        window.location.href = "/uc";
      },
    });
  }

  if (props.platform === "uc" && !disallowAccessConsole.value) {
    items.unshift({
      label: t("core.uc_sidebar.operations.console.tooltip"),
      icon: IconSettings3Line,
      onClick: () => {
        window.location.href = "/console";
      },
    });
  }

  return items;
});
</script>

<template>
  <div class="user-profile__actions">
    <VDropdown placement="top-end">
      <VButton
        :label="t('core.sidebar.operations.appearance.tooltip')"
        variant="ghost"
        shape="circle"
        size="sm"
      >
        <template #icon>
          <RiSunLine v-if="themeStore.isDark" />
          <RiMoonLine v-else />
        </template>
      </VButton>
      <template #popper>
        <VDropdownItem
          :selected="themeStore.appearance === 'light'"
          checkable
          @click="themeStore.setAppearance('light')"
        >
          <template #prefix-icon>
            <RiSunLine />
          </template>
          <template #suffix-icon>
            <IconCheck v-if="themeStore.appearance === 'light'" />
          </template>
          {{ t("core.sidebar.operations.appearance.light") }}
        </VDropdownItem>
        <VDropdownItem
          :selected="themeStore.appearance === 'dark'"
          checkable
          @click="themeStore.setAppearance('dark')"
        >
          <template #prefix-icon>
            <RiMoonLine />
          </template>
          <template #suffix-icon>
            <IconCheck v-if="themeStore.appearance === 'dark'" />
          </template>
          {{ t("core.sidebar.operations.appearance.dark") }}
        </VDropdownItem>
        <VDropdownDivider />
        <VDropdownItem
          v-for="item in presetItems"
          :key="item.value"
          :selected="themeStore.themePreset === item.value"
          checkable
          @click="themeStore.setThemePreset(item.value)"
        >
          <template #suffix-icon>
            <IconCheck v-if="themeStore.themePreset === item.value" />
          </template>
          {{ item.label }}
        </VDropdownItem>
      </template>
    </VDropdown>
    <VButton
      v-for="action in actions"
      :key="action.label"
      :label="action.label"
      variant="ghost"
      shape="circle"
      size="sm"
      @click="action.onClick"
    >
      <template #icon>
        <component :is="action.icon" />
      </template>
    </VButton>
  </div>
</template>

<style>
@reference "../styles/tailwind.css";

.user-profile__actions {
  display: flex;
  align-items: center;
  gap: 0.25rem;
}
</style>
