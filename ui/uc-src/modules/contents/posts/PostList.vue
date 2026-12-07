<script lang="ts" setup>
import { ucApiClient } from "@halo-dev/api-client";
import {
  IconAddCircle,
  IconBookRead,
  VButton,
  VCard,
  VEmpty,
  VEntityContainer,
  VFilterDropdown,
  VListToolbar,
  VLoading,
  VPageShell,
  VPageHeader,
  VPagination,
  VSpace,
} from "@halo-dev/components";
import { useQuery } from "@tanstack/vue-query";
import { useRouteQuery } from "@vueuse/router";
import { computed, watch } from "vue";
import { useI18n } from "vue-i18n";
import { postLabels } from "@/constants/labels";
import PostListItem from "./components/PostListItem.vue";

type PostPublishPhase = "DRAFT" | "PENDING_APPROVAL" | "PUBLISHED" | "FAILED";

const { t } = useI18n();

const page = useRouteQuery<number>("page", 1, {
  transform: Number,
});
const size = useRouteQuery<number>("size", 20, {
  transform: Number,
});
const keyword = useRouteQuery<string>("keyword", "");

const selectedPublishPhase = useRouteQuery<PostPublishPhase | undefined>(
  "status"
);

const publishPhaseLabels = computed<Record<PostPublishPhase, string>>(() => ({
  DRAFT: t("core.post.filters.status.items.draft"),
  PENDING_APPROVAL: t("core.uc_post.filters.status.items.pending_approval"),
  PUBLISHED: t("core.post.filters.status.items.published"),
  FAILED: t("core.uc_post.filters.status.items.failed"),
}));

const publishPhaseOptions = computed(() => [
  {
    label: publishPhaseLabels.value.PUBLISHED,
    value: "PUBLISHED",
  },
  {
    label: publishPhaseLabels.value.DRAFT,
    value: "DRAFT",
  },
]);

const selectedPublishPhaseLabel = computed(() =>
  selectedPublishPhase.value
    ? publishPhaseLabels.value[selectedPublishPhase.value]
    : undefined
);

const hasActiveFilters = computed(
  () => !!selectedPublishPhase.value || !!keyword.value.trim()
);

function resetFilters() {
  selectedPublishPhase.value = undefined;
  keyword.value = "";
}

watch(
  () => [selectedPublishPhase.value, keyword.value],
  () => {
    page.value = 1;
  }
);

const {
  data: posts,
  isLoading,
  isFetching,
  refetch,
} = useQuery({
  queryKey: ["my-posts", page, size, keyword, selectedPublishPhase],
  queryFn: async () => {
    const labelSelector: string[] = ["content.halo.run/deleted=false"];
    const { data } = await ucApiClient.content.post.listMyPosts({
      labelSelector,
      page: page.value,
      size: size.value,
      keyword: keyword.value,
      publishPhase: selectedPublishPhase.value,
    });
    return data;
  },
  onSuccess(data) {
    page.value = data.page;
    size.value = data.size;
  },
  refetchInterval: (data) => {
    const hasDeletingPosts = data?.items.some((post) => post.post.spec.deleted);

    if (hasDeletingPosts) {
      return 1000;
    }

    const hasPublishingPost = data?.items.some((post) => {
      const { spec, metadata } = post.post;
      return (
        metadata.labels?.[postLabels.PUBLISHED] !== spec.publish + "" &&
        metadata.labels?.[postLabels.SCHEDULING_PUBLISH] !== "true"
      );
    });

    if (hasPublishingPost) {
      return 1000;
    }

    const hasCancelingPublishPost = data?.items.some((post) => {
      const { spec, metadata } = post.post;
      return (
        !spec.publish &&
        (metadata.labels?.[postLabels.PUBLISHED] === "true" ||
          metadata.labels?.[postLabels.SCHEDULING_PUBLISH] === "true")
      );
    });

    return hasCancelingPublishPost ? 1000 : false;
  },
});
</script>

<template>
  <VPageShell>
    <template #header>
      <VPageHeader :title="$t('core.uc_post.title')">
        <template #icon>
          <IconBookRead />
        </template>
        <template #actions>
          <VButton :route="{ name: 'PostEditor' }" color="primary">
            <template #icon>
              <IconAddCircle />
            </template>
            {{ $t("core.common.buttons.new") }}
          </VButton>
        </template>
      </VPageHeader>
    </template>

    <VCard flush>
      <template #toolbar>
        <VListToolbar
          :selectable="false"
          :refreshing="isFetching"
          @clear-filters="resetFilters"
          @refresh="refetch"
        >
          <template #search>
            <SearchInput v-model="keyword" />
          </template>
          <template #filters>
            <VFilterDropdown
              v-model="selectedPublishPhase"
              :label="$t('core.common.filters.labels.status')"
              :selected-label="selectedPublishPhaseLabel"
              show-clear-option
              :clear-label="$t('core.common.filters.item_labels.all')"
              :options="publishPhaseOptions"
            />
          </template>
        </VListToolbar>
      </template>
      <VLoading v-if="isLoading" />
      <Transition v-else-if="!posts?.items.length" appear name="fade">
        <VEmpty
          :message="
            hasActiveFilters
              ? $t('core.post.empty.filtered.message')
              : $t('core.post.empty.message')
          "
          :title="
            hasActiveFilters
              ? $t('core.post.empty.filtered.title')
              : $t('core.post.empty.title')
          "
        >
          <template #actions>
            <VButton
              v-if="hasActiveFilters"
              color="primary"
              @click="resetFilters"
            >
              {{ $t("core.post.empty.clear_filters") }}
            </VButton>
            <VSpace v-else>
              <VButton
                v-permission="['system:posts:manage']"
                :route="{ name: 'PostEditor' }"
                color="primary"
              >
                <template #icon>
                  <IconAddCircle />
                </template>
                {{ $t("core.common.buttons.new") }}
              </VButton>
              <VButton @click="refetch()">
                {{ $t("core.common.buttons.refresh") }}
              </VButton>
            </VSpace>
          </template>
        </VEmpty>
      </Transition>
      <Transition v-else appear name="fade">
        <VEntityContainer>
          <PostListItem
            v-for="post in posts.items"
            :key="post.post.metadata.name"
            :post="post"
          />
        </VEntityContainer>
      </Transition>

      <template #footer>
        <VPagination
          v-model:page="page"
          v-model:size="size"
          :total="posts?.total || 0"
          :size-options="[20, 30, 50, 100]"
        />
      </template>
    </VCard>
  </VPageShell>
</template>
