<script lang="ts" setup>
import type { Theme } from "@halo-dev/api-client";
import { VButton, VLoading, VModal, VTabbar } from "@halo-dev/components";
import { utils, type ThemeListTab } from "@halo-dev/ui-shared";
import {
  computed,
  defineAsyncComponent,
  inject,
  onMounted,
  provide,
  ref,
  shallowRef,
  type Ref,
} from "vue";
import { useI18n } from "vue-i18n";
import { usePluginModuleStore } from "@/stores/plugin";

const { t } = useI18n();

const selectedTheme = inject<Ref<Theme | undefined>>("selectedTheme", ref());

const emit = defineEmits<{
  (event: "close"): void;
  (event: "select", theme: Theme | undefined): void;
}>();

const modal = ref<InstanceType<typeof VModal> | null>(null);

defineExpose({
  close: () => modal.value?.close(),
});

const tabs = shallowRef<ThemeListTab[]>([
  {
    id: "installed",
    label: t("core.theme.list_modal.tabs.installed"),
    component: defineAsyncComponent({
      loader: () => import("./list-tabs/InstalledThemes.vue"),
      loadingComponent: VLoading,
    }),
    priority: 10,
  },
  {
    id: "local-upload",
    label: t("core.theme.list_modal.tabs.local_upload"),
    component: defineAsyncComponent({
      loader: () => import("./list-tabs/LocalUpload.vue"),
      loadingComponent: VLoading,
    }),
    priority: 20,
  },
  {
    id: "remote-download",
    label: t("core.theme.list_modal.tabs.remote_download.label"),
    component: defineAsyncComponent({
      loader: () => import("./list-tabs/RemoteDownload.vue"),
      loadingComponent: VLoading,
    }),
    priority: 30,
  },
  {
    id: "not_installed",
    label: t("core.theme.list_modal.tabs.not_installed"),
    component: defineAsyncComponent({
      loader: () => import("./list-tabs/NotInstalledThemes.vue"),
      loadingComponent: VLoading,
    }),
    priority: 40,
  },
]);

provide<Ref<Theme | undefined>>(
  "selectedTheme",
  computed({
    get: () => selectedTheme.value,
    set: (theme) => {
      emit("select", theme);
    },
  })
);

const activeTabId = ref();

provide<Ref<string>>("activeTabId", activeTabId);

const modalTitle = computed(() => {
  const tab = tabs.value.find((tab) => tab.id === activeTabId.value);
  return tab?.label;
});

const { pluginModules } = usePluginModuleStore();

onMounted(async () => {
  const tabsFromPlugins: ThemeListTab[] = [];

  for (const pluginModule of pluginModules) {
    try {
      const callbackFunction =
        pluginModule?.extensionPoints?.["theme:list:tabs:create"];

      if (typeof callbackFunction !== "function") {
        continue;
      }

      const items = await callbackFunction();

      tabsFromPlugins.push(
        ...items.filter((item) => {
          return utils.permission.has(item.permissions || []);
        })
      );
    } catch (error) {
      console.error(`Error processing plugin module:`, pluginModule, error);
    }
  }

  tabs.value = tabs.value.concat(tabsFromPlugins).sort((a, b) => {
    return a.priority - b.priority;
  });

  activeTabId.value = tabs.value[0].id;
});
</script>
<template>
  <VModal
    ref="modal"
    :width="920"
    height="calc(100vh - 20px)"
    :title="modalTitle"
    @close="emit('close')"
  >
    <VTabbar
      v-model:active-id="activeTabId"
      :items="
        tabs.map((tab) => {
          return { label: tab.label, id: tab.id };
        })
      "
      variant="outline"
    />

    <div class="mt-2">
      <template v-for="tab in tabs" :key="tab.id">
        <component
          :is="tab.component"
          v-bind="tab.props"
          v-if="tab.id === activeTabId"
        />
      </template>
    </div>

    <template #footer>
      <VButton @click="modal?.close()">
        {{ $t("core.common.buttons.close") }}
      </VButton>
    </template>
  </VModal>
</template>
