<script lang="ts" setup>
import {
  Dialog,
  IconAccountCircleLine,
  IconArrowDownLine,
  IconCheck,
  IconExchange,
  IconLogoutCircleRLine,
  IconSettings3Line,
  IconShieldUser,
  VAvatar,
  VButton,
  VDropdown,
  VDropdownDivider,
  VDropdownItem,
  VPopover,
  VTag,
} from "@halo-dev/components";
import { stores } from "@halo-dev/ui-shared";
import { storeToRefs } from "pinia";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import RiMoonLine from "~icons/ri/moon-line";
import RiSunLine from "~icons/ri/sun-line";
import { rbacAnnotations } from "@/constants/annotations";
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
  <div class="user-profile">
    <div v-if="currentUser?.user.spec.avatar" class="user-profile__avatar">
      <VAvatar
        :key="currentUser?.user.spec.avatar"
        :src="currentUser?.user.spec.avatar"
        :alt="currentUser?.user.spec.displayName"
        size="sm"
        circle
      ></VAvatar>
    </div>
    <div class="user-profile__info">
      <div
        class="user-profile__name"
        :title="currentUser?.user.spec.displayName"
      >
        {{ currentUser?.user.spec.displayName }}
      </div>
      <div v-if="currentUser?.roles.length" class="user-profile__roles">
        <VTag v-if="currentUser.roles.length === 1" size="sm">
          <template #leftIcon>
            <IconShieldUser />
          </template>
          {{
            currentUser.roles[0].metadata.annotations?.[
              rbacAnnotations.DISPLAY_NAME
            ] || currentUser.roles[0].metadata.name
          }}
        </VTag>
        <VPopover v-else>
          <div class="user-profile__roles-dropdown">
            <VTag size="sm">
              <template #leftIcon>
                <IconShieldUser />
              </template>
              {{ $t("core.sidebar.profile.aggregate_role") }}
            </VTag>
            <IconArrowDownLine />
          </div>
          <template #content>
            <div class="user-profile__roles-popper">
              <h2 class="user-profile__roles-title">
                {{ $t("core.sidebar.profile.aggregate_role") }}
              </h2>
              <div class="user-profile__roles-list">
                <VTag
                  v-for="role in currentUser.roles"
                  :key="role.metadata.name"
                  class="user-profile__role-tag"
                  size="sm"
                >
                  <template #leftIcon>
                    <IconShieldUser />
                  </template>
                  {{
                    role.metadata.annotations?.[rbacAnnotations.DISPLAY_NAME] ||
                    role.metadata.name
                  }}
                </VTag>
              </div>
            </div>
          </template>
        </VPopover>
      </div>
    </div>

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
  </div>
</template>

<style>
@reference "../styles/tailwind.css";

.user-profile {
  height: 70px;
  display: flex;
  width: 100%;
  gap: 0.75rem;
  background-color: var(--ui-color-surface);
  padding: 0.75rem;

  .user-profile__avatar {
    display: flex;
    flex-shrink: 0;
    align-items: center;
    align-self: center;
  }

  .user-profile__info {
    flex: 1;
    align-self: center;
    overflow: hidden;
  }

  .user-profile__name {
    display: block;
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;
    font-size: 0.875rem;
    font-weight: 500;
  }

  .user-profile__roles {
    display: flex;
    margin-top: 0.25rem;
  }

  .user-profile__roles-dropdown {
    display: flex;
    gap: 0.25rem;
  }

  .user-profile__roles-popper {
    padding: 0.25rem;
  }

  .user-profile__roles-title {
    color: var(--ui-color-foreground-secondary);
    font-size: 0.875rem;
    font-weight: 600;
    border-bottom: 1px solid var(--ui-color-surface-muted);
    padding-bottom: 0.375rem;
  }

  .user-profile__roles-list {
    display: flex;
    gap: 0.5rem;
    flex-wrap: wrap;
    margin-top: 0.5rem;
  }

  .user-profile__actions {
    display: flex;
    align-items: center;
    gap: 0.25rem;
  }
}
</style>
