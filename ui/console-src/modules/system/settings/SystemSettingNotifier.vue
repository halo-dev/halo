<script lang="ts" setup>
import { useUnsavedChangesGuard } from "@console/composables/use-unsaved-changes-guard";
import type { FormKitSchemaCondition, FormKitSchemaNode } from "@formkit/core";
import { consoleApiClient, coreApiClient } from "@halo-dev/api-client";
import {
  IconArrowLeft,
  Toast,
  VButton,
  VCard,
  VEmpty,
  VLoading,
  VPageHeader,
  VPageShell,
} from "@halo-dev/components";
import { useQuery, useQueryClient } from "@tanstack/vue-query";
import { cloneDeep } from "es-toolkit";
import { computed, ref, toRaw, watch } from "vue";
import { useI18n } from "vue-i18n";
import { useRoute } from "vue-router";
import RiNotification3Line from "~icons/ri/notification-3-line";
import {
  NOTIFIER_CONFIG_QUERY_KEY,
  useNotifierConfig,
  useNotifierDescriptors,
} from "./composables/use-notifier";
import { useSchemaData } from "./composables/use-schema-data";

const { t } = useI18n();
const route = useRoute();
const queryClient = useQueryClient();

const name = computed(() => route.params.name as string);
const formId = computed(() => `notifier-sender-${name.value}`);

const { data: descriptors, isLoading: isDescriptorsLoading } =
  useNotifierDescriptors();
const descriptor = computed(() =>
  descriptors.value?.find((item) => item.metadata.name === name.value)
);
const settingRef = computed(() => descriptor.value?.spec?.senderSettingRef);

const { data: setting, isLoading: isSettingLoading } = useQuery({
  queryKey: ["notifier-setting", computed(() => settingRef.value?.name)],
  queryFn: async () => {
    const { data } = await coreApiClient.setting.getSetting({
      name: settingRef.value?.name as string,
    });
    return data;
  },
  enabled: computed(() => !!settingRef.value?.name),
});

const formSchema = computed(
  () =>
    setting.value?.spec.forms.find(
      (form) => form.group === settingRef.value?.group
    )?.formSchema as (FormKitSchemaCondition | FormKitSchemaNode)[] | undefined
);

const { data: config, isLoading: isConfigLoading } = useNotifierConfig(
  name,
  computed(() => !!descriptor.value)
);

const formValue = ref<Record<string, unknown>>();
const schemaData = useSchemaData(formValue);

const { markSaved } = useUnsavedChangesGuard(formId);

// The route reuses this component when only `:name` changes, so start the new
// notifier from its own config instead of keeping the previous one's values.
watch(name, () => {
  formValue.value = undefined;
  for (const key of Object.keys(schemaData)) {
    delete schemaData[key];
  }
});

watch(
  config,
  (value) => {
    if (value && !formValue.value) {
      formValue.value = cloneDeep(value);
      markSaved(formValue.value);
    }
  },
  { immediate: true }
);

const isLoading = computed(
  () =>
    isDescriptorsLoading.value ||
    (!!descriptor.value && (isSettingLoading.value || isConfigLoading.value))
);

const isSubmitting = ref(false);

async function handleSubmit(value: Record<string, unknown>) {
  isSubmitting.value = true;
  try {
    await consoleApiClient.notification.notifier.saveSenderConfig({
      name: name.value,
      body: value,
    });
    markSaved(value);
    await queryClient.invalidateQueries({
      queryKey: [NOTIFIER_CONFIG_QUERY_KEY],
    });
    Toast.success(t("core.common.toast.save_success"));
  } catch (error) {
    console.error(error);
    Toast.error(t("core.common.toast.save_failed_and_retry"));
  } finally {
    isSubmitting.value = false;
  }
}
</script>

<template>
  <VPageShell>
    <template #header>
      <VPageHeader
        :title="
          descriptor?.spec?.displayName ||
          $t('core.setting.sections.notification.title')
        "
      >
        <template #icon>
          <RiNotification3Line />
        </template>
        <template #actions>
          <VButton
            size="sm"
            :route="{ name: 'SystemSetting', query: { tab: 'notification' } }"
          >
            <template #icon>
              <IconArrowLeft />
            </template>
            {{ $t("core.common.buttons.back") }}
          </VButton>
          <HasPermission v-if="formSchema" :permissions="['*']">
            <VButton
              size="sm"
              color="primary"
              :loading="isSubmitting"
              :disabled="!formValue"
              @click="$formkit.submit(formId)"
            >
              {{ $t("core.common.buttons.save") }}
            </VButton>
          </HasPermission>
        </template>
      </VPageHeader>
    </template>

    <VLoading v-if="isLoading" />

    <VEmpty
      v-else-if="!descriptor || !formSchema || !formValue"
      :title="$t('core.setting.notifier.empty')"
    />

    <VCard v-else class="max-w-5xl">
      <FormKit
        :id="formId"
        :key="formId"
        v-model="formValue"
        :name="formId"
        :preserve="true"
        :actions="false"
        type="form"
        @submit="handleSubmit"
      >
        <FormKitSchema :schema="toRaw(formSchema)" :data="schemaData" />
      </FormKit>
    </VCard>
  </VPageShell>
</template>
