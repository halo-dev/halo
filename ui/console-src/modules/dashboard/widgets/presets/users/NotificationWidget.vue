<script lang="ts" setup>
import WidgetCard from "@console/modules/dashboard/components/WidgetCard.vue";
import type { UserNotification } from "@halo-dev/api-client";
import { ucApiClient } from "@halo-dev/api-client";
import {
  VButton,
  VEmpty,
  VEntity,
  VEntityContainer,
  VEntityField,
  VLoading,
  VScrollArea,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { useQuery } from "@tanstack/vue-query";
import sanitize from "sanitize-html";

const {
  data: notifications,
  isLoading,
  refetch,
  isFetching,
} = useQuery({
  queryKey: ["user-notifications"],
  queryFn: async () => {
    const { data } =
      await ucApiClient.notification.notificationV1beta1.listMyNotifications({
        page: 1,
        size: 20,
        unread: true,
      });

    return data.items;
  },
});

function handleRouteToNotification(notification: UserNotification) {
  window.location.href = `/uc/notifications?name=${notification.name}`;
}
</script>

<template>
  <WidgetCard
    :body-class="['@container', '!overflow-auto']"
    :title="$t('core.dashboard.widgets.presets.notification.title')"
  >
    <template #actions>
      <a
        class="text-foreground-secondary hover:text-foreground text-sm"
        href="/uc/notifications"
      >
        {{ $t("core.common.buttons.view_all") }}
      </a>
    </template>
    <VLoading v-if="isLoading" />
    <VEmpty
      v-else-if="!notifications?.length"
      :title="$t('core.dashboard.widgets.presets.notification.empty.title')"
    >
      <template #actions>
        <VButton :loading="isFetching" @click="refetch">
          {{ $t("core.common.buttons.refresh") }}
        </VButton>
      </template>
    </VEmpty>
    <VScrollArea v-else class="h-full w-full">
      <VEntityContainer>
        <VEntity v-for="notification in notifications" :key="notification.name">
          <template #start>
            <VEntityField
              :title="notification.title"
              :description="
                sanitize(notification.htmlContent || '', {
                  allowedTags: [],
                  allowedAttributes: {},
                })
              "
              @click="handleRouteToNotification(notification)"
            />
          </template>
          <template #end>
            <VEntityField>
              <template #description>
                <span
                  class="text-foreground-muted truncate text-xs tabular-nums"
                >
                  {{ utils.date.timeAgo(notification.createdAt) }}
                </span>
              </template>
            </VEntityField>
          </template>
        </VEntity>
      </VEntityContainer>
    </VScrollArea>
  </WidgetCard>
</template>
