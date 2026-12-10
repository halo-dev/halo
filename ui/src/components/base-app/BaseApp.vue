<script lang="ts" setup>
import type { FormKitConfig } from "@formkit/core";
import { stores } from "@halo-dev/ui-shared";
import { useFavicon } from "@vueuse/core";
import { storeToRefs } from "pinia";
import { ConfigProvider } from "reka-ui";
import { computed, inject } from "vue";
import { RouterView } from "vue-router";
import SudoConfirmModal from "@/components/sudo/SudoConfirmModal.vue";
import { useAppTitle } from "@/composables/use-title";
import { i18n } from "@/locales";
import {
  hasStableScrollbarGutter,
  setupScrollbarStyles,
} from "@/utils/scrollbar";

useAppTitle();

const { globalInfo } = storeToRefs(stores.globalInfo());

// Favicon
const defaultFavicon = "/ui-assets/favicon.ico";
const favicon = computed(() => {
  return globalInfo.value?.favicon || defaultFavicon;
});

useFavicon(favicon);

setupScrollbarStyles();

const scrollBody = !hasStableScrollbarGutter();

// setup formkit locale
// see https://formkit.com/essentials/internationalization
const formkitLocales = {
  en: "en",
  zh: "zh",
  "en-US": "en",
  "zh-CN": "zh",
};
const formkitConfig = inject(Symbol.for("FormKitConfig")) as FormKitConfig;
formkitConfig.locale = formkitLocales[i18n.global.locale.value] || "zh";

// Fix 100vh issue in ios devices
function setViewportProperty(doc: HTMLElement) {
  let prevClientHeight: number;
  const customVar = "--vh";

  function handleResize() {
    const clientHeight = doc.clientHeight;
    if (clientHeight === prevClientHeight) return;
    requestAnimationFrame(function updateViewportHeight() {
      doc.style.setProperty(customVar, clientHeight * 0.01 + "px");
      prevClientHeight = clientHeight;
    });
  }

  handleResize();
  return handleResize;
}

window.addEventListener(
  "resize",
  setViewportProperty(document.documentElement)
);
</script>

<template>
  <ConfigProvider :scroll-body="scrollBody">
    <RouterView />
    <SudoConfirmModal />
  </ConfigProvider>
</template>

<style>
html {
  background-color: var(--ui-color-background);
  color: var(--ui-color-foreground);
}

body {
  background-color: var(--ui-color-background);
  color: var(--ui-color-foreground);
}

html,
body,
#app {
  min-height: 100vh;
}

*,
*::before,
*::after {
  box-sizing: border-box;
}

.v-popper__popper {
  outline: none;
}

.v-popper--theme-tooltip {
  pointer-events: none;
}

/*
 * Styling a native scrollbar disables overlay scrollbars in Chromium. Only
 * apply the Halo scrollbar look when the platform already reserves a classic
 * gutter, so macOS and other overlay implementations keep their auto-hide
 * behavior.
 */
:where(
  html.has-classic-scrollbars,
  html.has-classic-scrollbars *
)::-webkit-scrollbar {
  width: var(--ui-scrollbar-size, 10px);
  height: var(--ui-scrollbar-size, 10px);
}

html.has-classic-scrollbars {
  scrollbar-gutter: stable;
}

:where(
  html.has-classic-scrollbars,
  html.has-classic-scrollbars *
)::-webkit-scrollbar-track {
  background-color: transparent;
}

:where(
  html.has-classic-scrollbars,
  html.has-classic-scrollbars *
)::-webkit-scrollbar-thumb {
  border: 2px solid transparent;
  border-radius: 9999px;
  background-color: var(--ui-scrollbar-thumb);
  background-clip: content-box;
}

:where(
    html.has-classic-scrollbars,
    html.has-classic-scrollbars *
  )::-webkit-scrollbar-thumb:hover {
  background-color: var(--ui-scrollbar-thumb-hover);
}

@supports not selector(::-webkit-scrollbar) {
  html.has-classic-scrollbars {
    scrollbar-width: thin;
    scrollbar-color: var(--ui-scrollbar-thumb) transparent;
  }
}
</style>
