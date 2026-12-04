<script setup lang="ts">
import type { OwnerInfo } from "@halo-dev/api-client";
import { VAvatar } from "@halo-dev/components";

defineProps<{
  owner: OwnerInfo;
}>();
</script>
<template>
  <div
    class="hover:bg-surface-muted -m-1 inline-flex cursor-pointer items-center gap-1.5 rounded-lg p-1 transition-colors"
  >
    <VAvatar circle :src="owner?.avatar" :alt="owner?.displayName" size="xs" />
    <span class="text-foreground text-sm font-medium">
      {{ owner?.displayName }}
    </span>
  </div>
</template>
