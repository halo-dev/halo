<script lang="ts" setup>
import type { Condition, Plugin } from "@halo-dev/api-client";
import {
  VButton,
  VModal,
  VTable,
  createTableColumnHelper,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";

withDefaults(defineProps<{ plugin: Plugin }>(), {});

const emit = defineEmits<{
  (event: "close"): void;
}>();

const { t } = useI18n();

const modal = ref();

const column = createTableColumnHelper<Condition>();

const columns = computed(() =>
  column.columns([
    column.accessor("type", {
      header: t("core.plugin.conditions_modal.fields.type"),
    }),
    column.accessor("status", {
      header: t("core.plugin.conditions_modal.fields.status"),
    }),
    column.accessor("reason", {
      header: t("core.plugin.conditions_modal.fields.reason"),
      cell: (info) => info.getValue() || "-",
    }),
    column.accessor("message", {
      header: t("core.plugin.conditions_modal.fields.message"),
      cell: (info) => info.getValue() || "-",
      meta: { width: 400, tdClass: "whitespace-normal" },
    }),
    column.accessor("lastTransitionTime", {
      header: t("core.plugin.conditions_modal.fields.last_transition_time"),
    }),
  ])
);

function getConditionRowKey(condition: Condition) {
  return condition.type;
}
</script>

<template>
  <VModal
    ref="modal"
    :body-class="['!p-0']"
    :title="$t('core.plugin.conditions_modal.title')"
    :width="900"
    layer-closable
    @close="emit('close')"
  >
    <VTable
      :columns="columns"
      :data="plugin.status?.conditions ?? []"
      :row-key="getConditionRowKey"
    >
      <template #cell-message="{ original }">
        <pre class="break-words whitespace-pre-wrap">{{
          original.message || "-"
        }}</pre>
      </template>
      <template #cell-lastTransitionTime="{ original }">
        <span v-tooltip="utils.date.format(original.lastTransitionTime)">
          {{ utils.date.timeAgo(original.lastTransitionTime) }}
        </span>
      </template>
    </VTable>

    <template #footer>
      <VButton @click="modal.close()">
        {{ $t("core.common.buttons.close") }}
      </VButton>
    </template>
  </VModal>
</template>
