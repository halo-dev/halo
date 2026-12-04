<script lang="ts" setup>
import type { Plugin } from "@halo-dev/api-client";
import { VButton, VModal } from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { ref } from "vue";

withDefaults(defineProps<{ plugin: Plugin }>(), {});

const emit = defineEmits<{
  (event: "close"): void;
}>();

const modal = ref();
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
    <table class="divide-border min-w-full divide-y">
      <thead class="bg-surface-subtle">
        <tr>
          <th
            class="text-foreground px-4 py-3 text-left text-sm font-semibold sm:w-96"
            scope="col"
          >
            {{ $t("core.plugin.conditions_modal.fields.type") }}
          </th>
          <th
            scope="col"
            class="text-foreground px-4 py-3 text-left text-sm font-semibold"
          >
            {{ $t("core.plugin.conditions_modal.fields.status") }}
          </th>
          <th
            scope="col"
            class="text-foreground px-4 py-3 text-left text-sm font-semibold"
          >
            {{ $t("core.plugin.conditions_modal.fields.reason") }}
          </th>
          <th
            scope="col"
            class="text-foreground px-4 py-3 text-left text-sm font-semibold"
          >
            {{ $t("core.plugin.conditions_modal.fields.message") }}
          </th>
          <th
            scope="col"
            class="text-foreground px-4 py-3 text-left text-sm font-semibold"
          >
            {{ $t("core.plugin.conditions_modal.fields.last_transition_time") }}
          </th>
        </tr>
      </thead>
      <tbody class="bg-surface divide-border divide-y">
        <tr
          v-for="(condition, index) in plugin?.status?.conditions"
          :key="index"
        >
          <td class="text-foreground px-4 py-3 text-sm whitespace-nowrap">
            {{ condition.type }}
          </td>
          <td class="text-foreground-muted px-4 py-3 text-sm whitespace-nowrap">
            {{ condition.status }}
          </td>
          <td class="text-foreground-muted px-4 py-3 text-sm whitespace-nowrap">
            {{ condition.reason || "-" }}
          </td>
          <td class="text-foreground-muted px-4 py-3 text-sm whitespace-nowrap">
            <pre>{{ condition.message || "-" }}</pre>
          </td>
          <td
            v-tooltip="utils.date.format(condition.lastTransitionTime)"
            class="text-foreground-muted px-4 py-3 text-sm whitespace-nowrap"
          >
            {{ utils.date.timeAgo(condition.lastTransitionTime) }}
          </td>
        </tr>
      </tbody>
    </table>

    <template #footer>
      <VButton @click="modal.close()">
        {{ $t("core.common.buttons.close") }}
      </VButton>
    </template>
  </VModal>
</template>
