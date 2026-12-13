<script lang="ts" setup>
import { VCard } from "@halo-dev/components";
import { useEventListener } from "@vueuse/core";
import {
  onMounted,
  ref,
  watch,
  type Component,
  type ComponentPublicInstance,
} from "vue";

const props = withDefaults(
  defineProps<{
    title: string;
    icon: Component;
    editing?: boolean;
    flush?: boolean;
    /** Field labels matching the page search, shown under the header. */
    searchHits?: string[];
  }>(),
  {
    editing: false,
    flush: false,
    searchHits: () => [],
  }
);

const card = ref<ComponentPublicInstance>();
const isStuck = ref(false);

// While the editing header is pinned, the form scrolls underneath it. The
// stuck state restores the card's top edge and lifts the header with a shadow
// so the content under it reads as continuing, not as being cut off.
function updateStuck() {
  if (!props.editing) {
    isStuck.value = false;
    return;
  }

  const element = card.value?.$el as HTMLElement | undefined;
  const header = element?.querySelector<HTMLElement>(".card-header");

  if (!header) {
    isStuck.value = false;
    return;
  }

  const offset =
    Number.parseFloat(
      getComputedStyle(header).getPropertyValue("--settings-sticky-offset")
    ) || 0;
  isStuck.value = Math.abs(header.getBoundingClientRect().top - offset) < 1;
}

useEventListener(window, "scroll", updateStuck, { passive: true });
useEventListener(window, "resize", updateStuck);
watch(() => props.editing, updateStuck, { flush: "post" });
onMounted(updateStuck);
</script>

<template>
  <VCard
    ref="card"
    :flush="flush"
    :class="{
      'setting-section-card--editing': editing,
      'setting-section-card--stuck': editing && isStuck,
    }"
    class="setting-section-card"
  >
    <template #title>
      <span class="flex min-w-0 items-center gap-2 font-semibold">
        <component
          :is="icon"
          class="text-foreground-muted size-4 flex-none"
          aria-hidden="true"
        />
        <span class="truncate">{{ title }}</span>
      </span>
    </template>
    <template v-if="$slots.actions" #actions>
      <slot name="actions" />
    </template>
    <template v-if="searchHits.length" #toolbar>
      <div class="flex flex-wrap gap-1.5">
        <span
          v-for="hit in searchHits"
          :key="hit"
          class="bg-surface text-foreground-secondary ring-border rounded-base px-2 py-0.5 text-xs font-medium ring-1"
        >
          {{ hit }}
        </span>
      </div>
    </template>
    <slot />
  </VCard>
</template>

<style scoped>
.setting-section-card {
  transition: box-shadow 0.15s ease;
}

.setting-section-card--editing {
  --v-card-border-color: var(--ui-color-primary);
}

/* Keep the title and the Cancel/Save actions reachable while the form scrolls. */
.setting-section-card--editing :deep(.card-header) {
  position: sticky;
  top: var(--settings-sticky-offset, 0px);
  z-index: 4;
  background-color: var(--ui-color-surface);
  /* Reserved so pinning does not shift the header by a pixel. */
  border-top: 1px solid transparent;
  transition:
    box-shadow 0.15s ease,
    border-color 0.15s ease;
}

/* The card's own top edge has scrolled away, so draw it back on the header
   and lift the header above the content that passes underneath. */
.setting-section-card--stuck :deep(.card-header) {
  border-top-color: var(--v-card-border-color);
  /* The card's border is a ring on the wrapper, one pixel outside this header,
     and its side keeps running straight past the pinned header. A rounded top
     border would curve away from that side and leave it sticking up at the
     corners, so the pinned edge is square and meets the ring at a right
     angle. */
  border-top-left-radius: 0;
  border-top-right-radius: 0;
  box-shadow: var(--ui-shadow-sm);
}
</style>
