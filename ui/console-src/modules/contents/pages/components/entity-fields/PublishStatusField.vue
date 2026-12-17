<script lang="ts" setup>
import type { ListedSinglePage } from "@halo-dev/api-client";
import { VEntityField, VStatusDot, VTag } from "@halo-dev/components";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import { singlePageLabels } from "@/constants/labels";

const { t } = useI18n();

const props = withDefaults(
  defineProps<{
    singlePage: ListedSinglePage;
  }>(),
  {}
);

const isPublished = computed(() => {
  return (
    props.singlePage.page.metadata.labels?.[singlePageLabels.PUBLISHED] ===
    "true"
  );
});

const publishStatus = computed(() => {
  return isPublished.value
    ? t("core.page.filters.status.items.published")
    : t("core.page.filters.status.items.draft");
});

const isPublishing = computed(() => {
  const { spec, status, metadata } = props.singlePage.page;
  return (
    (spec.publish &&
      metadata.labels?.[singlePageLabels.PUBLISHED] !== "true") ||
    (spec.releaseSnapshot === spec.headSnapshot && status?.inProgress)
  );
});

const hasUnpublishedChanges = computed(() => {
  return (
    isPublished.value &&
    Boolean(props.singlePage.page.status?.inProgress) &&
    !isPublishing.value
  );
});
</script>

<template>
  <VEntityField :description="publishStatus">
    <template v-if="isPublishing" #description>
      <VStatusDot :text="$t('core.common.tooltips.publishing')" animate />
    </template>
    <template v-else-if="hasUnpublishedChanges" #description>
      <div class="inline-flex items-center gap-1.5">
        <span class="entity-field-description">
          {{ publishStatus }}
        </span>
        <RouterLink
          :to="{
            name: 'SinglePageEditor',
            query: { name: singlePage.page.metadata.name },
          }"
          :aria-label="$t('core.common.tooltips.unpublished_content_tip')"
          class="focus-visible:ring-ring rounded-base inline-flex transition-all hover:brightness-95 focus-visible:ring-2 focus-visible:outline-hidden"
        >
          <VTag
            color="info"
            variant="soft"
            dot
            :title="$t('core.common.tooltips.unpublished_content_tip')"
          >
            {{ $t("core.common.status.unpublished_changes") }}
          </VTag>
        </RouterLink>
      </div>
    </template>
  </VEntityField>
</template>
