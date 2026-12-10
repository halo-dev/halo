<script lang="ts" setup>
import { computed, type CSSProperties } from "vue";
import { isSafeToken, type Appearance } from "@/utils/ui-theme";

const props = withDefaults(
  defineProps<{
    tokens?: Record<string, string>;
    appearance?: Appearance;
  }>(),
  {
    tokens: () => ({}),
    appearance: "light",
  }
);

const style = computed(() => {
  const variables: Record<string, string> = {};
  for (const [name, value] of Object.entries(props.tokens)) {
    if (isSafeToken(name, value)) {
      variables[name] = value;
    }
  }
  return variables as CSSProperties;
});
</script>

<template>
  <div
    :data-theme="appearance"
    :style="[style, { colorScheme: appearance }]"
    class="bg-background text-foreground flex h-full w-full overflow-hidden"
    aria-hidden="true"
  >
    <div
      class="bg-surface-subtle border-border flex w-[24%] min-w-8 flex-col border-r p-1.5"
    >
      <span class="bg-primary mb-2 h-1.5 w-6 rounded-full" />
      <span class="bg-surface-selected mb-1 h-1.5 w-full rounded-full" />
      <span class="bg-surface-fill mb-1 h-1 w-4/5 rounded-full" />
      <span class="bg-surface-hover-strong mb-1 h-1 w-3/5 rounded-full" />
      <span class="bg-surface-fill mt-1 h-1 w-4/5 rounded-full" />
      <span class="bg-surface-hover-strong h-1 w-3/5 rounded-full" />
    </div>
    <div class="min-w-0 flex-1 p-2">
      <div class="mb-1.5 flex items-center justify-between">
        <span class="bg-foreground h-1.5 w-10 rounded-full opacity-80" />
        <span class="bg-primary h-2.5 w-5 rounded-full" />
      </div>
      <div class="bg-surface border-border rounded-sm border p-1.5 shadow-xs">
        <div class="bg-foreground mb-1 h-1 w-2/5 rounded-full opacity-60" />
        <div class="bg-border-strong mb-1 h-1 w-full rounded-full" />
        <div class="bg-border-strong mb-1.5 h-1 w-4/5 rounded-full" />
        <div class="flex items-center gap-1">
          <span class="bg-primary h-3 w-9 rounded-xs" />
          <span class="bg-surface-muted h-3 w-6 rounded-xs" />
        </div>
      </div>
      <div class="mt-1.5 flex gap-1">
        <span class="bg-success-soft h-2.5 flex-1 rounded-xs" />
        <span class="bg-info-soft h-2.5 flex-1 rounded-xs" />
        <span class="bg-warning-soft h-2.5 flex-1 rounded-xs" />
      </div>
    </div>
  </div>
</template>
