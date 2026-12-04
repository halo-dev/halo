<script lang="ts" setup>
import WidgetCard from "@console/modules/dashboard/components/WidgetCard.vue";
import { coreApiClient } from "@halo-dev/api-client";
import { IconPages } from "@halo-dev/components";
import NumberFlow from "@number-flow/vue";
import { useQuery } from "@tanstack/vue-query";
import { singlePageLabels } from "@/constants/labels";

defineProps<{
  config: {
    enable_animation: boolean;
  };
}>();

const { data: total } = useQuery({
  queryKey: ["widget-singlePage-count"],
  queryFn: async () => {
    const { data } = await coreApiClient.content.singlePage.listSinglePage({
      labelSelector: [
        `${singlePageLabels.DELETED}=false`,
        `${singlePageLabels.PUBLISHED}=true`,
      ],
      page: 1,
      size: 1,
    });
    return data.total;
  },
});
</script>
<template>
  <WidgetCard>
    <div class="flex h-full px-4 py-3">
      <div class="flex items-center gap-4">
        <span
          class="bg-surface-muted text-foreground-secondary rounded-full p-2.5"
        >
          <IconPages class="h-5 w-5" />
        </span>

        <div class="flex flex-col">
          <span class="text-foreground-muted text-sm">
            {{ $t("core.dashboard.widgets.presets.page_stats.title") }}
          </span>
          <NumberFlow
            v-if="config.enable_animation"
            class="text-foreground text-2xl font-medium"
            :value="total || 0"
            :format="{ notation: 'compact' }"
          >
          </NumberFlow>
          <span v-else class="text-foreground text-2xl font-medium">
            {{ total || 0 }}
          </span>
        </div>
      </div>
    </div>
  </WidgetCard>
</template>
