<script lang="ts" setup>
import {
  IconMore,
  IconSearch,
  VMenu,
  VMenuItem,
  VScrollArea,
} from "@halo-dev/components";
import type { MenuGroupType, MenuItemType } from "@halo-dev/ui-shared";
import type { OverlayScrollbars } from "overlayscrollbars";
import { inject, nextTick, ref, watch } from "vue";
import { useRoute } from "vue-router";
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

const bodyScrollInstance =
  inject<() => OverlayScrollbars | null>("bodyScrollInstance");

watch(
  () => moreMenuVisible.value,
  (value) => {
    // Lock body scroll when the drawer is open
    bodyScrollInstance?.()?.options({
      overflow: {
        x: value ? "hidden" : "scroll",
        y: value ? "hidden" : "scroll",
      },
    });
  }
);

function handleSelectHome() {
  window.open("/", "_blank");
}

function openMoreMenu() {
  moreMenuVisible.value = true;
}

async function handleSelectSearch() {
  moreMenuVisible.value = false;
  await nextTick();
  moreMenuTrigger.value?.focus();
  emit("search");
}
</script>
<template>
  <div v-if="minimenus" class="mobile-nav mobile-nav--fixed">
    <div
      v-for="(menu, index) in minimenus"
      :key="index"
      :class="{ 'mobile-nav__item--active': route.path === menu?.path }"
      class="mobile-nav__item"
      @click="$router.push(menu?.path)"
    >
      <div class="mobile-nav__button">
        <div class="mobile-nav__icon-container">
          <div class="mobile-nav__icon">
            <Component :is="menu?.icon" />
          </div>
        </div>
      </div>
    </div>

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

    <Teleport to="body">
      <div v-if="moreMenuVisible" class="drawer drawer--visible">
        <transition
          enter-active-class="ease-out duration-400"
          enter-from-class="opacity-0"
          enter-to-class="opacity-100"
          leave-active-class="ease-in duration-200"
          leave-from-class="opacity-100"
          leave-to-class="opacity-0"
          appear
        >
          <div class="drawer__overlay" @click="moreMenuVisible = false"></div>
        </transition>
        <transition
          enter-active-class="transform transition ease-out duration-500"
          enter-from-class="translate-y-full scale-95"
          enter-to-class="translate-y-0 scale-100"
          leave-active-class="transform transition ease-in duration-300"
          leave-from-class="translate-y-0 scale-100"
          leave-to-class="translate-y-full scale-95"
          appear
        >
          <div class="drawer__content">
            <VScrollArea class="drawer__body">
              <VMenu
                v-if="searchable"
                :aria-label="$t('core.sidebar.search.placeholder')"
                class="!pb-1"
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
              <VMenu aria-label="Home" class="!pb-1">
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
              <RoutesMenu
                aria-label="Main menu"
                :menus="menus"
                @select="moreMenuVisible = false"
              />
            </VScrollArea>
            <div class="drawer__footer">
              <UserProfileBanner :platform="platform" />
            </div>
          </div>
        </transition>
      </div>
    </Teleport>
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
  border-top: 2px solid theme("colors.inverse");
  background-color: theme("colors.inverse");
  box-shadow: theme("boxShadow.lg");
  margin-top: env(safe-area-inset-top);
  padding-bottom: env(safe-area-inset-bottom);

  @media (min-width: theme("screens.md")) {
    display: none;
  }

  .mobile-nav__item--active {
    background-color: theme("colors.primary");

    .mobile-nav__button {
      color: theme("colors.primary-foreground");
    }
  }

  .mobile-nav__button {
    display: flex;
    width: 100%;
    cursor: pointer;
    align-items: center;
    justify-content: center;
    padding: 0.25rem;
    color: theme("colors.foreground-inverse");
  }

  .mobile-nav__icon-container {
    display: flex;
    height: 2.5rem;
    width: 2.5rem;
    flex-direction: column;
    align-items: center;
    justify-content: center;
  }

  .mobile-nav__icon {
    font-size: 1rem;
  }
}

.drawer {
  position: fixed;
  left: 0;
  top: 0;
  z-index: 999;
  display: flex;
  height: 100%;
  width: 100%;
  flex-direction: row;
  align-items: flex-end;
  justify-content: center;

  .drawer__overlay {
    position: absolute;
    left: 0;
    top: 0;
    height: 100%;
    width: 100%;
    flex: none;
    background-color: theme("colors.overlay");
    transition: opacity;
  }

  .drawer__content {
    position: relative;
    display: flex;
    height: 75%;
    width: 100vw;
    flex-direction: column;
    align-items: stretch;
    border-top-left-radius: theme("borderRadius.xl");
    border-top-right-radius: theme("borderRadius.xl");
    background-color: theme("colors.surface");
    box-shadow: theme("boxShadow.xl");
  }

  .drawer__body {
    @apply flex min-h-0 flex-col overflow-hidden;
    flex: 1 1 auto;

    > .v-scroll-area__viewport {
      flex: 1 1 auto;
      min-height: 0;
    }
  }

  .drawer__footer {
    width: 100%;
    flex: none;
  }
}
</style>
