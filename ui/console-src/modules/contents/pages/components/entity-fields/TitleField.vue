<script lang="ts" setup>
import type { ListedSinglePage } from "@halo-dev/api-client";
import {
  IconExternalLinkLine,
  VEntityField,
  VSpace,
  VStatusDot,
} from "@halo-dev/components";
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";
import { singlePageLabels } from "@/constants/labels";

const props = withDefaults(
  defineProps<{
    singlePage: ListedSinglePage;
  }>(),
  {}
);

const { t } = useI18n();

const externalUrl = computed(() => {
  const { metadata, status } = props.singlePage.page;
  if (metadata.labels?.[singlePageLabels.PUBLISHED] === "true") {
    return status?.permalink;
  }
  return `/preview/singlepages/${metadata.name}`;
});

const commentSubjectRefKey = `content.halo.run/SinglePage/${props.singlePage.page.metadata.name}`;
const commentListVisible = ref(false);

const commentText = computed(() => {
  const { totalComment, approvedComment } = props.singlePage.stats || {};

  let text = t("core.page.list.fields.comments", {
    comments: totalComment || 0,
  });

  const pendingComments = (totalComment || 0) - (approvedComment || 0);

  if (pendingComments > 0) {
    text += t("core.page.list.fields.comments-with-pending", {
      count: pendingComments,
    });
  }
  return text;
});
</script>

<template>
  <VEntityField
    :title="singlePage.page.spec.title"
    :route="{
      name: 'SinglePageEditor',
      query: { name: singlePage.page.metadata.name },
    }"
    max-width="30rem"
  >
    <template #extra>
      <VSpace>
        <RouterLink
          v-if="singlePage.page.status?.inProgress"
          v-tooltip="$t('core.common.tooltips.unpublished_content_tip')"
          :to="{
            name: 'SinglePageEditor',
            query: { name: singlePage.page.metadata.name },
          }"
          class="flex items-center rounded-full"
        >
          <VStatusDot
            color="info"
            animate
            :label="$t('core.common.tooltips.unpublished_content_tip')"
          />
        </RouterLink>
        <a
          target="_blank"
          :href="externalUrl"
          :aria-label="$t('core.common.buttons.open_in_new_window')"
          class="focus-visible:ring-ring text-foreground-muted hover:text-foreground rounded-sm opacity-0 transition-all group-focus-within:opacity-100 group-hover:opacity-100 focus-visible:opacity-100 focus-visible:ring-2 focus-visible:outline-hidden"
        >
          <IconExternalLinkLine aria-hidden="true" class="h-3.5 w-3.5" />
        </a>
      </VSpace>
    </template>
    <template #description>
      <div class="flex w-full flex-col gap-1">
        <VSpace class="w-full">
          <span class="text-foreground-muted text-xs">
            {{
              $t("core.page.list.fields.visits", {
                visits: singlePage.stats.visit || 0,
              })
            }}
          </span>
          <button
            type="button"
            class="text-foreground-muted hover:text-foreground cursor-pointer rounded-xs text-xs hover:underline"
            @click="commentListVisible = true"
          >
            {{ commentText }}
          </button>
        </VSpace>
      </div>

      <SubjectQueryCommentListModal
        v-if="commentListVisible"
        :subject-ref-key="commentSubjectRefKey"
        @close="commentListVisible = false"
      />
    </template>
  </VEntityField>
</template>
