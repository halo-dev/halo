<script lang="ts" setup>
import { computed } from "vue";
import SettingStatus from "../components/SettingStatus.vue";
import SummaryItem from "../components/SummaryItem.vue";
import {
  getFieldValue,
  getOptionLabel,
  getSchemaFields,
} from "../utils/schema";
import { renderPermalinkExample, splitPermalinkPattern } from "./permalink";
import type { SettingSummaryProps } from "./types";

const props = defineProps<SettingSummaryProps>();

const fields = computed(() => getSchemaFields(props.schema));

function valueOf(name: string) {
  const field = fields.value.find((item) => item.name === name);
  return field ? getFieldValue(field, props.data) : props.data[name];
}

const permalink = computed(() => {
  const field = fields.value.find((item) => item.name === "post");
  const value = valueOf("post");
  if (!field || typeof value !== "string") {
    return undefined;
  }
  const pattern = getOptionLabel(field, value) || value;

  return {
    pattern,
    segments: splitPermalinkPattern(pattern),
    example: renderPermalinkExample(value),
  };
});

const prefixes = computed(() =>
  [
    {
      name: "categories",
      label: /* @x18n-key */ "core.setting.sections.route_rules.categories",
    },
    {
      name: "tags",
      label: /* @x18n-key */ "core.setting.sections.route_rules.tags",
    },
    {
      name: "archives",
      label: /* @x18n-key */ "core.setting.sections.route_rules.archives",
    },
  ].map((item) => ({ ...item, value: valueOf(item.name) }))
);

const themePreviewEnabled = computed(
  () => valueOf("disableThemePreview") !== true
);
</script>

<template>
  <dl class="divide-border divide-y">
    <SummaryItem
      v-if="permalink"
      :label="$t('core.setting.sections.route_rules.post')"
    >
      <template #description>
        <span class="font-mono">{{ permalink.example }}</span>
      </template>
      <span
        class="border-border bg-surface-subtle inline-block rounded-sm border px-2 py-0.5 font-mono text-xs"
      >
        <template v-for="(segment, index) in permalink.segments" :key="index">
          <span
            v-if="segment.token"
            class="bg-primary-soft text-primary-strong rounded-xs px-1"
            >{{ segment.text }}</span
          >
          <template v-else>{{ segment.text }}</template>
        </template>
      </span>
    </SummaryItem>
    <SummaryItem :label="$t('core.setting.sections.route_rules.prefixes')">
      <div class="flex flex-wrap gap-1.5 sm:justify-end">
        <span
          v-for="item in prefixes"
          :key="item.name"
          class="border-border bg-surface-subtle inline-flex items-center gap-1.5 rounded-sm border px-2 py-0.5 text-xs"
        >
          <span class="text-foreground-muted">{{ $t(item.label) }}</span>
          <span class="font-mono">/{{ item.value }}</span>
        </span>
      </div>
    </SummaryItem>
    <SummaryItem :label="$t('core.setting.sections.route_rules.theme_preview')">
      <SettingStatus :enabled="themePreviewEnabled" />
    </SummaryItem>
  </dl>
</template>
