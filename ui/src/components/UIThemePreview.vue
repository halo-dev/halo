<script lang="ts" setup>
import type { Appearance } from "@/utils/ui-theme";
import UIThemePreviewCanvas from "./UIThemePreviewCanvas.vue";
import UIThemePreviewTrigger from "./UIThemePreviewTrigger.vue";

withDefaults(
  defineProps<{
    tokens?: Record<string, string>;
    appearance?: Appearance;
    label?: string;
    heightClass?: string;
    previewable?: boolean;
    previewLabel?: string;
  }>(),
  {
    tokens: () => ({}),
    appearance: "light",
    label: undefined,
    heightClass: "aspect-[3/2]",
    previewable: false,
    previewLabel: undefined,
  }
);

const emit = defineEmits<{
  preview: [];
  clear: [];
}>();
</script>

<template>
  <div class="group min-w-0 space-y-1.5">
    <div v-if="label" class="text-foreground-muted text-xs font-medium">
      {{ label }}
    </div>
    <div class="relative" :class="heightClass">
      <div class="border-border rounded-base h-full overflow-hidden border">
        <UIThemePreviewCanvas :tokens="tokens" :appearance="appearance" />
      </div>
      <UIThemePreviewTrigger
        v-if="previewable"
        :label="previewLabel"
        @preview="emit('preview')"
        @clear="emit('clear')"
      />
    </div>
  </div>
</template>
