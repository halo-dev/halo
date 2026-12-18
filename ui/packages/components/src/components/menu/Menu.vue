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
  setChildActive: () => {},
});
</script>

<template>
  <div :aria-label="ariaLabel" class="w-full p-3" role="navigation">
    <ul>
      <slot />
    </ul>
  </div>
</template>

<style>
.menu-group-content {
  display: grid;
  grid-template-rows: 1fr;
  /* Keep the active indicator at left: -8px visible while clipping the
     collapsed group content. */
  margin-left: -0.5rem;
  padding-left: 0.5rem;
  overflow: hidden;
  list-style: none;
  transition: grid-template-rows 200ms ease;
}

.menu-group-content--collapsed {
  grid-template-rows: 0fr;
}

.menu-group-content > ul {
  min-height: 0;
  margin: 0;
  padding: 0;
  list-style: none;
}

@media (prefers-reduced-motion: reduce) {
  .menu-group-content {
    transition: none;
  }
}
</style>
