<script lang="ts" setup>
withDefaults(
  defineProps<{
    /**
     * Makes the page fill the available height. The hosting layout must
     * provide a bounded content area.
     */
    fill?: boolean;
    /**
     * Removes the page padding for full-bleed surfaces such as canvases.
     * Regular pages should keep the default padding.
     */
    bleed?: boolean;
  }>(),
  {
    fill: false,
    bleed: false,
  }
);
</script>

<template>
  <div
    class="v-page"
    :class="{
      'v-page--fill': fill,
      'v-page--bleed': bleed,
    }"
  >
    <div v-if="$slots.header" class="v-page__header">
      <slot name="header" />
    </div>
    <div class="v-page__content">
      <slot />
    </div>
  </div>
</template>

<style>
@reference "../../styles/tailwind.css";

.v-page {
  display: flex;
  flex: 1 1 auto;
  flex-direction: column;
  min-width: 0;
  min-height: 0;

  .v-page__header {
    flex: none;

    .page-header {
      padding-inline: var(--ui-page-padding-inline);
    }
  }

  .v-page__content {
    flex: 1 1 auto;
    box-sizing: border-box;
    min-width: 0;
    min-height: 0;
    padding: var(--ui-page-padding-block) var(--ui-page-padding-inline);
  }

  &.v-page--bleed .v-page__content {
    padding: 0;
  }

  &.v-page--fill {
    display: grid;
    grid-template-rows: auto minmax(0, 1fr);

    .v-page__header {
      grid-row: 1;
    }

    .v-page__content {
      grid-row: 2;
      overflow: hidden;
    }
  }
}
</style>
