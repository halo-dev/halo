<script lang="ts" setup>
import {
  VEntityField,
  VStatusDot,
  type StatusDotColor,
  type StatusDotState,
} from "@halo-dev/components";

withDefaults(
  defineProps<{
    /**
     * @deprecated Use `label`, which the status dot renders as both the
     * accessible name and the tooltip. Kept for existing extension points.
     */
    tooltip?: string;
    color?: StatusDotColor;
    /**
     * @deprecated Use `color` instead. Kept for existing extension points.
     */
    state?: StatusDotState;
    customColor?: string;
    animate?: boolean;
    text?: string;
    label?: string;
  }>(),
  {
    tooltip: undefined,
    color: undefined,
    state: undefined,
    customColor: undefined,
    animate: false,
    text: undefined,
    label: undefined,
  }
);
</script>

<template>
  <VEntityField>
    <template #description>
      <VStatusDot
        :color="color ?? (state ? undefined : 'neutral')"
        :state="state"
        :custom-color="customColor"
        :animate="animate"
        :text="text"
        :label="label ?? tooltip"
      />
    </template>
  </VEntityField>
</template>
