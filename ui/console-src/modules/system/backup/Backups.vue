<script lang="ts" setup>
import {
  IconAddCircle,
  IconServerLine,
  VButton,
  VCard,
  VLoading,
  VPageShell,
  VPageHeader,
  VTabbar,
} from "@halo-dev/components";
import type { BackupTab } from "@halo-dev/ui-shared";
import { useRouteQuery } from "@vueuse/router";
import { defineAsyncComponent, onMounted, ref, shallowRef } from "vue";
import { useI18n } from "vue-i18n";
import { usePluginModuleStore } from "@/stores/plugin";
import BackupCreateModal from "./components/BackupCreateModal.vue";
import DatabaseBackupNotice from "./components/DatabaseBackupNotice.vue";
import DatabaseBackupNoticeModal from "./components/DatabaseBackupNoticeModal.vue";
import { useDatabaseBackupNotice } from "./composables/use-database-backup-notice";

const { t } = useI18n();

const tabs = shallowRef<BackupTab[]>([
  {
    id: "backups",
    label: t("core.backup.tabs.backup_list"),
    component: defineAsyncComponent({
      loader: () => import("./tabs/List.vue"),
      loadingComponent: VLoading,
    }),
  },
  {
    id: "restore",
    label: t("core.backup.tabs.restore"),
    component: defineAsyncComponent({
      loader: () => import("./tabs/Restore.vue"),
      loadingComponent: VLoading,
    }),
  },
]);

const activeTab = useRouteQuery<string>("tab", tabs.value[0].id);

const createModalVisible = ref(false);
const {
  visible: databaseNoticeVisible,
  acknowledge: acknowledgeDatabaseNotice,
} = useDatabaseBackupNotice();

const { pluginModules } = usePluginModuleStore();

onMounted(async () => {
  for (const pluginModule of pluginModules) {
    try {
      const callbackFunction =
        pluginModule?.extensionPoints?.["backup:tabs:create"];

      if (typeof callbackFunction !== "function") {
        continue;
      }

      const backupTabs = await callbackFunction();

      if (backupTabs) {
        tabs.value = tabs.value.concat(backupTabs);
      }
    } catch (error) {
      console.error(`Error processing plugin module:`, pluginModule, error);
    }
  }
});
</script>

<template>
  <VPageShell>
    <template #header>
      <VPageHeader :title="$t('core.backup.title')">
        <template #icon>
          <IconServerLine />
        </template>
        <template #actions>
          <VButton color="primary" @click="createModalVisible = true">
            <template #icon>
              <IconAddCircle />
            </template>
            {{ $t("core.backup.operations.create.button") }}
          </VButton>
        </template>
      </VPageHeader>
    </template>

    <DatabaseBackupNotice class="mb-4" />

    <VCard flush>
      <template #header>
        <VTabbar
          v-model:active-id="activeTab"
          :items="tabs.map((item) => ({ id: item.id, label: item.label }))"
          flush
          class="w-full"
          variant="outline"
        ></VTabbar>
      </template>
      <div class="bg-surface">
        <template v-for="tab in tabs" :key="tab.id">
          <component :is="tab.component" v-if="activeTab === tab.id" />
        </template>
      </div>
    </VCard>
  </VPageShell>
  <BackupCreateModal
    v-if="createModalVisible"
    @close="createModalVisible = false"
  />
  <DatabaseBackupNoticeModal
    :visible="databaseNoticeVisible"
    @acknowledge="acknowledgeDatabaseNotice"
  />
</template>
