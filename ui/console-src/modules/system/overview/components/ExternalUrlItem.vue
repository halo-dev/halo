<script setup lang="ts">
import {
  IconRiPencilFill,
  VAlert,
  VButton,
  VDescriptionItem,
} from "@halo-dev/components";
import { stores } from "@halo-dev/ui-shared";
import { storeToRefs } from "pinia";
import { computed, ref } from "vue";
import ExternalUrlForm from "./ExternalUrlForm.vue";

const { globalInfo } = storeToRefs(stores.globalInfo());

const isExternalUrlValid = computed(() => {
  if (!globalInfo.value) {
    return true;
  }

  if (!globalInfo.value?.externalUrl) {
    return false;
  }

  const url = new URL(globalInfo.value.externalUrl);
  const { host: currentHost, protocol: currentProtocol } = window.location;
  return url.host === currentHost && url.protocol === currentProtocol;
});

const showExternalUrlForm = ref(false);
</script>

<template>
  <VDescriptionItem :label="$t('core.overview.fields.external_url')">
    <div v-if="!showExternalUrlForm" class="flex items-center gap-3">
      <span v-if="globalInfo?.externalUrl">
        {{ globalInfo?.externalUrl }}
      </span>
      <span v-else>
        {{ $t("core.overview.fields_values.external_url.not_setup") }}
      </span>
      <VButton
        size="xs"
        variant="ghost"
        shape="circle"
        :label="$t('core.common.buttons.edit')"
        @click="showExternalUrlForm = true"
      >
        <template #icon>
          <IconRiPencilFill />
        </template>
      </VButton>
    </div>
    <ExternalUrlForm v-else @close="showExternalUrlForm = false" />
    <VAlert
      v-if="!isExternalUrlValid && !showExternalUrlForm"
      class="mt-3 max-w-lg"
      color="warning"
      :title="$t('core.common.text.warning')"
      :closable="false"
    >
      <template #description>
        {{ $t("core.overview.alert.external_url_invalid") }}
      </template>
    </VAlert>
  </VDescriptionItem>
</template>
