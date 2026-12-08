<script lang="ts" setup>
import type { UserNotification } from "@halo-dev/api-client";
import { VScrollArea } from "@halo-dev/components";
import sanitize from "sanitize-html";
import { computed } from "vue";

const props = withDefaults(
  defineProps<{
    notification?: UserNotification;
    scrollable?: boolean;
  }>(),
  { notification: undefined, scrollable: true }
);

const content = computed(() => {
  return sanitize(props.notification?.htmlContent || "");
});
</script>

<template>
  <VScrollArea v-if="scrollable" class="h-full w-full">
    <div
      class="halo-content halo-content-sm h-full w-full p-2"
      v-html="content"
    ></div>
  </VScrollArea>
  <div
    v-else
    class="halo-content halo-content-sm w-full"
    v-html="content"
  ></div>
</template>
