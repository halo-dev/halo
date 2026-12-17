<script lang="ts" setup>
import PostTag from "@console/modules/contents/posts/tags/components/PostTag.vue";
import type { ListedPost } from "@halo-dev/api-client";
import { GetThumbnailByUriSizeEnum, ucApiClient } from "@halo-dev/api-client";
import {
  Dialog,
  IconExternalLinkLine,
  IconEye,
  IconEyeOff,
  IconTimerLine,
  Toast,
  VDropdownDivider,
  VDropdownItem,
  VEntity,
  VEntityField,
  VSpace,
  VStatusDot,
  VTag,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { useQueryClient } from "@tanstack/vue-query";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import StatusDotField from "@/components/entity-fields/StatusDotField.vue";
import PostContributorList from "@/components/user/PostContributorList.vue";
import { postLabels } from "@/constants/labels";
import { usePostPublishMutate } from "../composables/use-post-publish-mutate";

const { t } = useI18n();
const queryClient = useQueryClient();

const props = withDefaults(
  defineProps<{
    post: ListedPost;
  }>(),
  {}
);

const externalUrl = computed(() => {
  const { status, metadata } = props.post.post;
  if (metadata.labels?.[postLabels.PUBLISHED] === "true") {
    return status?.permalink;
  }
  return `/preview/posts/${metadata.name}`;
});

const publishStatus = computed(() => {
  const { labels } = props.post.post.metadata;
  return labels?.[postLabels.PUBLISHED] === "true"
    ? t("core.post.filters.status.items.published")
    : t("core.post.filters.status.items.draft");
});

const isPublished = computed(() => {
  const {
    [postLabels.PUBLISHED]: published,
    [postLabels.SCHEDULING_PUBLISH]: schedulingPublish,
  } = props.post.post.metadata.labels || {};
  return published !== "true" && schedulingPublish !== "true";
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
    props.post.post.metadata.labels?.[postLabels.PUBLISHED] === "true" &&
    Boolean(props.post.post.status?.inProgress) &&
    !isPublishing.value
  );
});

const { mutateAsync: postPublishMutate } = usePostPublishMutate();

async function handlePublish() {
  try {
    await postPublishMutate({ name: props.post.post.metadata.name });

    Toast.success(t("core.common.toast.publish_success"));
    queryClient.invalidateQueries({ queryKey: ["my-posts"] });
  } catch (_) {
    Toast.error(t("core.common.toast.publish_failed_and_retry"));
  }
}

function handleUnpublish() {
  Dialog.warning({
    title: t("core.uc_post.operations.cancel_publish.title"),
    description: t("core.uc_post.operations.cancel_publish.description"),
    async onConfirm() {
      await ucApiClient.content.post.unpublishMyPost({
        name: props.post.post.metadata.name,
      });

      Toast.success(t("core.common.toast.cancel_publish_success"));
      queryClient.invalidateQueries({ queryKey: ["my-posts"] });
    },
  });
}

function handleDelete() {
  Dialog.warning({
    title: t("core.uc_post.operations.delete.title"),
    description: t("core.uc_post.operations.delete.description"),
    confirmType: "danger",
    async onConfirm() {
      await ucApiClient.content.post.recycleMyPost({
        name: props.post.post.metadata.name,
      });

      Toast.success(t("core.common.toast.delete_success"));

      queryClient.invalidateQueries({ queryKey: ["my-posts"] });
    },
  });
}
</script>

