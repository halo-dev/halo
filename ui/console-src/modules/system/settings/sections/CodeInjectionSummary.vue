<script lang="ts" setup>
import { computed } from "vue";
import SummaryItem from "../components/SummaryItem.vue";
import { countLines, getSchemaFields } from "../utils/schema";
import type { SettingSummaryProps } from "./types";

const props = defineProps<SettingSummaryProps>();

const items = computed(() =>
  getSchemaFields(props.schema).map((field) => ({
    name: field.name,
    label: field.label || field.name,
    lines: countLines(props.data[field.name]),
  }))
);
</script>

<template>
  <dl class="space-y-3">
    <SummaryItem v-for="item in items" :key="item.name" :label="item.label">
      <span v-if="item.lines">
        {{ $t("core.setting.summary.lines", item.lines) }}
      </span>
      <span v-else class="text-foreground-subtle">
        {{ $t("core.setting.summary.not_set") }}
      </span>
    </SummaryItem>
  </dl>
</template>
