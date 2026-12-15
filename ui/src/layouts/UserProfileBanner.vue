<script lang="ts" setup>
import {
  Dialog,
  IconAccountCircleLine,
  IconExchange,
  IconLogoutCircleRLine,
  IconPalette,
  IconSettings3Line,
  IconShieldUser,
  VAvatar,
  VDropdown,
  VDropdownDivider,
  VDropdownItem,
  VTag,
  vTooltip,
} from "@halo-dev/components";
import { stores } from "@halo-dev/ui-shared";
import { storeToRefs } from "pinia";
import { computed, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import RiComputerLine from "~icons/ri/computer-line";
import RiExpandUpDownLine from "~icons/ri/expand-up-down-line";
import RiExternalLinkLine from "~icons/ri/external-link-line";
import RiMoonLine from "~icons/ri/moon-line";
import RiSunLine from "~icons/ri/sun-line";
import { rbacAnnotations } from "@/constants/annotations";
import { useThemeStore } from "@/stores/theme";
import { isConsoleAccessDisallowed } from "@/utils/role";
import ThemeSettingsModal from "./ThemeSettingsModal.vue";

const props = defineProps<{
  platform?: "console" | "uc";
  collapsed?: boolean;
}>();

const { t } = useI18n();
const { currentUser } = storeToRefs(stores.currentUser());
const themeStore = useThemeStore();

const dropdownOpen = ref(false);
const themeSettingsVisible = ref(false);

watch(
  () => props.collapsed,
  () => {
    dropdownOpen.value = false;
  }
);

const displayName = computed(() => {
  return (
    currentUser.value?.user.spec.displayName ||
    currentUser.value?.user.metadata.name ||
    ""
  );
});

const secondaryText = computed(() => {
  const email = currentUser.value?.user.spec.email;
  if (email) {
    return email;
  }

  const username = currentUser.value?.user.metadata.name;
  if (username && username !== displayName.value) {
    return `@${username}`;
  }

  return "";
});

const roleLabels = computed(() => {
  return (currentUser.value?.roles ?? []).map((role) => ({
    name: role.metadata.name,
    label:
      role.metadata.annotations?.[rbacAnnotations.DISPLAY_NAME] ||
      role.metadata.name,
  }));
});

const roleSummary = computed(() => {
  if (roleLabels.value.length === 1) {
    return roleLabels.value[0].label;
  }

  if (roleLabels.value.length > 1) {
    return `${t("core.sidebar.profile.aggregate_role")} (${roleLabels.value.length})`;
  }

  return secondaryText.value;
});

const triggerAriaLabel = computed(() => {
  return displayName.value || t("core.sidebar.operations.profile.tooltip");
});

const collapsedTooltip = computed(() => {
  if (!props.collapsed || dropdownOpen.value || !displayName.value) {
    return false;
  }

  return {
    content: displayName.value,
    placement: "right" as const,
    distance: 12,
  };
});

const disallowAccessConsole = computed(() =>
  isConsoleAccessDisallowed(currentUser.value?.roles)
);

const platformAction = computed(() => {
  if (props.platform === "console") {
    return {
      label: t("core.sidebar.operations.profile.tooltip"),
      icon: IconAccountCircleLine,
      href: "/uc",
    };
  }

  if (props.platform === "uc" && !disallowAccessConsole.value) {
    return {
      label: t("core.uc_sidebar.operations.console.tooltip"),
      icon: IconSettings3Line,
      href: "/console",
    };
  }

  return null;
});

const showAppearanceSwitcher = computed(() => themeStore.allowUserAppearance);
const showThemeSettings = computed(() => themeStore.allowUserTheme);
const hasAppearanceGroup = computed(() => {
  return showAppearanceSwitcher.value || showThemeSettings.value;
});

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

function handleNavigate(href: string) {
  window.location.href = href;
}

function handleOpenThemeSettings() {
  themeSettingsVisible.value = true;
}

function handleExitImpersonation() {
  window.location.href = "/logout/impersonate";
}

function handleLogout() {
  Dialog.warning({
    title: t("core.sidebar.operations.logout.title"),
    description: t("core.sidebar.operations.logout.description"),
    onConfirm: async () => {
      window.location.href = "/logout";
    },
  });
}
</script>

<template>
  <div class="user-profile" :class="{ 'user-profile--collapsed': collapsed }">
    <VDropdown
      v-model:shown="dropdownOpen"
      :placement="collapsed ? 'right-end' : 'top-start'"
      :arrow="false"
      :distance="collapsed ? 16 : 8"
      popper-class="user-profile__dropdown"
    >
      <button
        v-tooltip="collapsedTooltip"
        type="button"
        class="user-profile__trigger"
        :class="{
          'user-profile__trigger--collapsed': collapsed,
          'user-profile__trigger--open': dropdownOpen,
        }"
        :aria-label="triggerAriaLabel"
      >
        <span class="user-profile__avatar">
          <VAvatar
            :key="currentUser?.user.spec.avatar || 'fallback'"
            :src="currentUser?.user.spec.avatar"
            :alt="displayName"
            size="xs"
            circle
          />
          <span
            v-if="currentUser?.impersonator"
            class="user-profile__impersonation-dot"
            aria-hidden="true"
          />
        </span>

        <template v-if="!collapsed">
          <span class="user-profile__info">
            <span class="user-profile__name" :title="displayName">
              {{ displayName }}
            </span>
            <span
              v-if="roleSummary"
              class="user-profile__subtitle"
              :title="roleSummary"
            >
              {{ roleSummary }}
            </span>
          </span>
          <RiExpandUpDownLine
            class="user-profile__chevron"
            aria-hidden="true"
          />
        </template>
      </button>

      <template #popper>
        <div class="user-profile__menu-header">
          <div class="user-profile__menu-identity">
            <VAvatar
              :key="currentUser?.user.spec.avatar || 'fallback'"
              :src="currentUser?.user.spec.avatar"
              :alt="displayName"
              size="md"
              circle
            />
            <div class="user-profile__menu-identity-meta">
              <div class="user-profile__menu-name" :title="displayName">
                {{ displayName }}
              </div>
              <div
                v-if="secondaryText"
                class="user-profile__menu-secondary"
                :title="secondaryText"
              >
                {{ secondaryText }}
              </div>
            </div>
          </div>
          <div v-if="roleLabels.length" class="user-profile__menu-roles">
            <VTag
              v-for="role in roleLabels"
              :key="role.name"
              size="sm"
              variant="soft"
            >
              <template #leftIcon>
                <IconShieldUser />
              </template>
              {{ role.label }}
            </VTag>
          </div>
        </div>

        <template v-if="platformAction">
          <VDropdownDivider />
          <VDropdownItem @click="handleNavigate(platformAction.href)">
            <template #prefix-icon>
              <component :is="platformAction.icon" />
            </template>
            {{ platformAction.label }}
            <template #suffix-icon>
              <RiExternalLinkLine
                class="user-profile__external-icon"
                aria-hidden="true"
              />
            </template>
          </VDropdownItem>
        </template>

        <template v-if="hasAppearanceGroup">
          <VDropdownDivider />
          <div
            v-if="showAppearanceSwitcher"
            class="user-profile__appearance-row"
          >
            <span class="user-profile__appearance-label">
              <component :is="appearanceIcon" aria-hidden="true" />
              <span>{{ t("core.sidebar.operations.appearance.tooltip") }}</span>
            </span>
            <div
              class="user-profile__appearance-group"
              role="radiogroup"
              :aria-label="t('core.sidebar.operations.appearance.tooltip')"
            >
              <button
                v-for="item in appearanceItems"
                :key="item.value"
                v-tooltip="item.label"
                type="button"
                role="radio"
                class="user-profile__appearance-option"
                :class="{
                  'user-profile__appearance-option--active':
                    themeStore.appearanceMode === item.value,
                }"
                :aria-checked="themeStore.appearanceMode === item.value"
                :aria-label="item.label"
                @click="themeStore.setAppearance(item.value)"
              >
                <component :is="item.icon" aria-hidden="true" />
              </button>
            </div>
          </div>
          <VDropdownItem
            v-if="showThemeSettings"
            @click="handleOpenThemeSettings"
          >
            <template #prefix-icon>
              <IconPalette />
            </template>
            {{ t("core.sidebar.operations.theme.settings") }}
          </VDropdownItem>
        </template>

        <VDropdownDivider />

        <VDropdownItem
          v-if="currentUser?.impersonator"
          class="user-profile__impersonation-item"
          @click="handleExitImpersonation"
        >
          <template #prefix-icon>
            <IconExchange />
          </template>
          {{ t("core.impersonation.operations.exit.tooltip") }}
        </VDropdownItem>

        <VDropdownItem type="danger" @click="handleLogout">
          <template #prefix-icon>
            <IconLogoutCircleRLine />
          </template>
          {{ t("core.sidebar.operations.logout.tooltip") }}
        </VDropdownItem>
      </template>
    </VDropdown>

    <ThemeSettingsModal v-model:visible="themeSettingsVisible" />
  </div>
