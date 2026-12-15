<script lang="ts" setup>
import { useUnsavedChangesGuard } from "@console/composables/use-unsaved-changes-guard";
import type { FormKitSchemaCondition, FormKitSchemaNode } from "@formkit/core";
import type { Plugin, Setting } from "@halo-dev/api-client";
import { consoleApiClient } from "@halo-dev/api-client";
import { Toast, VButton } from "@halo-dev/components";
import { events } from "@halo-dev/ui-shared";
import { useQuery, useQueryClient } from "@tanstack/vue-query";
import { cloneDeep } from "es-toolkit";
import { set } from "es-toolkit/compat";
import { computed, inject, ref, toRaw, type Ref } from "vue";
import { useI18n } from "vue-i18n";
import { useRoute } from "vue-router";
import BackToTop from "@/components/back-to-top/BackToTop.vue";
import StickyBlock from "@/components/sticky-block/StickyBlock.vue";

const { t } = useI18n();
const queryClient = useQueryClient();
const route = useRoute();

const injectedActiveTab = inject<Ref<string>>("activeTab", ref("basic"));
const group = computed(() => {
  const tab = route.query.tab;
  if (Array.isArray(tab)) {
    return tab[0] || injectedActiveTab.value || "basic";
  }
  return tab || injectedActiveTab.value || "basic";
});
const formId = computed(() => `plugin-setting-form-${group.value}`);
const plugin = inject<Ref<Plugin | undefined>>("plugin");
const setting = inject<Ref<Setting | undefined>>("setting", ref());
const saving = ref(false);

const { data: configMapData } = useQuery({
  queryKey: ["core:plugin:configMap:data", plugin],
  queryFn: async () => {
    const { data } = await consoleApiClient.plugin.plugin.fetchPluginJsonConfig(
      {
        name: plugin?.value?.metadata.name as string,
      }
    );
    return data;
  },
  enabled: computed(() => {
    return !!setting.value && !!plugin?.value;
  }),
});

const currentConfigMapGroupData = computed(() => {
  return configMapData.value?.[group.value];
});

const { markSaved } = useUnsavedChangesGuard(formId);

const formSchema = computed(() => {
  if (!setting.value) {
    return;
  }
  const { forms } = setting.value.spec;
  return forms.find((item) => item.group === group?.value)?.formSchema as (
    | FormKitSchemaCondition
    | FormKitSchemaNode
  )[];
});

const handleSaveConfigMap = async (data: object) => {
  saving.value = true;

  if (!plugin?.value) {
    saving.value = false;
    return;
  }

  await consoleApiClient.plugin.plugin.updatePluginJsonConfig({
    name: plugin.value.metadata.name,
    body: set(cloneDeep(configMapData.value) || {}, group.value, data),
  });
  markSaved(data);

  Toast.success(t("core.common.toast.save_success"));

  queryClient.invalidateQueries({ queryKey: ["core:plugin:configMap:data"] });

  saving.value = false;

  // Push a custom event to notify other components to refresh data
  events.emit("core:plugin:configMap:updated", {
    pluginName: plugin.value.metadata.name,
    group: group.value,
  });
};
</script>
<template>
  <div class="rounded-b-base bg-surface p-4">
    <div>
      <FormKit
        v-if="group && formSchema && currentConfigMapGroupData"
        :id="formId"
        :key="group"
        :value="currentConfigMapGroupData"
        :name="group"
        :preserve="true"
        type="form"
        @submit="handleSaveConfigMap"
      >
        <FormKitSchema
          :schema="toRaw(formSchema)"
          :data="toRaw(currentConfigMapGroupData)"
        />
      </FormKit>
    </div>

    <StickyBlock
      v-permission="['system:plugins:manage']"
      class="rounded-b-base bg-surface -mx-4 -mb-4 rounded-t-lg p-4 pt-5"
      position="bottom"
    >
      <VButton
        :loading="saving"
        color="primary"
        @click="$formkit.submit(formId)"
      >
        {{ $t("core.common.buttons.save") }}
      </VButton>
    </StickyBlock>

    <BackToTop />
  </div>
</template>
