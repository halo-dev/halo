<script lang="ts" setup>
import { computed } from "vue";
import SummaryItem from "../components/SummaryItem.vue";
import { getOptionLabel, getSchemaFields } from "../utils/schema";
import type { SettingSummaryProps } from "./types";

const props = defineProps<SettingSummaryProps>();

const fields = computed(() => getSchemaFields(props.schema));

function text(name: string) {
  const value = props.data[name];
  return typeof value === "string" ? value : "";
}

const languageLabel = computed(() => {
  const field = fields.value.find((item) => item.name === "language");
  const value = props.data.language ?? field?.node.value;
  return (field && getOptionLabel(field, value)) || undefined;
});
</script>

<template>
  <div class="space-y-4">
    <div class="flex items-center gap-3">
      <div
        class="bg-surface-subtle ring-border rounded-base flex size-12 flex-none items-center justify-center overflow-hidden ring-1"
      >
        <img
          v-if="text('logo')"
          :src="text('logo')"
          alt=""
          class="size-full object-contain"
        />
        <span v-else class="text-foreground-muted text-lg font-semibold">
          {{ text("title").slice(0, 1).toUpperCase() }}
        </span>
      </div>
      <div class="min-w-0">
        <div class="text-foreground truncate text-base font-semibold">
          {{ text("title") }}
        </div>
        <div
          v-if="text('subtitle')"
          class="text-foreground-muted truncate text-sm"
        >
          {{ text("subtitle") }}
        </div>
      </div>
    </div>
    <dl class="space-y-3">
      <SummaryItem label="Favicon">
        <img
          v-if="text('favicon')"
          :src="text('favicon')"
          alt=""
          class="size-5 object-contain"
        />
        <span v-else class="text-foreground-subtle">
          {{ $t("core.setting.summary.not_set") }}
        </span>
      </SummaryItem>
      <SummaryItem
        v-if="languageLabel"
        :label="$t('core.setting.sections.basic.language')"
      >
        {{ languageLabel }}
      </SummaryItem>
    </dl>
  </div>
</template>
