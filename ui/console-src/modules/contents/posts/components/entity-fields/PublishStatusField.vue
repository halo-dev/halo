<script lang="ts" setup>
import type { ListedPost } from "@halo-dev/api-client";
import { VEntityField, VStatusDot, VTag } from "@halo-dev/components";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import { postLabels } from "@/constants/labels";

const { t } = useI18n();

const props = withDefaults(
  defineProps<{
    post: ListedPost;
  }>(),
  {}
);

const isPublished = computed(() => {
  return props.post.post.metadata.labels?.[postLabels.PUBLISHED] === "true";
});

const publishStatus = computed(() => {
  return isPublished.value
    ? t("core.post.filters.status.items.published")
    : t("core.post.filters.status.items.draft");
});

const isPublishing = computed(() => {
  const { spec, metadata } = props.post.post;
  return (
    spec.publish &&
    metadata.labels?.[postLabels.PUBLISHED] !== "true" &&
    metadata.labels?.[postLabels.SCHEDULING_PUBLISH] !== "true"
  );
});

const hasUnpublishedChanges = computed(() => {
  return (
    isPublished.value &&
    Boolean(props.post.post.status?.inProgress) &&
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
            name: 'PostEditor',
            query: { name: post.post.metadata.name },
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
