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
</script>

<template>
  <dl class="space-y-3">
    <SummaryItem :label="$t('core.setting.sections.post.page_size')">
      <div class="flex flex-wrap gap-x-6 gap-y-2">
        <div
          v-for="item in pageSizes"
          :key="item.name"
          class="flex items-baseline gap-1.5"
        >
          <span class="text-foreground-muted text-xs font-medium">
            {{ $t(item.label) }}
          </span>
          <span class="text-foreground font-medium tabular-nums">
            {{ valueOf(item.name) ?? "-" }}
          </span>
        </div>
      </div>
    </SummaryItem>
    <SummaryItem
      v-if="slugStrategy"
      :label="$t('core.setting.sections.post.slug_strategy')"
    >
      {{ slugStrategy }}
    </SummaryItem>
  </dl>
</template>
