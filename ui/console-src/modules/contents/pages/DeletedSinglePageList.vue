<script lang="ts" setup>
import type { ListedSinglePage, SinglePage } from "@halo-dev/api-client";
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
  IconRefreshLine,
  Toast,
  VActionBar,
  VButton,
  VCard,
  VDropdownItem,
  VEmpty,
  VEntity,
  VEntityContainer,
  VEntityField,
  VLoading,
  VPageShell,
  VPageHeader,
  VPagination,
  VSpace,
  VStatusDot,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { useQuery } from "@tanstack/vue-query";
import { ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import PostContributorList from "@/components/user/PostContributorList.vue";

const { t } = useI18n();

const selectedPageNames = ref<string[]>([]);
const checkedAll = ref(false);
const keyword = ref("");

const page = ref(1);
const size = ref(20);
const total = ref(0);

const {
  data: singlePages,
  isLoading,
  isFetching,
  refetch,
} = useQuery<ListedSinglePage[]>({
  queryKey: ["deleted-singlePages", page, size, keyword],
  queryFn: async () => {
    const { data } = await consoleApiClient.content.singlePage.listSinglePages({
      labelSelector: [`content.halo.run/deleted=true`],
      page: page.value,
      size: size.value,
      keyword: keyword.value,
    });

    total.value = data.total;

    return data.items;
  },
  refetchInterval(data) {
    const deletedSinglePages = data?.filter(
      (singlePage) =>
        !!singlePage.page.metadata.deletionTimestamp ||
        !singlePage.page.spec.deleted
    );
    return deletedSinglePages?.length ? 1000 : false;
  },
});

const checkSelection = (singlePage: SinglePage) => {
  return selectedPageNames.value.includes(singlePage.metadata.name);
};

const handleCheckAllChange = (e: Event) => {
  const { checked } = e.target as HTMLInputElement;

  if (checked) {
    selectedPageNames.value =
      singlePages.value?.map((singlePage) => {
        return singlePage.page.metadata.name;
      }) || [];
  } else {
    selectedPageNames.value = [];
  }
};

const handleDeletePermanently = async (singlePage: SinglePage) => {
  Dialog.warning({
    title: t("core.deleted_page.operations.delete.title"),
    description: t("core.deleted_page.operations.delete.description"),
    confirmType: "danger",
    onConfirm: async () => {
      await coreApiClient.content.singlePage.deleteSinglePage({
        name: singlePage.metadata.name,
      });
      await refetch();

      Toast.success(t("core.common.toast.delete_success"));
    },
  });
};

const handleDeletePermanentlyInBatch = async () => {
  Dialog.warning({
    title: t("core.deleted_page.operations.delete_in_batch.title"),
    description: t("core.deleted_page.operations.delete_in_batch.description"),
    confirmType: "danger",
    onConfirm: async () => {
      await Promise.all(
        selectedPageNames.value.map((name) => {
          return coreApiClient.content.singlePage.deleteSinglePage({
            name,
          });
        })
      );
      await refetch();
      selectedPageNames.value = [];

      Toast.success(t("core.common.toast.delete_success"));
    },
  });
};

const handleRecovery = async (singlePage: SinglePage) => {
  Dialog.warning({
    title: t("core.deleted_page.operations.recovery.title"),
    description: t("core.deleted_page.operations.recovery.description"),
    onConfirm: async () => {
      await coreApiClient.content.singlePage.patchSinglePage({
        name: singlePage.metadata.name,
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
    title: t("core.deleted_page.operations.recovery_in_batch.title"),
    description: t(
      "core.deleted_page.operations.recovery_in_batch.description"
    ),
    onConfirm: async () => {
      await Promise.all(
        selectedPageNames.value.map((name) => {
          const singlePage = singlePages.value?.find(
            (item) => item.page.metadata.name === name
          )?.page;

          if (!singlePage) {
            return Promise.resolve();
          }

          return coreApiClient.content.singlePage.patchSinglePage({
            name: singlePage.metadata.name,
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
      await refetch();
      selectedPageNames.value = [];

      Toast.success(t("core.common.toast.recovery_success"));
    },
  });
};

watch(selectedPageNames, (newValue) => {
  checkedAll.value = newValue.length === singlePages.value?.length;
});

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
      <VPageHeader :title="$t('core.deleted_page.title')">
        <template #icon>
          <IconDeleteBin class="text-success-strong" />
        </template>
        <template #actions>
          <VButton :route="{ name: 'SinglePages' }" size="sm">
            {{ $t("core.common.buttons.back") }}
          </VButton>
          <VButton
            v-permission="['system:singlepages:manage']"
            :route="{ name: 'SinglePageEditor' }"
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
        <div
          class="relative flex flex-col flex-wrap items-start gap-4 sm:flex-row sm:items-center"
        >
          <div
            v-permission="['system:singlepages:manage']"
            class="hidden items-center sm:flex"
          >
            <input
              v-model="checkedAll"
              type="checkbox"
              @change="handleCheckAllChange"
            />
          </div>
          <div class="flex w-full flex-1 items-center sm:w-auto">
            <SearchInput v-model="keyword" />
          </div>
          <VButton
            :label="$t('core.common.buttons.refresh')"
            variant="ghost"
            size="sm"
            @click="refetch()"
          >
            <template #icon>
              <IconRefreshLine :class="{ 'animate-spin': isFetching }" />
            </template>
          </VButton>
        </div>
      </template>
      <VLoading v-if="isLoading" />
      <Transition v-else-if="!singlePages?.length" appear name="fade">
        <VEmpty
          :message="$t('core.deleted_page.empty.message')"
          :title="$t('core.deleted_page.empty.title')"
        >
          <template #actions>
            <VSpace>
              <VButton
                v-permission="['system:singlepages:view']"
                :route="{ name: 'SinglePages' }"
                color="primary"
              >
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
            v-for="singlePage in singlePages"
            :key="singlePage.page.metadata.name"
            :is-selected="checkSelection(singlePage.page)"
          >
            <template
              v-if="utils.permission.has(['system:singlepages:manage'])"
              #checkbox
            >
              <input
                v-model="selectedPageNames"
                :value="singlePage.page.metadata.name"
                type="checkbox"
              />
            </template>
            <template #start>
              <VEntityField v-if="singlePage.page.spec.cover">
                <template #description>
                  <div
                    class="relative aspect-[3/2] w-20 overflow-hidden rounded-md"
                  >
                    <img
                      class="absolute inset-0 size-full object-cover"
                      :src="
                        utils.attachment.getThumbnailUrl(
                          singlePage.page.spec.cover,
                          GetThumbnailByUriSizeEnum.S
                        )
                      "
                      @error="
                        utils.attachment.handleThumbnailError(
                          $event,
                          singlePage.page.spec.cover
                        )
                      "
                    />
                  </div>
                </template>
              </VEntityField>
              <VEntityField
                :title="singlePage.page.spec.title"
                max-width="30rem"
              >
                <template #description>
                  <VSpace>
                    <span class="text-foreground-muted text-xs">
                      {{
                        $t("core.page.list.fields.visits", {
                          visits: singlePage.stats.visit || 0,
                        })
                      }}
                    </span>
                    <span class="text-foreground-muted text-xs">
                      {{
                        $t("core.page.list.fields.comments", {
                          comments: singlePage.stats.totalComment || 0,
                        })
                      }}
                    </span>
                  </VSpace>
                </template>
              </VEntityField>
            </template>
            <template #end>
              <VEntityField>
                <template #description>
                  <PostContributorList
                    :owner="singlePage.owner"
                    :contributors="singlePage.contributors"
                  />
                </template>
              </VEntityField>
              <VEntityField v-if="!singlePage?.page?.spec.deleted">
                <template #description>
                  <VStatusDot
                    :label="$t('core.common.tooltips.recovering')"
                    state="processing"
                  />
                </template>
              </VEntityField>
              <VEntityField v-if="singlePage?.page?.metadata.deletionTimestamp">
                <template #description>
                  <VStatusDot
                    :label="$t('core.common.status.deleting')"
                    state="warning"
                    animate
                  />
                </template>
              </VEntityField>
              <VEntityField
                v-if="singlePage.page.spec.publishTime"
                v-tooltip="utils.date.format(singlePage.page.spec.publishTime)"
                :description="
                  utils.date.timeAgo(singlePage.page.spec.publishTime)
                "
              >
              </VEntityField>
            </template>
            <template
              v-if="utils.permission.has(['system:singlepages:manage'])"
              #dropdownItems
            >
              <VDropdownItem
                type="danger"
                @click="handleDeletePermanently(singlePage.page)"
              >
                {{ $t("core.common.buttons.delete_permanently") }}
              </VDropdownItem>
              <VDropdownItem @click="handleRecovery(singlePage.page)">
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
    :open="selectedPageNames.length > 0"
    :count="selectedPageNames.length"
    @close="selectedPageNames = []"
  >
    <VButton
      color="primary"
      variant="solid"
      shape="circle"
      :label="$t('core.common.buttons.restore')"
      @click="handleRecoveryInBatch"
    >
      <template #icon>
        <IconHistoryLine />
      </template>
    </VButton>
    <VButton
      color="danger"
      variant="soft"
      shape="circle"
      :label="$t('core.common.buttons.delete_permanently')"
      @click="handleDeletePermanentlyInBatch"
    >
      <template #icon>
        <IconDeleteBin />
      </template>
    </VButton>
  </VActionBar>
</template>