</template>

<style>
@reference "../styles/tailwind.css";

.user-profile {
  width: 100%;
  min-width: 0;
}

.user-profile--collapsed {
  display: flex;
  justify-content: center;
}

.user-profile__trigger {
  display: flex;
  width: 100%;
  min-width: 0;
  min-height: 2.5rem;
  align-items: center;
  gap: 0.5rem;
  border: 0;
  border-radius: var(--ui-radius-lg);
  background-color: transparent;
  padding: 0.25rem 0.5rem;
  color: var(--ui-color-foreground);
  text-align: left;
  cursor: pointer;
  transition: background-color 150ms ease;

  &:hover,
  &.user-profile__trigger--open {
    background-color: var(--ui-color-surface-hover);
  }

  &:focus-visible {
    outline: 2px solid var(--ui-color-ring);
    outline-offset: -2px;
  }
}

.user-profile__trigger--collapsed {
  width: 2.5rem;
  height: 2.5rem;
  min-height: 2.5rem;
  justify-content: center;
  padding: 0;
  border-radius: var(--ui-radius-md);
}

.user-profile__avatar {
  position: relative;
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
}

.user-profile__impersonation-dot {
  position: absolute;
  right: -1px;
  bottom: -1px;
  width: 0.5625rem;
  height: 0.5625rem;
  border-radius: 9999px;
  background-color: var(--ui-color-warning);
  border: 2px solid var(--ui-color-surface);
}

