<script lang="ts" setup>
import { VTag } from "@halo-dev/components";
import { stores } from "@halo-dev/ui-shared";
import { storeToRefs } from "pinia";
import { computed } from "vue";
import { useSystemConfigGroup } from "../composables/use-system-config";
import type { SettingSummaryProps } from "./types";

const props = defineProps<SettingSummaryProps>();

// The search result preview reads the site identity from the basic group.
const { data: basic } = useSystemConfigGroup("basic");
const { globalInfo } = storeToRefs(stores.globalInfo());

function text(source: Record<string, unknown> | undefined, name: string) {
  const value = source?.[name];
  return typeof value === "string" ? value.trim() : "";
}

const siteTitle = computed(() => text(basic.value, "title"));
const pageTitle = computed(() =>
  [siteTitle.value, text(basic.value, "subtitle")].filter(Boolean).join(" - ")
);
const icon = computed(
  () => text(basic.value, "favicon") || text(basic.value, "logo")
);
const description = computed(() => text(props.data, "description"));
const keywords = computed(() => text(props.data, "keywords"));
</script>

<template>
  <div class="space-y-3">
    <VTag v-if="data.blockSpiders === true" color="warning">
      {{ $t("core.setting.sections.seo.block_spiders") }}
    </VTag>
    <div
      class="border-border rounded-base max-w-xl space-y-1 border px-4 py-3"
      :class="{ 'opacity-60': data.blockSpiders === true }"
    >
      <div class="flex items-center gap-2.5">
        <div
          class="bg-surface-muted flex size-7 flex-none items-center justify-center overflow-hidden rounded-full"
        >
          <img v-if="icon" :src="icon" alt="" class="size-4 object-contain" />
          <span v-else class="text-foreground-muted text-xs font-semibold">
            {{ siteTitle.slice(0, 1).toUpperCase() }}
          </span>
        </div>
        <div class="min-w-0 leading-tight">
          <div class="text-foreground truncate text-sm">{{ siteTitle }}</div>
          <div class="text-foreground-muted truncate text-xs">
            {{ globalInfo?.externalUrl }}
          </div>
        </div>
      </div>
      <div class="text-link truncate pt-1 text-lg">{{ pageTitle }}</div>
      <p
        class="line-clamp-2 text-sm"
        :class="
          description ? 'text-foreground-secondary' : 'text-foreground-subtle'
        "
      >
        {{ description || $t("core.setting.sections.seo.no_description") }}
      </p>
    </div>
    <p v-if="keywords" class="text-foreground-muted text-xs">
      {{ $t("core.setting.sections.seo.keywords", { keywords }) }}
    </p>
  </div>
</template>
