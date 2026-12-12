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

interface SummaryFieldEntry {
  kind: "field";
  key: string;
  field: SettingSchemaField;
  value: unknown;
}

interface SummaryGroupEntry {
  kind: "group";
  key: string;
  label: string;
}

type SummaryEntry = SummaryFieldEntry | SummaryGroupEntry;

function flatten(
  fields: SettingSchemaField[],
  data: Record<string, unknown> | undefined,
  exclude: string[],
  path: string
): SummaryEntry[] {
  return getSummaryItems(fields, data, exclude).flatMap(
    ({ field, value }): SummaryEntry[] => {
      const key = `${path}${field.name}`;

      if (field.type !== "group") {
        return [{ kind: "field", key, field, value }];
      }

      const children = flatten(
        field.children,
        (value as Record<string, unknown> | undefined) ?? {},
        [],
        `${key}.`
      );

      if (!children.length) {
        return [];
      }

      return [
        { kind: "group", key, label: field.label || field.name },
        ...children,
      ];
    }
  );
}

const entries = computed(() =>
  flatten(props.fields, props.data, props.exclude, "")
);
</script>

<template>
  <dl v-if="entries.length" class="divide-border divide-y">
    <template v-for="entry in entries" :key="entry.key">
      <div
        v-if="entry.kind === 'group'"
        class="bg-surface-subtle text-foreground-muted px-4 py-1.5 text-xs font-semibold"
      >
        {{ entry.label }}
      </div>
      <SummaryItem
        v-else
        :label="entry.field.label || entry.field.name"
        :align="entry.field.type === 'textarea' ? 'start' : 'center'"
      >
        <SchemaFieldValue :field="entry.field" :value="entry.value" />
      </SummaryItem>
    </template>
  </dl>
</template>
