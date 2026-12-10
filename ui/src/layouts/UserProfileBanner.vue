<script lang="ts" setup>
import {
  IconArrowDownLine,
  IconShieldUser,
  VAvatar,
  VPopover,
  VTag,
} from "@halo-dev/components";
import { stores } from "@halo-dev/ui-shared";
import { storeToRefs } from "pinia";
import { nextTick, ref } from "vue";
import { rbacAnnotations } from "@/constants/annotations";
import UserProfileActions from "./UserProfileActions.vue";

defineProps<{
  platform?: "console" | "uc";
  collapsed?: boolean;
}>();

const { currentUser } = storeToRefs(stores.currentUser());

const profilePopoverContent = ref<HTMLElement>();

function handleProfilePopoverOpenAutoFocus(event: Event) {
  event.preventDefault();
  nextTick(() => {
    profilePopoverContent.value?.focus();
  });
}
</script>

<template>
  <div class="user-profile" :class="{ 'user-profile--collapsed': collapsed }">
    <template v-if="!collapsed">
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
                      role.metadata.annotations?.[
                        rbacAnnotations.DISPLAY_NAME
                      ] || role.metadata.name
                    }}
                  </VTag>
                </div>
              </div>
            </template>
          </VPopover>
        </div>
      </div>

      <UserProfileActions :platform="platform" />
    </template>

    <VPopover
      v-else
      :arrow="false"
      :close-on-focus-outside="false"
      :offset="8"
      content-class="user-profile__popover !p-0"
      placement="right-end"
      @open-auto-focus="handleProfilePopoverOpenAutoFocus"
    >
      <button
        type="button"
        class="user-profile__avatar-trigger"
        :aria-label="
          currentUser?.user.spec.displayName ||
          $t('core.sidebar.operations.profile.tooltip')
        "
      >
        <VAvatar
          :src="currentUser?.user.spec.avatar"
          :alt="currentUser?.user.spec.displayName"
          size="sm"
          circle
        />
      </button>
      <template #content>
        <div
          ref="profilePopoverContent"
          class="user-profile__popover-content"
          tabindex="-1"
        >
          <div
            class="user-profile__popover-name"
            :title="currentUser?.user.spec.displayName"
          >
            {{ currentUser?.user.spec.displayName }}
          </div>
          <div
            v-if="currentUser?.roles.length"
            class="user-profile__popover-roles"
          >
            <VTag
              v-for="role in currentUser.roles"
              :key="role.metadata.name"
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
          <UserProfileActions
            :platform="platform"
            class="user-profile__popover-actions"
          />
        </div>
      </template>
    </VPopover>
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
}

.user-profile--collapsed {
  height: 3rem;
  align-items: center;
  justify-content: center;
  padding: 0 0 0.5rem;

  .user-profile__avatar-trigger {
    width: 2.5rem;
  }
}

.user-profile__avatar-trigger {
  display: flex;
  width: 100%;
  height: 100%;
  cursor: pointer;
  align-items: center;
  justify-content: center;
  border: 0;
  border-radius: var(--ui-radius-md);
  background-color: transparent;
  transition: background-color 150ms ease;

  &:hover {
    background-color: var(--ui-color-surface-muted);
  }

  &:focus-visible {
    outline: 2px solid var(--ui-color-ring);
    outline-offset: -2px;
  }
}

.user-profile__popover {
  width: 16rem;
}

.user-profile__popover-content {
  padding: 0.75rem;

  &:focus {
    outline: none;
  }
}

.user-profile__popover-name {
  overflow: hidden;
  color: var(--ui-color-foreground);
  font-size: 0.875rem;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-profile__popover-roles {
  display: flex;
  flex-wrap: wrap;
  gap: 0.375rem;
  margin-top: 0.5rem;
}

.user-profile__popover-actions {
  margin-top: 0.75rem;
  border-top: 1px solid var(--ui-color-border);
  padding-top: 0.75rem;
}
</style>
