<script lang="ts" setup>
import { IconArrowUpLine } from "@halo-dev/components";
import { useEventListener } from "@vueuse/core";
import { ref } from "vue";

const visible = ref(false);

function onWindowScroll() {
  const isDown = window.scrollY > 300;
  visible.value = isDown;
}

function handleScrollToTop() {
  window.scrollTo({ top: 0, behavior: "smooth" });
}

useEventListener(window, "scroll", onWindowScroll);
</script>
<template>
  <button
    :aria-hidden="!visible"
    :aria-label="$t('core.common.buttons.back_to_top')"
    class="bg-primary hover:bg-primary/80 active:bg-primary fixed right-8 bottom-8 z-10 inline-flex size-10 items-center justify-center rounded-full transition-all hover:shadow active:scale-95"
    :class="{
      'opacity-100': visible,
      'opacity-0': !visible,
    }"
    :tabindex="visible ? undefined : -1"
    type="button"
    @click="handleScrollToTop"
  >
    <IconArrowUpLine
      aria-hidden="true"
      class="text-primary-foreground size-6"
    />
  </button>
</template>
