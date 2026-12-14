<script lang="ts" setup>
import { VTag } from "@halo-dev/components";
import { stores } from "@halo-dev/ui-shared";
import { storeToRefs } from "pinia";
import { computed } from "vue";
import SettingStatus from "../components/SettingStatus.vue";
import SummaryItem from "../components/SummaryItem.vue";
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

const blocked = computed(() => props.data.blockSpiders === true);
const siteTitle = computed(() => text(basic.value, "title"));
const pageTitle = computed(() =>
  [siteTitle.value, text(basic.value, "subtitle")].filter(Boolean).join(" - ")
);
const icon = computed(
  () => text(basic.value, "favicon") || text(basic.value, "logo")
);
const description = computed(() => text(props.data, "description"));
const keywordList = computed(() =>
  text(props.data, "keywords")
    .split(",")
    .map((keyword) => keyword.trim())
    .filter(Boolean)
);
</script>

<template>
  <div class="divide-border divide-y">
    <SummaryItem
      v-if="!previewOnly"
      :label="$t('core.setting.sections.seo.indexing')"
    >
      <VTag v-if="blocked" color="warning" variant="soft" rounded dot>
        {{ $t("core.setting.sections.seo.indexing_blocked") }}
      </VTag>
      <SettingStatus
        v-else
        :enabled="true"
        :enabled-text="$t('core.setting.sections.seo.indexing_allowed')"
      />
    </SummaryItem>

    <div class="bg-surface-subtle px-4 py-3.5">
      <div
        class="border-border bg-surface rounded-base border px-3.5 py-3"
        :class="{ 'opacity-60': blocked }"
      >
        <div class="flex items-center justify-between gap-3">
          <div class="flex min-w-0 items-center gap-2">
            <div
              class="bg-surface-muted flex size-[22px] flex-none items-center justify-center overflow-hidden rounded-full"
            >
              <img
                v-if="icon"
                :src="icon"
                alt=""
                class="size-4 object-contain"
              />
              <span v-else class="text-foreground-muted text-xs font-semibold">
                {{ siteTitle.slice(0, 1).toUpperCase() }}
              </span>
            </div>
            <div class="min-w-0 leading-tight">
              <div class="text-foreground truncate text-sm font-medium">
                {{ siteTitle }}
              </div>
              <div class="text-foreground-muted truncate text-xs">
                {{ globalInfo?.externalUrl }}
              </div>
            </div>
          </div>
          <span class="text-foreground-subtle flex-none text-xs tabular-nums">
            {{
              $t(
                "core.setting.sections.seo.description_length",
                description.length
              )
            }}
          </span>
        </div>
        <div class="text-link mt-1.5 truncate text-base font-medium">
          {{ pageTitle }}
        </div>
        <p
          class="mt-0.5 line-clamp-2 text-sm"
          :class="
            description ? 'text-foreground-secondary' : 'text-foreground-subtle'
          "
        >
          {{ description || $t("core.setting.sections.seo.no_description") }}
        </p>
      </div>
    </div>

    <SummaryItem
      v-if="!previewOnly && keywordList.length"
      :label="$t('core.setting.sections.seo.keywords_label')"
    >
      <div class="flex flex-wrap gap-1.5 sm:justify-end">
        <span
          v-for="keyword in keywordList"
          :key="keyword"
          class="bg-surface-muted text-foreground-secondary rounded-sm px-2 py-0.5 text-xs"
        >
          {{ keyword }}
        </span>
      </div>
    </SummaryItem>
  </div>
</template>