.user-profile__info {
  display: flex;
  flex: 1;
  min-width: 0;
  flex-direction: column;
  gap: 0.0625rem;
}

.user-profile__name {
  overflow: hidden;
  color: var(--ui-color-foreground);
  font-size: 0.8125rem;
  font-weight: 500;
  line-height: 1.25;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-profile__subtitle {
  overflow: hidden;
  color: var(--ui-color-foreground-muted);
  font-size: 0.75rem;
  line-height: 1.2;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-profile__chevron {
  width: 0.875rem;
  height: 0.875rem;
  flex-shrink: 0;
  color: var(--ui-color-foreground-subtle);
}

.user-profile__dropdown .v-dropdown-content-inner {
  width: 15.5rem;
}

.user-profile__menu-header {
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
  padding: 0.375rem 0.5rem 0.5rem;
}

.user-profile__menu-identity {
  display: flex;
  align-items: center;
  gap: 0.625rem;
  min-width: 0;
}

.user-profile__menu-identity-meta {
  flex: 1;
  min-width: 0;
}

.user-profile__menu-name {
  overflow: hidden;
  color: var(--ui-color-foreground);
  font-size: 0.875rem;
  font-weight: 600;
  line-height: 1.3;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-profile__menu-secondary {
  overflow: hidden;
  color: var(--ui-color-foreground-muted);
  font-size: 0.75rem;
  line-height: 1.3;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-profile__menu-roles {
  display: flex;
  flex-wrap: wrap;
  gap: 0.25rem;
}

.user-profile__external-icon {
  width: 0.875rem;
  height: 0.875rem;
  color: var(--ui-color-foreground-subtle);
}

.user-profile__appearance-row {
  display: flex;
  min-height: var(--ui-control-height-md);
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
  padding-inline: var(--ui-control-padding-x-md) 0;
  color: var(--ui-color-foreground-secondary);
  font-size: var(--ui-control-font-size-md);
}

.user-profile__appearance-label {
  display: inline-flex;
  align-items: center;
  gap: 0.75rem;
  min-width: 0;
}

.user-profile__appearance-group {
  display: inline-flex;
  align-items: center;
  gap: 0.125rem;
  border: 1px solid var(--ui-color-border);
  border-radius: var(--ui-radius-md);
  background-color: var(--ui-color-surface-muted);
  padding: 0.125rem;
}

.user-profile__appearance-option {
  display: inline-flex;
  width: 1.625rem;
  height: 1.5rem;
  align-items: center;
  justify-content: center;
  border: 0;
  border-radius: var(--ui-radius-sm);
  background-color: transparent;
  color: var(--ui-color-foreground-muted);
  cursor: pointer;
  transition:
    background-color 120ms ease,
    color 120ms ease,
    box-shadow 120ms ease;

  &:hover {
    color: var(--ui-color-foreground);
  }

  &:focus-visible {
    outline: 2px solid var(--ui-color-ring);
    outline-offset: -1px;
  }
}

.user-profile__appearance-option--active {
  background-color: var(--ui-color-surface);
  color: var(--ui-color-foreground);
  box-shadow: var(--ui-shadow-xs);
}

.user-profile__impersonation-item {
  &.dropdown-item-wrapper--default {
    color: oklch(
      from var(--ui-color-warning)
        clamp(
          var(--ui-strong-lightness-min, 0),
          l,
          var(--ui-strong-lightness-max, 0.58)
        )
        c h
    );

    &:hover,
    &[data-highlighted] {
      background-color: color-mix(
        in oklab,
        var(--ui-color-warning) 12%,
        transparent
      );
      color: oklch(
        from var(--ui-color-warning)
          clamp(
            var(--ui-strong-lightness-min, 0),
            l,
            var(--ui-strong-lightness-max, 0.58)
          )
          c h
      );
    }
  }
}
</style>
