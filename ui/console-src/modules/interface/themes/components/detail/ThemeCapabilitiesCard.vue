<script lang="ts" setup>
import type { Theme } from "@halo-dev/api-client";
import {
  IconCodeBoxLine,
  IconWindowLine,
  VAccordion,
  VAccordionItem,
  VCard,
  VStatusDot,
} from "@halo-dev/components";
import { computed } from "vue";
import {
  getThemeCustomTemplateCount,
  getThemeCustomTemplateGroups,
} from "../../utils/custom-templates";
import {
  getPageLayout,
  getPageLayoutDescriptionKey,
  getPageLayoutDiagnostic,
  getPageLayoutDotState,
  getPageLayoutLabelKey,
} from "../../utils/page-layout";

const { theme = undefined } = defineProps<{
  theme?: Theme;
}>();

const templateGroups = computed(() =>
  getThemeCustomTemplateGroups(theme?.spec.customTemplates)
);
const templateCount = computed(() =>
  getThemeCustomTemplateCount(templateGroups.value)
);
const hasCustomTemplates = computed(() => templateCount.value > 0);

const pageLayout = computed(() => getPageLayout(theme));
const pageLayoutLabelKey = computed(() =>
  getPageLayoutLabelKey(pageLayout.value?.state)
);
const pageLayoutDescriptionKey = computed(() =>
  getPageLayoutDescriptionKey(pageLayout.value?.state)
);
const pageLayoutDotState = computed(() =>
  getPageLayoutDotState(pageLayout.value?.state)
);
const pageLayoutDiagnostic = computed(() =>
  getPageLayoutDiagnostic(pageLayout.value)
);
</script>

<template>
  <VCard flush :title="$t('core.theme.detail.capabilities.title')">
    <div class="divide-border divide-y">
      <VAccordion
        v-if="hasCustomTemplates"
        type="single"
        collapsible
        variant="default"
      >
        <VAccordionItem
          value="custom-templates"
          header-as="div"
          trigger-class="py-3.5"
        >
          <template #leading>
            <IconCodeBoxLine
              class="text-foreground-muted size-4"
              aria-hidden="true"
            />
          </template>
          <template #trigger>
            <div class="flex min-w-0 items-center justify-between gap-3">
              <div
                class="flex min-w-0 flex-1 flex-col gap-1 sm:flex-row sm:items-center sm:gap-4"
              >
                <span class="text-foreground w-28 shrink-0 font-medium sm:w-32">
                  {{ $t("core.theme.detail.fields.custom_templates") }}
                </span>
                <span
                  class="text-foreground-secondary flex min-w-0 flex-wrap items-center gap-x-2 gap-y-1 text-sm font-normal"
                >
                  <template
                    v-for="(group, index) in templateGroups"
                    :key="group.type"
                  >
                    <span
                      v-if="index > 0"
                      class="text-foreground-subtle"
                      aria-hidden="true"
                    >
                      /
                    </span>
                    <span class="tabular-nums">
                      {{
                        $t(group.summaryKey, { count: group.templates.length })
                      }}
                    </span>
                  </template>
                </span>
              </div>
              <span
                class="bg-surface-muted text-foreground-secondary inline-flex min-w-5 shrink-0 items-center justify-center rounded-full px-1.5 py-0.5 text-xs font-medium tabular-nums"
              >
                {{ templateCount }}
              </span>
            </div>
          </template>

          <div
            class="border-border bg-surface divide-border rounded-base divide-y overflow-hidden border"
          >
            <div v-for="group in templateGroups" :key="group.type">
              <div
                class="bg-surface-subtle border-border text-foreground-secondary flex items-center justify-between border-b px-3 py-2 text-xs font-medium"
              >
                <span>{{ $t(group.labelKey) }}</span>
                <span
                  class="bg-surface-muted text-foreground-secondary inline-flex min-w-5 items-center justify-center rounded-full px-1.5 py-0.5 text-xs font-medium tabular-nums"
                >
                  {{ group.templates.length }}
                </span>
              </div>
              <ul class="divide-border divide-y">
                <li
                  v-for="(template, index) in group.templates"
                  :key="`${group.type}-${template.file || template.name}-${index}`"
                  class="flex flex-col gap-1.5 px-3 py-2.5 sm:flex-row sm:items-start sm:justify-between sm:gap-3"
                >
                  <div class="min-w-0 flex-1">
                    <div
                      class="text-foreground text-sm font-medium break-words"
                    >
                      {{ template.name || template.file }}
                    </div>
                    <p
                      v-if="template.description"
                      class="text-foreground-muted mt-0.5 text-xs break-words"
                    >
                      {{ template.description }}
                    </p>
                  </div>
                  <code
                    v-if="template.file"
                    class="border-border bg-surface-muted text-foreground-secondary shrink-0 self-start rounded-sm border px-1.5 py-0.5 font-mono text-xs break-all"
                  >
                    {{ template.file }}
                  </code>
                </li>
              </ul>
            </div>
          </div>
        </VAccordionItem>
      </VAccordion>

      <div
        v-else
        class="hover:bg-surface-hover-subtle flex items-start gap-3 px-4 py-3.5 transition-colors"
      >
        <IconCodeBoxLine
          class="text-foreground-muted mt-0.5 size-4 shrink-0"
          aria-hidden="true"
        />
        <div
          class="flex min-w-0 flex-1 flex-col gap-1 sm:flex-row sm:items-center sm:gap-4"
        >
          <span
            class="text-foreground w-28 shrink-0 text-sm font-medium sm:w-32"
          >
            {{ $t("core.theme.detail.fields.custom_templates") }}
          </span>
          <span class="text-foreground-muted text-sm">
            {{ $t("core.common.text.none") }}
          </span>
        </div>
      </div>

      <div
        class="hover:bg-surface-hover-subtle flex items-start gap-3 px-4 py-3.5 transition-colors"
      >
        <IconWindowLine
          class="text-foreground-muted mt-0.5 size-4 shrink-0"
          aria-hidden="true"
        />
        <div
          class="flex min-w-0 flex-1 flex-col gap-1 sm:flex-row sm:items-start sm:gap-4"
        >
          <span
            class="text-foreground w-28 shrink-0 text-sm font-medium sm:w-32"
          >
            {{ $t("core.theme.detail.fields.page_layout") }}
          </span>
          <div v-if="pageLayout?.state" class="min-w-0 flex-1 space-y-1">
            <div class="flex items-center gap-2">
              <VStatusDot :state="pageLayoutDotState" />
              <span class="text-foreground text-sm font-medium">
                {{ $t(pageLayoutLabelKey) }}
              </span>
            </div>
            <p class="text-foreground-muted text-xs">
              {{ $t(pageLayoutDescriptionKey) }}
            </p>
            <p
              v-if="pageLayoutDiagnostic"
              class="text-foreground-muted text-xs break-all"
            >
              {{ pageLayoutDiagnostic }}
            </p>
          </div>
          <span v-else class="text-foreground-muted text-sm">
            {{ $t("core.common.text.none") }}
          </span>
        </div>
      </div>
    </div>
  </VCard>
</template>
