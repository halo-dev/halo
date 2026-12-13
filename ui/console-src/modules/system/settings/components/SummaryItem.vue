<script lang="ts" setup>
withDefaults(
  defineProps<{
    label?: string;
    description?: string;
    align?: "center" | "start";
  }>(),
  {
    label: undefined,
    description: undefined,
    align: "center",
  }
);
</script>

<template>
  <div
    class="flex flex-col gap-1.5 px-4 py-3 sm:min-h-[46px] sm:flex-row! sm:justify-between! sm:gap-6!"
    :class="align === 'start' ? 'sm:items-start!' : 'sm:items-center!'"
  >
    <dt class="min-w-0 flex-1">
      <div class="text-foreground-secondary text-sm font-normal">
        <slot name="label">{{ label }}</slot>
      </div>
      <div
        v-if="description || $slots.description"
        class="text-foreground-muted mt-0.5 text-xs"
      >
        <slot name="description">{{ description }}</slot>
      </div>
    </dt>
    <dd
      class="text-foreground min-w-0 text-sm font-normal break-words sm:max-w-[62%]! sm:text-right!"
    >
      <slot />
    </dd>
  </div>
</template>
