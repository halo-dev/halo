<script lang="ts" setup>
import { provide, ref, toRef } from "vue";
import { menuContextKey, menuItemContextKey } from "./context";

const props = withDefaults(
  defineProps<{
    openIds?: string[];
    ariaLabel?: string;
    collapsed?: boolean;
  }>(),
  {
    openIds: undefined,
    ariaLabel: undefined,
    collapsed: false,
  }
);

provide(menuContextKey, {
  openIds: toRef(props, "openIds"),
  collapsed: toRef(props, "collapsed"),
  activeCollapsedMenu: ref<string | undefined>(undefined),
});

provide(menuItemContextKey, {
  depth: 0,
  closeCollapsedMenu: ref<(() => void) | undefined>(undefined),
});
</script>

<template>
  <div :aria-label="ariaLabel" class="w-full p-3" role="navigation">
    <ul>
      <slot />
    </ul>
  </div>
</template>
