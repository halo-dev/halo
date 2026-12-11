<script lang="ts" setup>
import { computed } from "vue";
import SummaryItem from "../components/SummaryItem.vue";
import {
  getFieldValue,
  getOptionLabel,
  getSchemaFields,
} from "../utils/schema";
import type { SettingSummaryProps } from "./types";

const props = defineProps<SettingSummaryProps>();

const fields = computed(() => getSchemaFields(props.schema));

function valueOf(name: string) {
  const field = fields.value.find((item) => item.name === name);
  return field ? getFieldValue(field, props.data) : props.data[name];
}

const pageSizes = computed(() => [
  {
    name: "postPageSize",
    label: /* @x18n-key */ "core.setting.sections.post.page_sizes.post",
  },
  {
    name: "archivePageSize",
    label: /* @x18n-key */ "core.setting.sections.post.page_sizes.archive",
  },
  {
    name: "categoryPageSize",
    label: /* @x18n-key */ "core.setting.sections.post.page_sizes.category",
  },
  {
    name: "tagPageSize",
    label: /* @x18n-key */ "core.setting.sections.post.page_sizes.tag",
  },
  {
    name: "authorPageSize",
    label: /* @x18n-key */ "core.setting.sections.post.page_sizes.author",
  },
]);

const slugStrategy = computed(() => {
  const field = fields.value.find(
    (item) => item.name === "slugGenerationStrategy"
  );
  return field && getOptionLabel(field, getFieldValue(field, props.data));
});

const slugHelp = computed(
  () =>
    fields.value.find((item) => item.name === "slugGenerationStrategy")?.help
);
</script>

<template>
  <dl class="divide-border divide-y">
    <SummaryItem :label="$t('core.setting.sections.post.page_size')">
      <div
        class="border-border rounded-base inline-flex flex-wrap overflow-hidden border"
      >
        <div
          v-for="item in pageSizes"
          :key="item.name"
          class="border-border bg-surface-subtle -mt-px -ml-px flex min-w-[52px] flex-none flex-col items-center border-t border-l px-2.5 py-1"
        >
          <span class="text-foreground-muted text-[11px]">
            {{ $t(item.label) }}
          </span>
          <span class="text-foreground text-sm font-semibold tabular-nums">
            {{ valueOf(item.name) ?? "-" }}
          </span>
        </div>
      </div>
    </SummaryItem>
    <SummaryItem
      v-if="slugStrategy"
      :label="$t('core.setting.sections.post.slug_strategy')"
      :description="slugHelp"
    >
      {{ slugStrategy }}
    </SummaryItem>
  </dl>
</template>
