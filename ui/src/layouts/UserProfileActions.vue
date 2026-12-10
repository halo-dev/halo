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
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";
import RiComputerLine from "~icons/ri/computer-line";
import RiMoonLine from "~icons/ri/moon-line";
import RiSunLine from "~icons/ri/sun-line";
import { useThemeStore } from "@/stores/theme";
import { isConsoleAccessDisallowed } from "@/utils/role";
import ThemeSettingsModal from "./ThemeSettingsModal.vue";

const props = defineProps<{
  platform?: "console" | "uc";
}>();

const { t } = useI18n();

const { currentUser } = storeToRefs(stores.currentUser());
const themeStore = useThemeStore();
const themeSettingsVisible = ref(false);

const showAppearanceSwitcher = computed(() => themeStore.allowUserAppearance);
const showThemeSettings = computed(() => themeStore.allowUserTheme);

const appearanceItems = computed(() => [
  {
    value: "auto" as const,
    label: t("core.sidebar.operations.appearance.auto"),
    icon: RiComputerLine,
  },
  {
    value: "light" as const,
    label: t("core.sidebar.operations.appearance.light"),
    icon: RiSunLine,
  },
  {
    value: "dark" as const,
    label: t("core.sidebar.operations.appearance.dark"),
    icon: RiMoonLine,
  },
]);

const appearanceIcon = computed(() => {
  if (themeStore.appearanceMode === "auto") {
    return RiComputerLine;
  }
  return themeStore.appearance === "dark" ? RiMoonLine : RiSunLine;
});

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
    <VButton
      v-if="!showAppearanceSwitcher && showThemeSettings"
      :label="t('core.sidebar.operations.theme.settings')"
      variant="ghost"
      shape="circle"
      size="sm"
      @click="themeSettingsVisible = true"
    >
      <template #icon>
        <component :is="appearanceIcon" />
      </template>
    </VButton>
    <VDropdown v-else-if="showAppearanceSwitcher" placement="top-end">
      <VButton
        :label="t('core.sidebar.operations.appearance.tooltip')"
        variant="ghost"
        shape="circle"
        size="sm"
      >
        <template #icon>
          <component :is="appearanceIcon" />
        </template>
      </VButton>
      <template #popper>
        <template v-if="showAppearanceSwitcher">
          <VDropdownItem
            v-for="item in appearanceItems"
            :key="item.value"
            :selected="themeStore.appearanceMode === item.value"
            checkable
            @click="themeStore.setAppearance(item.value)"
          >
            <template #prefix-icon>
              <component :is="item.icon" />
            </template>
            <template #suffix-icon>
              <IconCheck v-if="themeStore.appearanceMode === item.value" />
            </template>
            {{ item.label }}
          </VDropdownItem>
          <VDropdownDivider v-if="showThemeSettings" />
        </template>
        <VDropdownItem
          v-if="showThemeSettings"
          @click="themeSettingsVisible = true"
        >
          <template #prefix-icon>
            <IconSettings3Line />
          </template>
          {{ t("core.sidebar.operations.theme.settings") }}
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
    <ThemeSettingsModal v-model:visible="themeSettingsVisible" />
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
