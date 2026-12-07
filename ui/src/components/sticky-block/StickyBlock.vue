<script setup lang="ts">
import { useEventListener, useResizeObserver } from "@vueuse/core";
import { computed, onMounted, ref, shallowRef } from "vue";

const props = withDefaults(
  defineProps<{
    position?: "top" | "bottom";
  }>(),
  {
    position: "top",
  }
);

const stickyBlock = ref<HTMLElement | null>(null);
const resizeTarget = computed(() => stickyBlock.value?.parentElement);
const isSticky = shallowRef(false);

function computeSticky() {
  if (!stickyBlock.value) return;
  const rect = stickyBlock.value?.getBoundingClientRect();

  if (props.position === "top") {
    isSticky.value = rect.top <= 0;
  } else {
    isSticky.value = rect.bottom >= window.innerHeight;
  }
}

onMounted(() => {
  computeSticky();
});

useEventListener("scroll", computeSticky);
useEventListener("resize", computeSticky);
useResizeObserver(resizeTarget, computeSticky);
</script>

<template>
  <div
    ref="stickyBlock"
    :data-position="position"
    :class="{ 'sticky-element': true, 'sticky-shadow': isSticky }"
  >
    <slot />
  </div>
</template>

<style>
.sticky-element {
  position: sticky;
  bottom: 0;
}

/* Keep the focus ring of a control directly above the bar from being covered. */
.sticky-element[data-position="bottom"] {
  margin-top: 0.375rem;
}

.sticky-shadow {
  box-shadow: 0px -5px 10px -5px rgba(0, 0, 0, 0.1);
}
</style>
