<script lang="ts" setup>
import { computed } from "vue";
import { getSummaryItems, type SettingSchemaField } from "../utils/schema";
import SchemaFieldValue from "./SchemaFieldValue.vue";
import SummaryItem from "./SummaryItem.vue";

const props = withDefaults(
  defineProps<{
    fields: SettingSchemaField[];
    data?: Record<string, unknown>;
    /** Field names already presented by a custom summary. */
    exclude?: string[];
  }>(),
  {
    data: undefined,
    exclude: () => [],
  }
);

const items = computed(() =>
  getSummaryItems(props.fields, props.data, props.exclude)
);
</script>

<template>
  <dl v-if="items.length" class="space-y-3">
    <SummaryItem
      v-for="{ field, value } in items"
      :key="field.name"
      :label="field.label || field.name"
    >
      <SchemaSummary
        v-if="field.type === 'group'"
        :fields="field.children"
        :data="(value as Record<string, unknown> | undefined) ?? {}"
      />
      <SchemaFieldValue v-else :field="field" :value="value" />
    </SummaryItem>
  </dl>
</template>
