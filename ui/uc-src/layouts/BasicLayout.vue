<script lang="ts" setup>
import { VScrollArea } from "@halo-dev/components";
import { coreMenuGroups } from "@uc/router/constant";
import { defineStore } from "pinia";
import { nextTick, onMounted, useTemplateRef, watch } from "vue";
import { RouterView, useRoute } from "vue-router";
import IconLogo from "~icons/core/logo?width=5rem&height=2rem";
import ImpersonationBanner from "@/components/impersonation/ImpersonationBanner.vue";
import MenuLoading from "@/components/menu/MenuLoading.vue";
import { RoutesMenu } from "@/components/menu/RoutesMenu";
import { useRouteMenuGenerator } from "@/composables/use-route-menu-generator";
import MobileMenu from "@/layouts/MobileMenu.vue";
import UserProfileBanner from "@/layouts/UserProfileBanner.vue";

const route = useRoute();

const { data, isLoading } = useRouteMenuGenerator(coreMenuGroups);

// aside scroll
interface ScrollAreaInstance {
  viewport?: HTMLElement;
}

const navbarScroller = useTemplateRef<ScrollAreaInstance>("navbarScroller");

const useNavbarScrollStore = defineStore("navbar", {
  state: () => ({
    y: 0,
  }),
});

const navbarScrollStore = useNavbarScrollStore();

function handleNavbarScroll(event: Event) {
  navbarScrollStore.y = (event.target as HTMLElement).scrollTop;
}

// Restore the offset after the menu is re-rendered, which matches the
// "updated" hook of the previous OverlayScrollbars setup.
async function restoreNavbarScroll() {
  const y = navbarScrollStore.y;
  await nextTick();
  const viewport = navbarScroller.value?.viewport;
  if (viewport) {
    viewport.scrollTop = y;
  }
}

onMounted(restoreNavbarScroll);
watch(() => [isLoading.value, data.value], restoreNavbarScroll, {
  flush: "post",
});
</script>

<template>
  <div class="layout">
    <aside class="sidebar">
      <div class="sidebar__logo-container">
        <a
          href="/"
          target="_blank"
          :title="$t('core.sidebar.operations.visit_homepage.title')"
        >
          <IconLogo class="sidebar__logo" />
        </a>
      </div>
      <VScrollArea
        ref="navbarScroller"
        class="sidebar__content"
        @scroll="handleNavbarScroll"
      >
        <MenuLoading v-if="isLoading" />
        <RoutesMenu :menus="data?.menus || []" />
      </VScrollArea>
      <div class="sidebar__profile">
        <UserProfileBanner platform="uc" />
      </div>
    </aside>

    <main class="main-content">
      <ImpersonationBanner />
      <slot v-if="$slots.default" />
      <RouterView v-else />
      <footer v-if="!route.meta.hideFooter" class="main-content__footer">
        <span class="main-content__footer-text">Powered by </span>
        <a
          href="https://www.halo.run"
          target="_blank"
          class="main-content__footer-link"
        >
          Halo
        </a>
      </footer>
    </main>
    <MobileMenu
      :menus="data?.menus || []"
      :minimenus="data?.minimenus || []"
      platform="uc"
    />
  </div>
</template>

<style>
@reference "../../src/styles/tailwind.css";

.layout {
  --sidebar-width: 15rem;

  display: flex;
  min-height: 100vh;
}

:root:has(.layout) {
  @media (min-width: theme("screens.md")) {
    --ui-action-bar-offset-left: 15rem;
  }
}

body:has(> .action-bar:not(.action-bar--contained)) {
  .main-content .v-page:not(.v-page--fill) > .v-page__content {
    padding-bottom: 7.5rem;

    @media (min-width: theme("screens.md")) {
      padding-bottom: 3rem;
    }
  }

  .main-content > .main-content__footer {
    opacity: 0;
    pointer-events: none;
  }
}

.sidebar {
  position: fixed;
  z-index: 1;
  width: var(--sidebar-width);
  height: 100%;
  background-color: var(--ui-color-surface);
  box-shadow: var(--ui-shadow-sm);
  overflow-y: auto;
  display: none;
  flex-direction: column;

  @media (min-width: theme("screens.md")) {
    display: flex;
  }

  .sidebar__logo-container {
    display: flex;
    justify-content: center;
    padding-top: 1.25rem;
    padding-bottom: 1.25rem;
  }

  .sidebar__logo {
    cursor: pointer;
    user-select: none;
    transition: all;

    &:hover {
      filter: brightness(1.25);
    }
  }

  .sidebar__content {
    flex: 1;
    min-height: 0;
  }

  .sidebar__profile {
    flex: none;
  }
}

.main-content {
  width: 100%;
  padding-bottom: 3.5rem;
  margin-bottom: env(safe-area-inset-bottom);
  display: flex;
  flex: auto;
  flex-direction: column;

  @media (min-width: theme("screens.md")) {
    width: calc(100% - var(--sidebar-width));
    margin-left: var(--sidebar-width);
    padding-bottom: 0;
  }

  &:has(> .v-page--fill) {
    height: 100vh;
    height: calc(100dvh - env(safe-area-inset-bottom));
    min-height: 0;
    overflow: hidden;
  }

  .main-content__footer {
    margin-top: auto;
    padding: 1rem;
    text-align: center;
    font-size: 0.875rem;
    transition: opacity 150ms ease;

    @media (prefers-reduced-motion: reduce) {
      transition: none;
    }
  }

  .main-content__footer-text {
    color: var(--ui-color-foreground-secondary);
  }

  .main-content__footer-link {
    &:hover {
      color: var(--ui-color-foreground-secondary);
    }
  }
}
</style>
