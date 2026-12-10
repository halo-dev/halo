<script lang="ts" setup>
import { VStatusDot } from "@halo-dev/components";
import { computed } from "vue";
import SummaryItem from "../components/SummaryItem.vue";
import {
  getFieldValue,
  getOptionLabel,
  getSchemaFields,
} from "../utils/schema";
import { renderPermalinkExample } from "./permalink";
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
  return {
    pattern: getOptionLabel(field, value) || value,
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
  <dl class="space-y-3">
    <SummaryItem
      v-if="permalink"
      :label="$t('core.setting.sections.route_rules.post')"
    >
      <div class="font-mono">{{ permalink.pattern }}</div>
      <div class="text-foreground-muted font-mono text-xs">
        {{ permalink.example }}
      </div>
    </SummaryItem>
    <SummaryItem :label="$t('core.setting.sections.route_rules.prefixes')">
      <div class="flex flex-wrap gap-x-6 gap-y-2">
        <div
          v-for="item in prefixes"
          :key="item.name"
          class="flex items-baseline gap-1.5"
        >
          <span class="text-foreground-muted text-xs font-medium">{{
            $t(item.label)
          }}</span>
          <span class="font-mono">/{{ item.value }}</span>
        </div>
      </div>
    </SummaryItem>
    <SummaryItem :label="$t('core.setting.sections.route_rules.theme_preview')">
      <VStatusDot
        :state="themePreviewEnabled ? 'success' : 'default'"
        :text="
          themePreviewEnabled
            ? $t('core.setting.summary.enabled')
            : $t('core.setting.summary.disabled')
        "
      />
    </SummaryItem>
  </dl>
</template>
