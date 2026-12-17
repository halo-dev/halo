<script lang="ts" setup>
import {
  IconMore,
  IconSearch,
  VDrawer,
  VMenu,
  VMenuItem,
} from "@halo-dev/components";
import type { MenuGroupType, MenuItemType } from "@halo-dev/ui-shared";
import { ref } from "vue";
import { RouterLink, useRoute } from "vue-router";
import RiArrowLeftLine from "~icons/ri/arrow-left-line";
import { RoutesMenu } from "@/components/menu/RoutesMenu";
import UserProfileBanner from "./UserProfileBanner.vue";

defineProps<{
  platform?: "console" | "uc";
  menus: MenuGroupType[];
  minimenus: MenuItemType[];
  searchable?: boolean;
}>();

const emit = defineEmits<{
  (event: "search"): void;
}>();

const route = useRoute();

const moreMenuVisible = ref(false);
const moreMenuTrigger = ref<HTMLElement | null>(null);
const searchAfterClose = ref(false);

function handleSelectHome() {
  window.open("/", "_blank");
}

function openMoreMenu() {
  searchAfterClose.value = false;
  moreMenuVisible.value = true;
}

function handleSelectSearch() {
  searchAfterClose.value = true;
  moreMenuVisible.value = false;
}

function handleAfterClose() {
  if (!searchAfterClose.value) {
    return;
  }

  searchAfterClose.value = false;
  moreMenuTrigger.value?.focus();
  emit("search");
}
</script>
<template>
  <div v-if="minimenus" class="mobile-nav mobile-nav--fixed">
    <RouterLink
      v-for="(menu, index) in minimenus"
      :key="index"
      :class="{ 'mobile-nav__item--active': route.path === menu.path }"
      :to="menu.path"
      :aria-label="$t(menu.name, menu.name)"
      class="mobile-nav__item"
    >
      <div class="mobile-nav__button">
        <div class="mobile-nav__icon-container">
          <div class="mobile-nav__icon">
            <Component :is="menu?.icon" />
          </div>
        </div>
      </div>
    </RouterLink>

    <div
      ref="moreMenuTrigger"
      :aria-label="$t('core.common.buttons.more')"
      class="mobile-nav__item"
      role="button"
      tabindex="0"
      @click="openMoreMenu"
      @keydown.enter.prevent="openMoreMenu"
      @keydown.space.prevent="openMoreMenu"
    >
      <div class="mobile-nav__button">
        <div class="mobile-nav__icon-container">
          <div class="mobile-nav__icon">
            <IconMore />
          </div>
        </div>
      </div>
    </div>

    <VDrawer
      v-model:visible="moreMenuVisible"
      class="mobile-menu-drawer"
      :aria-label="$t('core.sidebar.mobile_menu.title')"
      placement="bottom"
      size="75dvh"
      show-handle
      :show-close="false"
      @after-close="handleAfterClose"
    >
      <VMenu
        v-if="searchable"
        :aria-label="$t('core.sidebar.search.placeholder')"
      >
        <VMenuItem
          id="global-search"
          :title="$t('core.sidebar.search.placeholder')"
          @select="handleSelectSearch"
        >
          <template #icon>
            <IconSearch />
          </template>
        </VMenuItem>
      </VMenu>
      <VMenu aria-label="Home">
        <VMenuItem
          id="home"
          :title="$t('core.sidebar.menu.items.home')"
          @select="handleSelectHome"
        >
          <template #icon>
            <RiArrowLeftLine />
          </template>
        </VMenuItem>
      </VMenu>
      <hr class="mobile-menu-divider" />
      <RoutesMenu
        aria-label="Main menu"
        :menus="menus"
        @select="moreMenuVisible = false"
      />
      <template #footer>
        <UserProfileBanner :platform="platform" />
      </template>
    </VDrawer>
  </div>
</template>

<style>
@reference "../styles/tailwind.css";

.mobile-nav {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  display: grid;
  grid-template-columns: repeat(6, 1fr);
  gap: 0.125rem;
  border-top: 1px solid var(--ui-color-border);
  background-color: var(--ui-color-surface);
  margin-top: env(safe-area-inset-top);
  padding: 0.125rem 0.25rem calc(0.125rem + env(safe-area-inset-bottom));

  @media (min-width: theme("screens.md")) {
    display: none;
  }

  .mobile-nav__item {
    border-radius: var(--ui-radius-md);

    &:focus-visible {
      outline: 2px solid var(--ui-color-ring);
      outline-offset: -2px;
    }
  }

  .mobile-nav__item--active {
    background-color: color-mix(
      in oklab,
      var(--ui-color-primary) 12%,
      transparent
    );
    border-radius: var(--ui-radius-md);

    .mobile-nav__button {
      color: oklch(
        from var(--ui-color-primary)
          clamp(
            var(--ui-strong-lightness-min, 0),
            l,
            var(--ui-strong-lightness-max, 0.58)
          )
          c h
      );
    }
  }

  .mobile-nav__button {
    display: flex;
    width: 100%;
    cursor: pointer;
    align-items: center;
    justify-content: center;
    padding: 0.25rem;
    color: var(--ui-color-foreground-muted);
  }

  .mobile-nav__icon-container {
    display: flex;
    height: 2.25rem;
    width: 2.25rem;
    flex-direction: column;
    align-items: center;
    justify-content: center;
  }

  .mobile-nav__icon {
    font-size: 1rem;
  }
}

.mobile-menu-drawer {
  border-top-left-radius: var(--ui-radius-xl);
  border-top-right-radius: var(--ui-radius-xl);

  .drawer-body-content {
    padding: 0;

    > [role="navigation"] {
      padding-block: 0;
    }
  }

  .mobile-menu-divider {
    margin: 0.5rem 0.75rem;
    border: 0;
    border-top: 1px solid var(--ui-color-border);
  }

  .drawer-footer {
    border-top: 1px solid var(--ui-color-border);
    padding: 0.5rem 0.5rem calc(0.5rem + env(safe-area-inset-bottom));
  }
}
</style>
