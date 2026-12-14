<script lang="ts" setup>
import { VButton, VModal, VSpace } from "@halo-dev/components";
import DatabaseBackupNotice from "./DatabaseBackupNotice.vue";

defineProps<{
  visible: boolean;
}>();

const emit = defineEmits<{
  (event: "acknowledge"): void;
}>();
</script>

<template>
  <VModal
    :visible="visible"
    :title="$t('core.backup.notice.database.title')"
    :width="560"
    :show-close="false"
    :close-on-esc="false"
  >
    <DatabaseBackupNotice hide-title />
    <template #footer>
      <VSpace>
        <VButton color="primary" @click="emit('acknowledge')">
          {{ $t("core.backup.notice.database.acknowledge") }}
        </VButton>
      </VSpace>
    </template>
  </VModal>
</template>
