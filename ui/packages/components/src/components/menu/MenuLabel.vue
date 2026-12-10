<script lang="ts" setup>
import { computed, inject } from "vue";
import { menuContextKey } from "./context";

const menu = inject(menuContextKey, undefined);
const collapsed = computed(() => menu?.collapsed.value ?? false);
</script>

<template>
  <li
    :class="[
      'menu-label flex flex-col',
      { 'menu-label--collapsed': collapsed },
    ]"
    :role="collapsed ? 'separator' : undefined"
  >
    <slot v-if="!collapsed" />
  </li>
</template>
<style>
@reference "../../styles/tailwind.css";

.menu-label {
  @apply text-foreground-muted px-2 py-2.5 text-sm font-normal;
}

.menu-label--collapsed {
  margin: 0.5rem 0.25rem;
  padding: 0;
  border-top: 1px solid var(--ui-color-border);
}
</style>
