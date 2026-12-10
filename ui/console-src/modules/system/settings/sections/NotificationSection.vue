<script lang="ts" setup>
import { consoleApiClient, coreApiClient } from "@halo-dev/api-client";
import { IconArrowRight, VLoading, VStatusDot } from "@halo-dev/components";
import { useQueries } from "@tanstack/vue-query";
import { computed } from "vue";
import SettingSectionCard from "../components/SettingSectionCard.vue";
import {
  NOTIFIER_CONFIG_QUERY_KEY,
  useNotifierDescriptors,
} from "../composables/use-notifier";
import { getFieldValue, getSchemaFields } from "../utils/schema";
import type { SettingSection } from "./types";

defineProps<{
  section: SettingSection;
  searchHits?: string[];
}>();

const { data: descriptors, isLoading } = useNotifierDescriptors();

const configQueries = useQueries({
  queries: computed(() =>
    (descriptors.value ?? []).map((descriptor) => ({
      queryKey: [NOTIFIER_CONFIG_QUERY_KEY, descriptor.metadata.name],
      queryFn: async () => {
        const { data } =
          await consoleApiClient.notification.notifier.fetchSenderConfig({
            name: descriptor.metadata.name,
          });
        return (data ?? {}) as Record<string, unknown>;
      },
    }))
  ),
});

// Sender forms, to read the default of an `enable` switch that was never saved.
const settingQueries = useQueries({
  queries: computed(() =>
    (descriptors.value ?? []).map((descriptor) => {
      const settingName = descriptor.spec?.senderSettingRef?.name;
      return {
        queryKey: ["notifier-setting", settingName],
        queryFn: async () => {
          const { data } = await coreApiClient.setting.getSetting({
            name: settingName as string,
          });
          return data;
        },
        enabled: !!settingName,
      };
    })
  ),
});

const notifiers = computed(() =>
  (descriptors.value ?? []).map((descriptor, index) => {
    const config = configQueries[index]?.data;
    const enableField = getSchemaFields(
      settingQueries[index]?.data?.spec.forms.find(
        (form) => form.group === descriptor.spec?.senderSettingRef?.group
      )?.formSchema
    ).find((field) => field.name === "enable");
    const enable =
      config && enableField ? getFieldValue(enableField, config) : undefined;
    return {
      name: descriptor.metadata.name,
      displayName: descriptor.spec?.displayName,
      description: descriptor.spec?.description,
      // Only notifiers whose sender form has an `enable` switch report a state.
      enabled: typeof enable === "boolean" ? enable : undefined,
    };
  })
);
</script>

<template>
  <SettingSectionCard
    :title="section.title"
    :icon="section.icon"
    :search-hits="searchHits"
    flush
  >
    <VLoading v-if="isLoading" />
    <ul v-else class="divide-border divide-y" role="list">
      <li v-for="notifier in notifiers" :key="notifier.name">
        <RouterLink
          :to="{
            name: 'SystemSettingNotifier',
            params: { name: notifier.name },
          }"
          class="group hover:bg-surface-hover-subtle flex items-center gap-4 px-4 py-3 transition-colors"
        >
          <div class="min-w-0 flex-1">
            <div class="text-foreground truncate text-sm font-medium">
              {{ notifier.displayName }}
            </div>
            <p
              v-if="notifier.description"
              class="text-foreground-muted line-clamp-1 text-xs"
            >
              {{ notifier.description }}
            </p>
          </div>
          <VStatusDot
            v-if="notifier.enabled !== undefined"
            :state="notifier.enabled ? 'success' : 'default'"
            :text="
              notifier.enabled
                ? $t('core.setting.summary.enabled')
                : $t('core.setting.summary.disabled')
            "
          />
          <IconArrowRight
            class="text-foreground-subtle group-hover:text-foreground flex-none transition-colors"
          />
        </RouterLink>
      </li>
    </ul>
  </SettingSectionCard>
</template>
