<script lang="ts" setup>
import type { ListedPost, Post } from "@halo-dev/api-client";
import {
  consoleApiClient,
  coreApiClient,
  GetThumbnailByUriSizeEnum,
} from "@halo-dev/api-client";
import {
  Dialog,
  IconAddCircle,
  IconDeleteBin,
  IconHistoryLine,
  Toast,
  VActionBar,
  VButton,
  VCard,
  VDropdownItem,
  VEmpty,
  VEntity,
  VEntityContainer,
  VEntityField,
  VListToolbar,
  VLoading,
  VPageShell,
  VPageHeader,
  VPagination,
  VSpace,
  VStatusDot,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { useQuery } from "@tanstack/vue-query";
import { useRouteQuery } from "@vueuse/router";
import { chunk } from "es-toolkit";
import { computed, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import PostContributorList from "@/components/user/PostContributorList.vue";
import PostTag from "./tags/components/PostTag.vue";

const { t } = useI18n();

const selectedPostNames = ref<string[]>([]);
const canManagePosts = computed(() =>
  utils.permission.has(["system:posts:manage"])
);

const page = useRouteQuery<number>("page", 1, {
  transform: Number,
});
const size = useRouteQuery<number>("size", 20, {
  transform: Number,
});
const keyword = useRouteQuery<string>("keyword", "");
const total = ref(0);

const {
  data: posts,
  isLoading,
  isFetching,
  refetch,
} = useQuery<ListedPost[]>({
  queryKey: ["deleted-posts", page, size, keyword],
  queryFn: async () => {
    const { data } = await consoleApiClient.content.post.listPosts({
      labelSelector: [`content.halo.run/deleted=true`],
      page: page.value,
      size: size.value,
      keyword: keyword.value,
    });

    total.value = data.total;

    return data.items;
  },
  refetchInterval: (data) => {
    const deletingPosts = data?.some(
      (post) =>
        !!post.post.metadata.deletionTimestamp || !post.post.spec.deleted
    );
    return deletingPosts ? 1000 : false;
  },
});

const checkSelection = (post: Post) => {
  return selectedPostNames.value.includes(post.metadata.name);
};

const allPostsSelected = computed(
  () =>
    Boolean(posts.value?.length) &&
    selectedPostNames.value.length >= (posts.value?.length || 0)
);

watch(
  () => posts.value,
  (items) => {
    if (!items || !selectedPostNames.value.length) {
      return;
    }

    const visibleNames = new Set(items.map((item) => item.post.metadata.name));
    const next = selectedPostNames.value.filter((name) =>
      visibleNames.has(name)
    );

    if (next.length !== selectedPostNames.value.length) {
      selectedPostNames.value = next;
    }
  }
);

const handleSelectAllChange = (checked: boolean) => {
  if (checked) {
    selectedPostNames.value =
      posts.value?.map((post) => {
        return post.post.metadata.name;
      }) || [];
  } else {
    selectedPostNames.value = [];
  }
};

const handleDeletePermanently = async (post: Post) => {
  Dialog.warning({
    title: t("core.deleted_post.operations.delete.title"),
    description: t("core.deleted_post.operations.delete.description"),
    confirmType: "danger",
    onConfirm: async () => {
      await coreApiClient.content.post.deletePost({
        name: post.metadata.name,
      });
      await refetch();

      Toast.success(t("core.common.toast.delete_success"));
    },
  });
};

const handleDeletePermanentlyInBatch = async () => {
  Dialog.warning({
    title: t("core.deleted_post.operations.delete_in_batch.title"),
    description: t("core.deleted_post.operations.delete_in_batch.description"),
    confirmType: "danger",
    onConfirm: async () => {
      const chunks = chunk(selectedPostNames.value, 5);

      for (const chunk of chunks) {
        await Promise.all(
          chunk.map((name) => {
            return coreApiClient.content.post.deletePost({
              name,
            });
          })
        );
      }

      await refetch();
      selectedPostNames.value = [];

      Toast.success(t("core.common.toast.delete_success"));
    },
  });
};

const handleRecovery = async (post: Post) => {
  Dialog.warning({
    title: t("core.deleted_post.operations.recovery.title"),
    description: t("core.deleted_post.operations.recovery.description"),
    onConfirm: async () => {
      await coreApiClient.content.post.patchPost({
        name: post.metadata.name,
        jsonPatchInner: [
          {
            op: "add",
            path: "/spec/deleted",
            value: false,
          },
        ],
      });

      await refetch();

      Toast.success(t("core.common.toast.recovery_success"));
    },
  });
};

const handleRecoveryInBatch = async () => {
  Dialog.warning({
    title: t("core.deleted_post.operations.recovery_in_batch.title"),
    description: t(
      "core.deleted_post.operations.recovery_in_batch.description"
    ),
    onConfirm: async () => {
      const chunks = chunk(selectedPostNames.value, 5);

      for (const chunk of chunks) {
        await Promise.all(
          chunk.map((name) => {
            const isPostExist = posts.value?.some(
              (item) => item.post.metadata.name === name
            );

            if (!isPostExist) {
              return Promise.resolve();
            }

            return coreApiClient.content.post.patchPost({
              name: name,
              jsonPatchInner: [
                {
                  op: "add",
                  path: "/spec/deleted",
                  value: false,
                },
              ],
            });
          })
        );
      }

      await refetch();
      selectedPostNames.value = [];

      Toast.success(t("core.common.toast.recovery_success"));
    },
  });
};

watch(
  () => keyword.value,
  () => {
    page.value = 1;
  }
);
</script>
<template>
  <VPageShell>
    <template #header>
      <VPageHeader :title="$t('core.deleted_post.title')">
        <template #icon>
          <IconDeleteBin class="text-success-strong" />
        </template>
        <template #actions>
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
        </template>
      </VPageHeader>
    </template>

    <VCard flush>
      <template #toolbar>
        <VListToolbar
          :selectable="canManagePosts"
          :selected-count="selectedPostNames.length"
          :item-count="posts?.length || 0"
          :refreshing="isFetching"
          @select-all-change="handleSelectAllChange"
          @refresh="refetch"
        >
          <template #search>
            <SearchInput v-model="keyword" />
          </template>
        </VListToolbar>
      </template>

      <VLoading v-if="isLoading" />

      <Transition v-else-if="!posts?.length" appear name="fade">
        <VEmpty
          :message="$t('core.deleted_post.empty.message')"
          :title="$t('core.deleted_post.empty.title')"
        >
          <template #actions>
            <VSpace>
              <VButton :route="{ name: 'Posts' }" color="primary">
                {{ $t("core.common.buttons.back") }}
              </VButton>
              <VButton @click="refetch">
                {{ $t("core.common.buttons.refresh") }}
              </VButton>
            </VSpace>
          </template>
        </VEmpty>
      </Transition>

      <Transition v-else appear name="fade">
        <VEntityContainer>
          <VEntity
            v-for="post in posts"
            :key="post.post.metadata.name"
            :is-selected="checkSelection(post.post)"
          >
            <template
              v-if="utils.permission.has(['system:posts:manage'])"
              #checkbox
            >
              <input
                v-model="selectedPostNames"
                :value="post.post.metadata.name"
                name="post-checkbox"
                type="checkbox"
              />
            </template>
            <template #start>
              <VEntityField v-if="post.post.spec.cover">
                <template #description>
                  <div
                    class="relative aspect-[3/2] w-20 overflow-hidden rounded-md"
                  >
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
              <VEntityField :title="post.post.spec.title" max-width="30rem">
                <template #description>
                  <div class="flex flex-col gap-1.5">
                    <VSpace wrap :spacing="[10, 4]">
                      <p
                        v-if="post.categories.length"
                        class="text-foreground-muted inline-flex flex-wrap gap-1 text-xs"
                      >
                        {{ $t("core.post.list.fields.categories") }}
                        <span
                          v-for="(category, categoryIndex) in post.categories"
                          :key="categoryIndex"
                          class="hover:text-foreground cursor-pointer"
                        >
                          {{ category.spec.displayName }}
                        </span>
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
                    </VSpace>
                    <VSpace v-if="post.tags.length" wrap>
                      <PostTag
                        v-for="(tag, tagIndex) in post.tags"
                        :key="tagIndex"
                        :tag="tag"
                        route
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
                  />
                </template>
              </VEntityField>
              <VEntityField v-if="!post?.post?.spec.deleted">
                <template #description>
                  <VStatusDot
                    :label="$t('core.common.tooltips.recovering')"
                    state="processing"
                  />
                </template>
              </VEntityField>
              <VEntityField v-if="post?.post?.metadata.deletionTimestamp">
                <template #description>
                  <VStatusDot
                    :label="$t('core.common.status.deleting')"
                    state="warning"
                    animate
                  />
                </template>
              </VEntityField>
              <VEntityField
                v-if="post.post.spec.publishTime"
                v-tooltip="utils.date.format(post.post.spec.publishTime)"
                :description="utils.date.timeAgo(post.post.spec.publishTime)"
              >
              </VEntityField>
            </template>
            <template
              v-if="utils.permission.has(['system:posts:manage'])"
              #dropdownItems
            >
              <VDropdownItem
                type="danger"
                @click="handleDeletePermanently(post.post)"
              >
                {{ $t("core.common.buttons.delete_permanently") }}
              </VDropdownItem>
              <VDropdownItem @click="handleRecovery(post.post)">
                {{ $t("core.common.buttons.restore") }}
              </VDropdownItem>
            </template>
          </VEntity>
        </VEntityContainer>
      </Transition>

      <template #footer>
        <VPagination
          v-model:page="page"
          v-model:size="size"
          :total="total"
          :size-options="[20, 30, 50, 100]"
        />
      </template>
    </VCard>
  </VPageShell>

  <VActionBar
    :open="canManagePosts && selectedPostNames.length > 0"
    :count="selectedPostNames.length"
    :all-selected="allPostsSelected"
    @toggle-select-all="handleSelectAllChange(!allPostsSelected)"
    @close="selectedPostNames = []"
  >
    <VButton color="primary" variant="soft" @click="handleRecoveryInBatch">
      <template #icon>
        <IconHistoryLine />
      </template>
      {{ $t("core.common.buttons.restore") }}
    </VButton>
    <VButton
      color="danger"
      variant="ghost"
      @click="handleDeletePermanentlyInBatch"
    >
      <template #icon>
        <IconDeleteBin />
      </template>
      {{ $t("core.common.buttons.delete_permanently") }}
    </VButton>
  </VActionBar>
</template>
