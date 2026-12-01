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
    class="bg-primary hover:bg-primary/80 active:bg-primary fixed right-8 bottom-8 z-10 inline-flex size-10 items-center justify-center rounded-full transition-all hover:shadow active:scale-95"
    :class="{
      'opacity-100': visible,
      'opacity-0': !visible,
    }"
    @click="handleScrollToTop"
  >
    <IconArrowUpLine class="text-primary-foreground size-6" />
  </button>
</template>
