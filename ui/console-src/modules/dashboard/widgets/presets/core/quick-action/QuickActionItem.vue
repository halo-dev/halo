<script lang="ts" setup>
import { IconArrowRight } from "@halo-dev/components";
import {
  utils,
  type DashboardWidgetQuickActionItem,
} from "@halo-dev/ui-shared";
import { useRouter } from "vue-router";

const props = defineProps<{
  item: DashboardWidgetQuickActionItem;
}>();

const router = useRouter();

function handleClick() {
  if ("action" in props.item && props.item.action) {
    props.item.action();
  } else if ("route" in props.item && props.item.route) {
    router.push(props.item.route);
  }
}
</script>

<template>
  <template v-if="utils.permission.has(item.permissions || [])">
    <div
      role="button"
      tabindex="0"
      :aria-label="item.title"
      class="group bg-surface-subtle hover:bg-surface-muted focus-visible:ring-ring relative cursor-pointer rounded-lg p-4 transition-all focus-visible:ring-2 focus-visible:outline-hidden"
      @click="handleClick"
      @keydown.enter.prevent="handleClick"
      @keydown.space.prevent="handleClick"
    >
      <div>
        <span
          class="ring-surface bg-surface-muted text-foreground-secondary inline-flex rounded-lg p-3 ring-4"
        >
          <component :is="item.icon"></component>
        </span>
      </div>
      <div class="mt-8">
        <h3 class="text-sm font-semibold">
          {{ item.title }}
        </h3>
      </div>
      <span
        aria-hidden="true"
        class="text-foreground-subtle group-hover:text-foreground-muted pointer-events-none absolute top-6 right-6 transition-all group-hover:translate-x-1"
      >
        <IconArrowRight />
      </span>
    </div>
  </template>
</template>
