<script lang="ts" setup>
import type { Attachment } from "@halo-dev/api-client";
import { VTabItem, VTabs } from "@halo-dev/components";
import { computed, ref } from "vue";
import type { UppyUploadSuccessResponse } from "@/components/upload/types";
import UploadFromUrl from "./UploadFromUrl.vue";

const {
  policyName = undefined,
  groupName = undefined,
  height = undefined,
} = defineProps<{
  policyName?: string;
  groupName?: string;
  height?: string;
}>();

const emit = defineEmits<{
  (event: "done"): void;
  (event: "uploaded", response: Attachment): void;
}>();

const activeTab = ref("upload");

const onUploaded = (response: UppyUploadSuccessResponse) => {
  if (response.body) {
    emit("uploaded", response.body as Attachment);
  }
};

const UNGROUPED_GROUP_NAME = "ungrouped";

const finalGroupName = computed(() => {
  if (!groupName || groupName === UNGROUPED_GROUP_NAME) {
    return "";
  }
  return groupName;
});
</script>
<template>
  <VTabs v-model:active-id="activeTab" variant="outline">
    <VTabItem
      id="upload"
      :label="$t('core.attachment.upload_modal.upload_options.local_upload')"
    >
      <UppyUpload
        endpoint="/apis/api.console.halo.run/v1alpha1/attachments/upload"
        :disabled="!policyName"
        :meta="{
          policyName: policyName,
          groupName: finalGroupName,
        }"
        width="100%"
        :height="height"
        :allowed-meta-fields="['policyName', 'groupName']"
        :note="
          policyName
            ? ''
            : $t('core.attachment.upload_modal.filters.policy.not_select')
        "
        :done-button-handler="() => emit('done')"
        allow-file-name-editing
        @uploaded="onUploaded"
      />
    </VTabItem>
    <VTabItem
      id="download"
      :label="$t('core.attachment.upload_modal.upload_options.download')"
    >
      <UploadFromUrl
        :policy-name="policyName"
        :group-name="finalGroupName"
        @uploaded="(attachment) => emit('uploaded', attachment)"
      />
    </VTabItem>
  </VTabs>
</template>
