<script lang="ts" setup>
import type { Appearance } from "@/utils/ui-theme";
import UIThemePreviewCanvas from "./UIThemePreviewCanvas.vue";

withDefaults(
  defineProps<{
    tokens?: Record<string, string>;
    appearance?: Appearance;
    label?: string;
    heightClass?: string;
  }>(),
  {
    tokens: () => ({}),
    appearance: "light",
    label: undefined,
    heightClass: "aspect-[3/2]",
  }
);
</script>

<template>
  <div class="min-w-0 space-y-1.5">
    <div v-if="label" class="text-foreground-muted text-xs font-medium">
      {{ label }}
    </div>
    <div
      class="border-border rounded-base overflow-hidden border"
      :class="heightClass"
    >
      <UIThemePreviewCanvas :tokens="tokens" :appearance="appearance" />
    </div>
  </div>
</template>
