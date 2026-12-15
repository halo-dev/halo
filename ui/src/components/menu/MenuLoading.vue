<script lang="ts" setup>
import { VSkeleton } from "@halo-dev/components";

withDefaults(
  defineProps<{
    collapsed?: boolean;
  }>(),
  {
    collapsed: false,
  }
);

const groups = [1, 4, 2, 6];
const itemWidths = [52, 68, 44, 60, 48, 56];
</script>

<template>
  <div class="p-3" aria-hidden="true">
    <ul class="m-0 list-none p-0">
      <template v-for="(itemCount, groupIndex) in groups" :key="groupIndex">
        <li
          v-if="groupIndex > 0"
          :class="
            collapsed
              ? 'border-border mx-1 my-2 border-t'
              : 'flex min-h-10 items-center px-2'
          "
        >
          <VSkeleton
            v-if="!collapsed"
            class="rounded-sm"
            width="2.5rem"
            height="0.75rem"
          />
        </li>
        <li
          v-for="itemIndex in itemCount"
          :key="itemIndex"
          class="min-h-control-md flex items-center"
        >
          <div
            class="min-h-control-md flex w-full items-center"
            :class="{
              'justify-center': collapsed,
              'gap-2.5 px-2': !collapsed,
            }"
          >
            <VSkeleton
              class="shrink-0 rounded-sm"
              width="calc(var(--ui-control-font-size-md) * 1.2)"
              height="calc(var(--ui-control-font-size-md) * 1.2)"
            />
            <VSkeleton
              v-if="!collapsed"
              class="rounded-sm"
              :width="`${itemWidths[(itemIndex - 1) % itemWidths.length]}%`"
              height="1.5rem"
            />
          </div>
        </li>
      </template>
    </ul>
  </div>
</template>
