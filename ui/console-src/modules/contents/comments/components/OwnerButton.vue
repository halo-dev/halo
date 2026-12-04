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
    class="-m-1 inline-flex items-center gap-1.5 rounded-lg p-1 transition-colors"
    :class="{ 'cursor-pointer hover:bg-gray-100': interactive }"
  >
    <VAvatar circle :src="owner?.avatar" :alt="owner?.displayName" size="xs" />
    <span class="text-sm font-medium text-gray-900">
      {{ owner?.displayName }}
    </span>
  </component>
</template>
