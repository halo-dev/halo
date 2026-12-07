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
      class="group bg-surface-subtle hover:bg-surface-hover focus-visible:ring-ring relative flex h-16 min-w-0 cursor-pointer items-center gap-3 rounded-md px-3 transition-colors focus-visible:ring-2 focus-visible:outline-hidden @md:h-[72px] @md:px-3.5"
      @click="handleClick"
      @keydown.enter.prevent="handleClick"
      @keydown.space.prevent="handleClick"
    >
      <span
        aria-hidden="true"
        class="bg-surface-muted text-foreground-secondary group-hover:bg-surface group-hover:text-foreground inline-flex size-9 shrink-0 items-center justify-center rounded-md transition-colors"
      >
        <component :is="item.icon" class="size-[18px]"></component>
      </span>
      <span class="text-foreground min-w-0 flex-1 truncate text-sm font-medium">
        {{ item.title }}
      </span>
      <span
        aria-hidden="true"
        class="text-foreground-subtle pointer-events-none shrink-0 opacity-40 transition-all group-hover:translate-x-0.5 group-hover:opacity-100"
      >
        <IconArrowRight class="size-4" />
      </span>
    </div>
  </template>
</template>
