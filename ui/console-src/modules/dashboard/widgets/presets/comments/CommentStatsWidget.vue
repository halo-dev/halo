<script lang="ts" setup>
import { useDashboardStats } from "@console/composables/use-dashboard-stats";
import WidgetCard from "@console/modules/dashboard/components/WidgetCard.vue";
import { IconMessage } from "@halo-dev/components";
import NumberFlow from "@number-flow/vue";

defineProps<{
  config: {
    enable_animation: boolean;
  };
}>();

const { data: stats } = useDashboardStats();
</script>
<template>
  <WidgetCard>
    <div class="flex h-full px-4 py-3">
      <div class="flex items-center gap-4">
        <span
          class="bg-surface-muted text-foreground-secondary rounded-full p-2.5"
        >
          <IconMessage class="h-5 w-5" />
        </span>

        <div class="flex flex-col">
          <span class="text-foreground-muted text-sm">
            {{ $t("core.dashboard.widgets.presets.comment_stats.title") }}
          </span>
          <NumberFlow
            v-if="config.enable_animation"
            class="text-foreground text-2xl font-medium"
            :value="stats?.approvedComments || 0"
            :format="{ notation: 'compact' }"
          >
          </NumberFlow>
          <span v-else class="text-foreground text-2xl font-medium">
            {{ stats?.approvedComments || 0 }}
          </span>
        </div>
      </div>
    </div>
  </WidgetCard>
</template>
