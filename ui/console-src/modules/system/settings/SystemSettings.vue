<script lang="ts" setup>
import type { Setting, SettingForm } from "@halo-dev/api-client";
import { coreApiClient } from "@halo-dev/api-client";
import {
  IconSettings,
  VCard,
  VLoading,
  VPageShell,
  VPageHeader,
  VTabbar,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { useQuery } from "@tanstack/vue-query";
import { useRouteQuery } from "@vueuse/router";
import type { Component, Raw } from "vue";
import {
  computed,
  defineAsyncComponent,
  markRaw,
  provide,
  shallowRef,
  type Ref,
} from "vue";
import { useI18n } from "vue-i18n";
import SettingTab from "./tabs/Setting.vue";

const { t } = useI18n();

interface Tab {
  id: string;
  label: string;
  component: Raw<Component>;
}

const tabs = shallowRef<Tab[]>([
  {
    id: "loading",
    label: t("core.common.status.loading"),
    component: markRaw(SettingTab),
  },
]);

const activeTab = useRouteQuery<string>("tab", "basic");
provide<Ref<string>>("activeTab", activeTab);

const isLoadingTabs = computed(
  () => tabs.value.length === 1 && tabs.value[0]?.id === "loading"
);

function handleActiveTabUpdate(id: string | number) {
  if (isLoadingTabs.value) {
    return;
  }
  activeTab.value = String(id);
}

const { data: setting } = useQuery({
  queryKey: ["system-setting"],
  queryFn: async () => {
    const { data } = await coreApiClient.setting.getSetting({
      name: "system",
    });
    return data;
  },
  async onSuccess(data) {
    if (data) {
      const { forms } = data.spec;
      tabs.value = forms.map((item: SettingForm) => {
        return {
          id: item.group,
          label: item.label || "",
          component: markRaw(SettingTab),
        };
      });

      if (!activeTab.value) {
        activeTab.value = tabs.value[0].id;
      }

      // TODO: use integrations center to refactor this
      if (utils.permission.has(["system:notifier:configuration"])) {
        tabs.value = [
          ...tabs.value,
          {
            id: "notification",
            label: "通知设置",
            component: defineAsyncComponent({
              loader: () => import("./tabs/Notifications.vue"),
              loadingComponent: VLoading,
            }),
          },
        ];
      }
    }
  },
});

provide<Ref<Setting | undefined>>("setting", setting);
</script>
<template>
  <VPageShell>
    <template #header>
      <VPageHeader :title="$t('core.setting.title')">
        <template #icon>
          <IconSettings />
        </template>
      </VPageHeader>
    </template>

    <VCard flush overflow="visible">
      <template #header>
        <VTabbar
          :active-id="isLoadingTabs ? undefined : activeTab"
          :items="tabs.map((item) => ({ id: item.id, label: item.label }))"
          flush
          class="w-full"
          variant="outline"
          @update:active-id="handleActiveTabUpdate"
        ></VTabbar>
      </template>
      <div class="rounded-b-base bg-surface">
        <template v-for="tab in tabs" :key="tab.id">
          <component :is="tab.component" v-if="activeTab === tab.id" />
        </template>
      </div>
    </VCard>
  </VPageShell>
</template>
