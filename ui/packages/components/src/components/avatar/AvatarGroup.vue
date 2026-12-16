<script lang="ts" setup>
import { provide } from "vue";
import { AvatarGroupContextInjectionKey, type AvatarGroupProps } from "./types";

const props = withDefaults(defineProps<AvatarGroupProps>(), {
  size: undefined,
  circle: undefined,
  width: undefined,
  height: undefined,
});

provide(AvatarGroupContextInjectionKey, props);
</script>

<template>
  <div class="avatar-group-wrapper">
    <slot />
  </div>
</template>

<style>
@reference "../../styles/tailwind.css";

.avatar-group-wrapper {
  @apply inline-flex -space-x-2.5;

  > * {
    @apply ring-surface ring-2 transition-all hover:z-10;
  }
}
</style>
