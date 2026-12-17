<script lang="ts" setup>
import { coreMenuGroups } from "@console/router/constant";
import {
  IconSearch,
  VScrollArea,
  VTooltipComponent,
} from "@halo-dev/components";
import { useEventListener } from "@vueuse/core";
import { defineStore } from "pinia";
import {
  defineAsyncComponent,
  nextTick,
  onMounted,
  ref,
  useTemplateRef,
  watch,
} from "vue";
import { RouterView, useRoute } from "vue-router";
import IconLogo from "~icons/core/logo?width=5rem&height=2rem";
import RiSidebarFoldLine from "~icons/ri/sidebar-fold-line";
import RiSidebarUnfoldLine from "~icons/ri/sidebar-unfold-line";
import LogoMark from "@/assets/logo-64x64.png?inline";
import MenuLoading from "@/components/menu/MenuLoading.vue";
import { RoutesMenu } from "@/components/menu/RoutesMenu";
import { useRouteMenuGenerator } from "@/composables/use-route-menu-generator";
import { useSidebarCollapse } from "@/composables/use-sidebar-collapse";
import MobileMenu from "@/layouts/MobileMenu.vue";
import UserProfileBanner from "@/layouts/UserProfileBanner.vue";
import { isMac } from "@/utils/device";

const route = useRoute();

const { isCollapsed, toggleSidebar } = useSidebarCollapse();

const collapseButton = ref<HTMLElement>();

async function handleToggleSidebar() {
  toggleSidebar();
  await nextTick();
  await new Promise<void>((resolve) => requestAnimationFrame(() => resolve()));

  const button = collapseButton.value?.isConnected
    ? collapseButton.value
    : document.querySelector<HTMLElement>(".sidebar__collapse-button");

  button?.focus();
}

// Command palette
const commandPaletteVisible = ref(false);

const ConsoleCommandPalette = defineAsyncComponent(
  () => import("@console/components/command-palette/ConsoleCommandPalette.vue")
);

useEventListener(document, "keydown", (e: KeyboardEvent) => {
  const { key, ctrlKey, metaKey } = e;
  if (e.repeat) {
    return;
  }
  if (key === "k" && ((ctrlKey && !isMac) || metaKey)) {
    commandPaletteVisible.value = !commandPaletteVisible.value;
    e.preventDefault();
  }
});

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
  <div class="layout" :class="{ 'layout--collapsed': isCollapsed }">
    <aside id="console-sidebar" class="sidebar">
      <div class="sidebar__logo-container">
        <a
          href="/"
          target="_blank"
          class="sidebar__logo-link"
          :aria-label="$t('core.sidebar.operations.visit_homepage.title')"
          :title="$t('core.sidebar.operations.visit_homepage.title')"
        >
          <img
            v-if="isCollapsed"
            :src="LogoMark"
            alt="Halo"
            class="sidebar__logo-mark"
          />
          <IconLogo v-else class="sidebar__logo" />
        </a>
      </div>
      <VScrollArea
        ref="navbarScroller"
        class="sidebar__content"
        @scroll="handleNavbarScroll"
      >
        <div class="sidebar__search-wrapper">
          <button
            v-if="!isCollapsed"
            type="button"
            class="sidebar__search"
            :aria-label="$t('core.sidebar.search.placeholder')"
            :aria-expanded="commandPaletteVisible"
            aria-haspopup="dialog"
            @click="commandPaletteVisible = true"
          >
            <span class="sidebar__search-icon">
              <IconSearch />
            </span>
            <span class="sidebar__search-text">
              {{ $t("core.sidebar.search.placeholder") }}
            </span>
            <div class="sidebar__search-shortcut">
              {{ `${isMac ? "⌘" : "Ctrl"}+K` }}
            </div>
          </button>
          <VTooltipComponent v-else placement="right" :distance="12">
            <button
              type="button"
              class="sidebar__search sidebar__search--collapsed"
              :aria-label="$t('core.sidebar.search.placeholder')"
              :aria-expanded="commandPaletteVisible"
              aria-haspopup="dialog"
              @click="commandPaletteVisible = true"
            >
              <span class="sidebar__search-icon">
                <IconSearch />
              </span>
            </button>
            <template #popper>
              {{ $t("core.sidebar.search.placeholder") }}
            </template>
          </VTooltipComponent>
        </div>
        <MenuLoading v-if="isLoading" :collapsed="isCollapsed" />
        <RoutesMenu
          v-else
          :menus="data?.menus || []"
          :collapsed="isCollapsed"
        />
      </VScrollArea>
      <div
        class="sidebar__footer"
        :class="{ 'sidebar__footer--collapsed': isCollapsed }"
      >
        <div class="sidebar__profile">
          <UserProfileBanner platform="console" :collapsed="isCollapsed" />
        </div>
        <div class="sidebar__collapse">
          <VTooltipComponent
            :placement="isCollapsed ? 'right' : 'top'"
            :distance="8"
          >
            <button
              ref="collapseButton"
              type="button"
              class="sidebar__collapse-button"
              :class="{ 'sidebar__collapse-button--collapsed': isCollapsed }"
              :aria-label="
                $t(
                  isCollapsed
                    ? 'core.sidebar.operations.expand.tooltip'
                    : 'core.sidebar.operations.collapse.tooltip'
                )
              "
              :aria-expanded="!isCollapsed"
              aria-controls="console-sidebar"
              @click="handleToggleSidebar"
            >
              <RiSidebarUnfoldLine v-if="isCollapsed" />
              <RiSidebarFoldLine v-else />
            </button>
            <template #popper>
              {{
                $t(
                  isCollapsed
                    ? "core.sidebar.operations.expand.tooltip"
                    : "core.sidebar.operations.collapse.tooltip"
                )
              }}
            </template>
          </VTooltipComponent>
        </div>
      </div>
    </aside>

    <main class="main-content">
      <slot v-if="$slots.default" />
      <RouterView v-else />
      <footer v-if="!route.meta.hideFooter" class="main-content__footer">
        <span class="main-content__footer-text">Powered by </span>
        <RouterLink to="/overview" class="main-content__footer-link">
          Halo
        </RouterLink>
      </footer>
    </main>
    <MobileMenu
      :menus="data?.menus || []"
      :minimenus="data?.minimenus || []"
      platform="console"
      searchable
      @search="commandPaletteVisible = true"
    />
  </div>
  <ConsoleCommandPalette
    v-if="commandPaletteVisible"
    @close="commandPaletteVisible = false"
  />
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

