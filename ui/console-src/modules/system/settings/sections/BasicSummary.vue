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

const language = computed(() => {
  const field = fields.value.find((item) => item.name === "language");
  const value = props.data.language ?? field?.node.value;
  const label = field && getOptionLabel(field, value);

  if (!label) {
    return undefined;
  }

  return { label, code: typeof value === "string" ? value : undefined };
});
</script>

<template>
  <dl class="divide-border divide-y">
    <div class="flex items-center gap-3 px-4 py-3.5">
      <div class="flex flex-none items-center gap-1.5">
        <div
          data-theme="light"
          class="bg-surface-subtle ring-border rounded-base flex size-[42px] items-center justify-center overflow-hidden ring-1"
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
        <div
          v-if="text('darkLogo')"
          data-theme="dark"
          class="bg-surface ring-border rounded-base flex size-[42px] items-center justify-center overflow-hidden ring-1"
        >
          <img
            :src="text('darkLogo')"
            alt=""
            class="size-full object-contain"
          />
        </div>
      </div>
      <div class="min-w-0">
        <div class="text-foreground truncate text-[15px] font-semibold">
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
    <SummaryItem label="Favicon">
      <span
        v-if="text('favicon')"
        class="border-border bg-surface-subtle inline-flex size-[26px] items-center justify-center rounded-sm border"
      >
        <img :src="text('favicon')" alt="" class="size-4 object-contain" />
      </span>
      <span v-else class="text-foreground-subtle font-normal">
        {{ $t("core.setting.summary.not_set") }}
      </span>
    </SummaryItem>
    <SummaryItem
      v-if="language"
      :label="$t('core.setting.sections.basic.language')"
    >
      <span class="inline-flex items-center gap-1.5">
        <span>{{ language.label }}</span>
        <span
          v-if="language.code"
          class="border-border bg-surface-subtle text-foreground-muted rounded-sm border px-1.5 py-0.5 font-mono text-xs"
        >
          {{ language.code }}
        </span>
      </span>
    </SummaryItem>
  </dl>
</template>
