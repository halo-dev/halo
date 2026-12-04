<script lang="ts" setup>
import type { ListedPost } from "@halo-dev/api-client";
import {
  IconExternalLinkLine,
  VButton,
  VEntity,
  VEntityField,
  VSpace,
  VTag,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";
import { postLabels } from "@/constants/labels";

const { t } = useI18n();

const props = defineProps<{
  post: ListedPost;
}>();

const isPublished = computed(() => {
  return props.post.post.metadata.labels?.[postLabels.PUBLISHED] === "true";
});

const previewUrl = computed(() => {
  const { status, metadata } = props.post.post;
  if (isPublished.value) {
    return status?.permalink;
  }
  return `/preview/posts/${metadata.name}`;
});

const datetime = computed(() => {
  return (
    props.post.post.spec.publishTime ||
    props.post.post.metadata.creationTimestamp
  );
});

const commentSubjectRefKey = `content.halo.run/Post/${props.post.post.metadata.name}`;
const commentListVisible = ref(false);

const commentText = computed(() => {
  const { totalComment, approvedComment } = props.post.stats || {};

  let text = t("core.dashboard.widgets.presets.recent_published.comments", {
    comments: totalComment || 0,
  });

  const pendingComments = (totalComment || 0) - (approvedComment || 0);

  if (pendingComments > 0) {
    text += t(
      "core.dashboard.widgets.presets.recent_published.comments-with-pending",
      {
        count: pendingComments,
      }
    );
  }
  return text;
});
</script>

<template>
  <VEntity>
    <template #start>
      <VEntityField
        :title="post.post.spec.title"
        :route="{
          name: 'PostEditor',
          query: { name: post.post.metadata.name },
        }"
      >
        <template v-if="isPublished" #description>
          <VSpace>
            <span class="text-foreground-muted text-xs">
              {{
                $t("core.dashboard.widgets.presets.recent_published.visits", {
                  visits: post.stats.visit || 0,
                })
              }}
            </span>
            <VButton
              size="xs"
              variant="ghost"
              @click="commentListVisible = true"
            >
              {{ commentText }}
            </VButton>
          </VSpace>
          <SubjectQueryCommentListModal
            v-if="commentListVisible"
            :subject-ref-key="commentSubjectRefKey"
            @close="commentListVisible = false"
          />
        </template>
        <template #extra>
          <VSpace>
            <VTag v-if="!isPublished">
              {{ $t("core.post.filters.status.items.draft") }}
            </VTag>
            <a
              v-if="previewUrl"
              target="_blank"
              :href="previewUrl"
              :title="previewUrl"
              :aria-label="$t('core.common.buttons.open_in_new_window')"
              class="focus-visible:ring-ring text-foreground-muted hover:text-foreground rounded-sm opacity-0 transition-all group-focus-within:opacity-100 group-hover:opacity-100 focus-visible:opacity-100 focus-visible:ring-2 focus-visible:outline-hidden"
            >
              <IconExternalLinkLine aria-hidden="true" class="h-3.5 w-3.5" />
            </a>
          </VSpace>
        </template>
      </VEntityField>
    </template>
    <template #end>
      <VEntityField
        v-tooltip="utils.date.format(datetime)"
        :description="utils.date.timeAgo(datetime)"
      ></VEntityField>
    </template>
  </VEntity>
</template>