:root:has(.layout--collapsed) {
  @media (min-width: theme("screens.md")) {
    --ui-action-bar-offset-left: 4rem;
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

.layout--collapsed {
  --sidebar-width: 4rem;
}

.sidebar {
  position: fixed;
  z-index: 1;
  width: var(--sidebar-width);
  height: 100%;
  background-color: var(--ui-color-surface);
  box-shadow: var(--ui-shadow-sm);
  overflow-y: auto;
  overflow-x: hidden;
  display: none;
  flex-direction: column;
  transition: width 200ms ease;

  @media (min-width: theme("screens.md")) {
    display: flex;
  }

  .sidebar__logo-container {
    display: flex;
    justify-content: center;
    padding-top: 1.25rem;
    padding-bottom: 1.25rem;
  }

  .sidebar__logo-link {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    border-radius: var(--ui-radius-md);

    &:focus-visible {
      outline: 2px solid var(--ui-color-ring);
      outline-offset: 2px;
    }
  }

  .sidebar__logo {
    cursor: pointer;
    user-select: none;
    transition: all;

    &:hover {
      filter: brightness(1.25);
    }
  }

  .sidebar__logo-mark {
    display: block;
    width: 2rem;
    height: 2rem;
    border-radius: var(--ui-radius-md);
  }

  .sidebar__content {
    flex: 1;
    min-height: 0;
  }

  .sidebar__search-wrapper {
    padding-top: 0.375rem;
    padding-left: 0.75rem;
    padding-right: 0.75rem;
  }

  .sidebar__search {
    display: flex;
    width: 100%;
    height: var(--ui-control-height-md);
    cursor: pointer;
    align-items: center;
    border: 0;
    border-radius: var(--ui-radius);
    background-color: var(--ui-color-surface-muted);
    padding-inline: var(--ui-control-padding-x-md);
    color: var(--ui-color-foreground-subtle);
    text-align: left;
    transition: all;

    &:hover {
      color: var(--ui-color-foreground);
    }

    &:focus-visible {
      outline: 2px solid var(--ui-color-ring);
      outline-offset: 2px;
    }
  }

  .sidebar__search-icon {
    margin-right: 0.5rem;
    font-size: var(--ui-control-font-size-md);
  }

  .sidebar__search-text {
    flex: 1;
    user-select: none;
    font-size: var(--ui-control-font-size-md);
    font-weight: normal;
  }

  .sidebar__search-shortcut {
    font-size: 0.75rem;
  }

  .sidebar__search--collapsed {
    justify-content: center;
    padding-inline: 0;

    .sidebar__search-icon {
      margin-right: 0;
    }
  }

  .sidebar__footer {
    flex: none;
    display: flex;
    align-items: center;
    gap: 0.25rem;
    border-top: 1px solid
      color-mix(in oklab, var(--ui-color-border) 50%, var(--ui-color-surface));
    background-color: var(--ui-color-surface);
    padding: 0.375rem 0.5rem;
  }

  .sidebar__footer--collapsed {
    flex-direction: column-reverse;
    gap: 0.375rem;
    padding: 0.5rem 0;

    .sidebar__profile {
      width: 100%;
    }

    .sidebar__collapse {
      padding-left: 0;

      &::before {
        display: none;
      }
    }
  }

  .sidebar__profile {
    flex: 1;
    min-width: 0;
  }

  .sidebar__collapse {
    position: relative;
    display: flex;
    flex: none;
    align-items: center;
    justify-content: center;
    padding-left: 0.3125rem;

    &::before {
      content: "";
      position: absolute;
      left: 0;
      width: 1px;
      height: 1.375rem;
      background-color: color-mix(
        in oklab,
        var(--ui-color-border) 50%,
        var(--ui-color-surface)
      );
    }
  }

  .sidebar__collapse-button {
    display: inline-flex;
    width: 1.875rem;
    height: 1.875rem;
    cursor: pointer;
    align-items: center;
    justify-content: center;
    border: 0;
    border-radius: var(--ui-radius-md);
    background-color: transparent;
    color: var(--ui-color-foreground-subtle);
    font-size: 1rem;
    transition:
      background-color 150ms ease,
      color 150ms ease;

    &:hover {
      background-color: var(--ui-color-surface-hover);
      color: var(--ui-color-foreground);
    }

    &:focus-visible {
      outline: 2px solid var(--ui-color-ring);
      outline-offset: -2px;
    }
  }

  .sidebar__collapse-button--collapsed {
    width: 2.5rem;
    height: 2rem;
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
    transition:
      width 200ms ease,
      margin-left 200ms ease;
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
    border-radius: var(--ui-radius-xs);

    &:hover {
      color: var(--ui-color-foreground-secondary);
    }
  }
}

@media (prefers-reduced-motion: reduce) {
  .sidebar,
  .main-content {
    transition: none;
  }
}
</style>