<template>
  <VEntity>
    <template #start>
      <VEntityField v-if="post.post.spec.cover">
        <template #description>
          <div class="relative aspect-[3/2] w-20 overflow-hidden rounded-md">
            <img
              class="absolute inset-0 size-full object-cover"
              :src="
                utils.attachment.getThumbnailUrl(
                  post.post.spec.cover,
                  GetThumbnailByUriSizeEnum.S
                )
              "
              @error="
                utils.attachment.handleThumbnailError(
                  $event,
                  post.post.spec.cover
                )
              "
            />
          </div>
        </template>
      </VEntityField>
      <VEntityField
        :title="post.post.spec.title"
        :route="{
          name: 'PostEditor',
          query: { name: post.post.metadata.name },
        }"
        max-width="30rem"
      >
        <template #extra>
          <a
            target="_blank"
            :href="externalUrl"
            :aria-label="$t('core.common.buttons.open_in_new_window')"
            class="focus-visible:ring-ring text-foreground-secondary hover:text-foreground rounded-sm opacity-0 transition-all group-focus-within:opacity-100 group-hover:opacity-100 focus-visible:opacity-100 focus-visible:ring-2 focus-visible:outline-hidden"
          >
            <IconExternalLinkLine aria-hidden="true" class="h-3.5 w-3.5" />
          </a>
        </template>
        <template #description>
          <div class="flex flex-col gap-1.5">
            <VSpace wrap :spacing="[10, 4]">
              <p
                v-if="post.categories.length"
                class="text-foreground-muted inline-flex flex-wrap gap-1 text-xs"
              >
                {{ $t("core.post.list.fields.categories") }}
                <a
                  v-for="(category, categoryIndex) in post.categories"
                  :key="categoryIndex"
                  :href="category.status?.permalink"
                  :title="category.status?.permalink"
                  target="_blank"
                  class="hover:text-foreground cursor-pointer rounded-xs"
                >
                  {{ category.spec.displayName }}
                </a>
              </p>
              <span class="text-foreground-muted text-xs">
                {{
                  $t("core.post.list.fields.visits", {
                    visits: post.stats.visit,
                  })
                }}
              </span>
              <span class="text-foreground-muted text-xs">
                {{
                  $t("core.post.list.fields.comments", {
                    comments: post.stats.totalComment || 0,
                  })
                }}
              </span>
              <span
                v-if="post.post.spec.pinned"
                class="text-foreground-muted text-xs"
              >
                {{ $t("core.post.list.fields.pinned") }}
              </span>
            </VSpace>
            <VSpace v-if="post.tags.length" wrap>
              <PostTag
                v-for="(tag, tagIndex) in post.tags"
                :key="tagIndex"
                :tag="tag"
                :route="false"
              ></PostTag>
            </VSpace>
          </div>
        </template>
      </VEntityField>
    </template>
    <template #end>
      <VEntityField>
        <template #description>
          <PostContributorList
            :owner="post.owner"
            :contributors="post.contributors"
            :allow-view-user-detail="false"
          />
        </template>
      </VEntityField>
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
      <VEntityField>
        <template #description>
          <IconEye
            v-if="post.post.spec.visible === 'PUBLIC'"
            v-tooltip="$t('core.post.filters.visible.items.public')"
            class="hover:text-primary-strong cursor-pointer text-sm transition-all"
          />
          <IconEyeOff
            v-if="post.post.spec.visible === 'PRIVATE'"
            v-tooltip="$t('core.post.filters.visible.items.private')"
            class="hover:text-primary-strong cursor-pointer text-sm transition-all"
          />
        </template>
      </VEntityField>
      <StatusDotField
        v-if="props.post.post.spec.deleted"
        :label="$t('core.common.status.deleting')"
        color="warning"
        animate
      />
      <VEntityField v-if="post.post.spec.publishTime">
        <template #description>
          <div class="inline-flex items-center space-x-2">
            <span
              v-tooltip="utils.date.format(post.post.spec.publishTime)"
              class="entity-field-description"
            >
              {{ utils.date.timeAgo(post.post.spec.publishTime) }}
            </span>
            <IconTimerLine
              v-if="
                post.post.metadata.labels?.[postLabels.SCHEDULING_PUBLISH] ===
                'true'
              "
              v-tooltip="$t('core.post.list.fields.schedule_publish.tooltip')"
              class="text-sm"
            />
          </div>
        </template>
      </VEntityField>
    </template>
    <template #dropdownItems>
      <HasPermission v-if="isPublished" :permissions="['uc:posts:publish']">
        <VDropdownItem @click="handlePublish">
          {{ $t("core.common.buttons.publish") }}
        </VDropdownItem>
      </HasPermission>
      <VDropdownItem
        @click="
          $router.push({
            name: 'PostEditor',
            query: { name: post.post.metadata.name },
          })
        "
      >
        {{ $t("core.common.buttons.edit") }}
      </VDropdownItem>
      <HasPermission v-if="!isPublished" :permissions="['uc:posts:publish']">
        <VDropdownItem type="danger" @click="handleUnpublish">
          {{ $t("core.common.buttons.cancel_publish") }}
        </VDropdownItem>
      </HasPermission>
      <HasPermission :permissions="['uc:posts:recycle']">
        <VDropdownDivider />
        <VDropdownItem type="danger" @click="handleDelete">
          {{ $t("core.common.buttons.delete") }}
        </VDropdownItem>
      </HasPermission>
    </template>
  </VEntity>
</template>
