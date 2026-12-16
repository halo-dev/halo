<script setup lang="ts">
import type { OwnerInfo } from "@halo-dev/api-client";
import { VAvatar } from "@halo-dev/components";
import { computed, useAttrs } from "vue";

defineProps<{
  owner: OwnerInfo;
}>();

const attrs = useAttrs();
const interactive = computed(() => Boolean(attrs.onClick));
</script>
<template>
  <component
    :is="interactive ? 'button' : 'div'"
    :type="interactive ? 'button' : undefined"
    :aria-label="interactive ? owner?.displayName : undefined"
    class="focus-visible:ring-ring -m-1 inline-flex items-center gap-1.5 rounded-lg p-1 transition-colors focus-visible:ring-2 focus-visible:outline-hidden"
    :class="{ 'hover:bg-surface-hover cursor-pointer': interactive }"
  >
    <VAvatar circle :src="owner?.avatar" :alt="owner?.displayName" size="xs" />
    <span class="text-foreground text-sm font-medium">
      {{ owner?.displayName }}
    </span>
  </component>
</template>
