<script lang="ts" setup>
import { VPopover } from "@halo-dev/components";
import { Icon as IconifyIcon } from "@iconify/vue";
import { useTemplateRef } from "vue";
import IconConfirmPanel from "./IconConfirmPanel.vue";
import type { IconifyValue } from "./types";

defineProps<{
  iconName: string;
}>();

const emit = defineEmits<{
  (e: "select", icon: IconifyValue): void;
}>();

const dropdown = useTemplateRef<InstanceType<typeof VPopover>>("dropdown");

function onSelect(icon: IconifyValue) {
  emit("select", icon);
  dropdown.value?.hide();
}
</script>
<template>
  <VPopover ref="dropdown" class="inline-flex">
    <button
      v-tooltip="iconName"
      type="button"
      class="hover:bg-surface-hover-subtle active:bg-surface-pressed inline-flex size-full items-center justify-center rounded-lg"
      :aria-label="`Select icon: ${iconName}`"
    >
      <IconifyIcon :icon="iconName" class="text-2xl" />
    </button>
    <template #content>
      <IconConfirmPanel :icon-name="iconName" @select="onSelect" />
    </template>
  </VPopover>
</template>
