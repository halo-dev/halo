<script lang="ts" setup>
import { IconArrowRight } from "@halo-dev/components";
import { computed } from "vue";
import { countLines, getSchemaFields } from "../utils/schema";
import type { SettingSummaryProps } from "./types";

const props = defineProps<SettingSummaryProps>();

const items = computed(() =>
  getSchemaFields(props.schema).map((field) => ({
    name: field.name,
    label: field.label || field.name,
    help: field.help,
    lines: countLines(props.data[field.name]),
  }))
);
</script>

<template>
  <ul class="divide-border divide-y" role="list">
    <li v-for="item in items" :key="item.name">
      <RouterLink
        :to="{
          name: 'SystemSettingCodeInjection',
          query: { field: item.name },
        }"
        class="group hover:bg-surface-hover focus-visible:ring-ring flex items-center gap-4 px-4 py-3 transition-colors focus-visible:ring-2 focus-visible:outline-hidden focus-visible:ring-inset sm:min-h-[46px]"
      >
        <div class="min-w-0 flex-1">
          <div class="text-foreground-secondary truncate text-sm font-normal">
            {{ item.label }}
          </div>
          <p
            v-if="item.help"
            class="text-foreground-muted line-clamp-1 text-xs"
          >
            {{ item.help }}
          </p>
        </div>
        <span
          v-if="item.lines"
          class="border-border bg-surface-subtle rounded-sm border px-2 py-0.5 text-xs tabular-nums"
        >
          {{ $t("core.setting.summary.lines", item.lines) }}
        </span>
        <span v-else class="text-foreground-subtle text-sm">
          {{ $t("core.setting.summary.not_set") }}
        </span>
        <IconArrowRight
          class="text-foreground-subtle group-hover:text-foreground flex-none transition-colors"
        />
      </RouterLink>
    </li>
  </ul>
</template>
