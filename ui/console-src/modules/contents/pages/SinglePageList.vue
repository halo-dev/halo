<script lang="ts" setup>
import BatchOperationItems from "@console/components/batch-operations/BatchOperationItems.vue";
import { useBatchOperationExtensionPoint } from "@console/composables/use-batch-operation-extension-point";
import type {
  ListedSinglePage,
  SinglePage,
  SinglePageStatusCounts,
} from "@halo-dev/api-client";
import { consoleApiClient, coreApiClient } from "@halo-dev/api-client";
import {
  Dialog,
  IconAddCircle,
  IconArrowLeft,
  IconArrowRight,
  IconDeleteBin,
  IconPages,
  Toast,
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
  VSegmentedControl,
  VSpace,
  type SegmentedControlOption,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { useQuery } from "@tanstack/vue-query";
import { useDebounce } from "@vueuse/core";
import { useRouteQuery } from "@vueuse/router";
import type { Ref } from "vue";
import { computed, provide, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import UserFilterDropdown from "@/components/filter/UserFilterDropdown.vue";
import { singlePageLabels } from "@/constants/labels";
import SinglePageListItem from "./components/SinglePageListItem.vue";
import SinglePageSettingModal from "./components/SinglePageSettingModal.vue";

const { t } = useI18n();

const settingModal = ref(false);
const selectedSinglePage = ref<SinglePage>();
const selectedPageNames = ref<string[]>([]);
const canManageSinglePages = computed(() =>
  utils.permission.has(["system:singlepages:manage"])
);

provide<Ref<string[]>>("selectedPageNames", selectedPageNames);

// Filters
const page = useRouteQuery<number>("page", 1, {
  transform: Number,
});
const size = useRouteQuery<number>("size", 20, {
  transform: Number,
});
const selectedVisible = useRouteQuery<
  "PUBLIC" | "INTERNAL" | "PRIVATE" | undefined
>("visible");
type SinglePagePublishStatus = "published" | "draft";

const publishStatusQuery = useRouteQuery<string | undefined>("status");
const selectedPublishStatus = computed<SinglePagePublishStatus | undefined>({
  get: () => {
    const value = publishStatusQuery.value;

    if (!value) {
      return undefined;
    }

    if (value === "published" || value === "draft") {
      return value;
    }

    // Keep old bookmarked URLs working. The status query used to store the
    // published label value directly.
    if (
      value === "true" ||
      value.includes(`${singlePageLabels.PUBLISHED}=true`)
    ) {
      return "published";
    }

    if (
      value === "false" ||
      value.includes(`${singlePageLabels.PUBLISHED}=false`)
    ) {
      return "draft";
    }

    return undefined;
  },
  set: (value) => {
    publishStatusQuery.value = value;
  },
});
const selectedSort = useRouteQuery<string | undefined>("sort");
const selectedContributor = useRouteQuery<string | undefined>("contributor");
const keyword = useRouteQuery<string>("keyword", "");
const debouncedKeyword = useDebounce(keyword, 300);

const selectedStatusTab = computed({
  get: () => selectedPublishStatus.value ?? "all",
  set: (value: string | number) => {
    selectedPublishStatus.value =
      value === "all" ? undefined : (value as SinglePagePublishStatus);
  },
});
const total = ref(0);
const hasNext = ref(false);
const hasPrevious = ref(false);

const sortOptions = computed(() => [
  {
    label: t("core.page.filters.sort.items.publish_time_desc"),
    value: "publishTime,desc",
  },
  {
    label: t("core.page.filters.sort.items.publish_time_asc"),
    value: "publishTime,asc",
  },
  {
    label: t("core.page.filters.sort.items.create_time_desc"),
    value: "creationTimestamp,desc",
  },
  {
    label: t("core.page.filters.sort.items.create_time_asc"),
    value: "creationTimestamp,asc",
  },
]);

watch(
  () => [
    selectedContributor.value,
    selectedVisible.value,
    selectedPublishStatus.value,
    selectedSort.value,
    keyword.value,
  ],
  () => {
    page.value = 1;
  }
);

const {
  data: singlePages,
  isLoading,
  isFetching,
  refetch,
} = useQuery<ListedSinglePage[]>({
  queryKey: [
    "singlePages",
    selectedContributor,
    selectedPublishStatus,
    page,
    size,
    selectedVisible,
    selectedSort,
    keyword,
  ],
  queryFn: async () => {
    let contributors: string[] | undefined;
    const labelSelector: string[] = [`${singlePageLabels.DELETED}=false`];

    if (selectedContributor.value) {
      contributors = [selectedContributor.value];
    }

    if (selectedPublishStatus.value === "published") {
      labelSelector.push(`${singlePageLabels.PUBLISHED}=true`);
    } else if (selectedPublishStatus.value === "draft") {
      labelSelector.push(`${singlePageLabels.PUBLISHED}=false`);
    }

    const { data } = await consoleApiClient.content.singlePage.listSinglePages({
      labelSelector,
      page: page.value,
      size: size.value,
      visible: selectedVisible.value,
      sort: [selectedSort.value].filter(Boolean) as string[],
      keyword: keyword.value,
      contributor: contributors,
    });

    total.value = data.total;
    hasNext.value = data.hasNext;
    hasPrevious.value = data.hasPrevious;

    return data.items;
  },
  refetchInterval(data) {
    const hasAbnormalSinglePage = data?.some((singlePage) => {
      const { spec, metadata } = singlePage.page;
      return (
        spec.deleted ||
        metadata.labels?.[singlePageLabels.PUBLISHED] !== spec.publish + ""
      );
    });
    return hasAbnormalSinglePage ? 1000 : false;
  },
});

const { data: statusCounts, refetch: refetchStatusCounts } =
  useQuery<SinglePageStatusCounts>({
    // Nested under the list query key so that invalidating "singlePages"
    // after publishing or deleting a page also refreshes the status counts.
    queryKey: [
      "singlePages",
      "status-counts",
      selectedVisible,
      selectedContributor,
      debouncedKeyword,
    ],
    queryFn: async () => {
      const { data } =
        await consoleApiClient.content.singlePage.getSinglePageStatusCounts({
          labelSelector: [`${singlePageLabels.DELETED}=false`],
          visible: selectedVisible.value,
          keyword: debouncedKeyword.value,
          contributor: selectedContributor.value
            ? [selectedContributor.value]
            : undefined,
        });

      return data;
    },
    staleTime: 30_000,
  });

async function refreshList() {
  await refetch();
  await refetchStatusCounts();
}

const statusTabItems = computed<SegmentedControlOption<string>[]>(() => [
  {
    label: t("core.common.filters.item_labels.all"),
    value: "all",
    badge: statusCounts.value?.all,
  },
  {
    label: t("core.page.filters.status.items.published"),
    value: "published",
    badge: statusCounts.value?.published,
  },
  {
    label: t("core.page.filters.status.items.draft"),
    value: "draft",
    badge: statusCounts.value?.draft,
  },
]);

const hasActiveFilters = computed(
  () =>
    !!selectedPublishStatus.value ||
    !!selectedVisible.value ||
    !!selectedContributor.value ||
    !!selectedSort.value ||
    !!keyword.value.trim()
);

function resetAllFilters() {
  selectedSort.value = undefined;
  selectedPublishStatus.value = undefined;
  selectedVisible.value = undefined;
  selectedContributor.value = undefined;
  keyword.value = "";
}

const handleOpenSettingModal = async (singlePage: SinglePage) => {
  const { data } = await coreApiClient.content.singlePage.getSinglePage({
    name: singlePage.metadata.name,
  });
  selectedSinglePage.value = data;
  settingModal.value = true;
};

const onSettingModalClose = () => {
  selectedSinglePage.value = undefined;
  settingModal.value = false;
  refreshList();
};

const handleSelectPrevious = async () => {
  if (!singlePages.value) return;

  const index = singlePages.value.findIndex(
    (singlePage) =>
      singlePage.page.metadata.name === selectedSinglePage.value?.metadata.name
  );
  if (index > 0) {
    const { data } = await coreApiClient.content.singlePage.getSinglePage({
      name: singlePages.value[index - 1].page.metadata.name,
    });
    selectedSinglePage.value = data;
    return;
  }
  if (index === 0 && hasPrevious.value) {
    page.value--;
    await refetch();
    selectedSinglePage.value =
      singlePages.value[singlePages.value.length - 1].page;
  }
};

const handleSelectNext = async () => {
  if (!singlePages.value) return;

  const index = singlePages.value.findIndex(
    (singlePage) =>
      singlePage.page.metadata.name === selectedSinglePage.value?.metadata.name
  );
  if (index < singlePages.value.length - 1) {
    const { data } = await coreApiClient.content.singlePage.getSinglePage({
      name: singlePages.value[index + 1].page.metadata.name,
    });
    selectedSinglePage.value = data;
    return;
  }
  if (index === singlePages.value.length - 1 && hasNext.value) {
    page.value++;
    await refetch();
    selectedSinglePage.value = singlePages.value[0].page;
  }
};

const checkSelection = (singlePage: SinglePage) => {
  return (
    singlePage.metadata.name === selectedSinglePage.value?.metadata.name ||
    selectedPageNames.value.includes(singlePage.metadata.name)
  );
};

watch(
  () => singlePages.value,
  (items) => {
    if (!items || !selectedPageNames.value.length) {
      return;
    }

    const visibleNames = new Set(items.map((item) => item.page.metadata.name));
    const next = selectedPageNames.value.filter((name) =>
      visibleNames.has(name)
    );

    if (next.length !== selectedPageNames.value.length) {
      selectedPageNames.value = next;
    }
  }
);

const handleSelectAllChange = (checked: boolean) => {
  if (checked) {
    selectedPageNames.value =
      singlePages.value?.map((singlePage) => {
        return singlePage.page.metadata.name;
      }) || [];
  } else {
    selectedPageNames.value = [];
  }
};

const selectedSinglePages = computed(() =>
  (singlePages.value || []).filter((singlePage) =>
    selectedPageNames.value.includes(singlePage.page.metadata.name)
  )
);

const { data: batchOperations, context: batchOperationContext } =
  useBatchOperationExtensionPoint({
    extensionPoint: "single-page:list:batch-operation:create",
    items: selectedSinglePages,
    selectionKey: selectedPageNames,
    refresh: refreshList,
    clearSelection: () => (selectedPageNames.value = []),
  });

const handleDeleteInBatch = async () => {
  Dialog.warning({
    title: t("core.page.operations.delete_in_batch.title"),
    description: t("core.page.operations.delete_in_batch.description"),
    confirmType: "danger",
    onConfirm: async () => {
      await Promise.all(
        selectedPageNames.value.map((name) => {
          const page = singlePages.value?.find(
            (item) => item.page.metadata.name === name
          )?.page;

          if (!page) {
            return Promise.resolve();
          }

          return coreApiClient.content.singlePage.patchSinglePage({
            name: page.metadata.name,
            jsonPatchInner: [
              {
                op: "add",
                path: "/spec/deleted",
                value: true,
              },
            ],
          });
        })
      );
      await refreshList();
      selectedPageNames.value = [];

      Toast.success(t("core.common.toast.delete_success"));
    },
  });
};
</script>

<template>
  <SinglePageSettingModal
    v-if="settingModal"
    :single-page="selectedSinglePage"
    @close="onSettingModalClose"
  >
    <template #actions>
      <VButton
        :label="$t('core.common.buttons.previous')"
        variant="ghost"
        shape="circle"
        size="sm"
        @click="handleSelectPrevious"
      >
        <template #icon>
          <IconArrowLeft />
        </template>
      </VButton>
      <VButton
        :label="$t('core.common.buttons.next')"
        variant="ghost"
        shape="circle"
        size="sm"
        @click="handleSelectNext"
      >
        <template #icon>
          <IconArrowRight />
        </template>
      </VButton>
    </template>
  </SinglePageSettingModal>

  <VPageShell>
    <template #header>
      <VPageHeader :title="$t('core.page.title')">
        <template #icon>
          <IconPages />
        </template>
        <template #actions>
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

    <div class="flex flex-col gap-4">
      <div class="overflow-x-auto">
        <VSegmentedControl
          v-model="selectedStatusTab"
          :aria-label="$t('core.common.filters.labels.status')"
          :options="statusTabItems"
        />
      </div>
      <VCard flush>
        <template #toolbar>
          <VListToolbar
            :selectable="canManageSinglePages"
            :selected-count="selectedPageNames.length"
            :item-count="singlePages?.length || 0"
            :refreshing="isFetching"
            batch-actions-placement="action-bar"
            @select-all-change="handleSelectAllChange"
            @clear-filters="resetAllFilters"
            @clear-selection="selectedPageNames = []"
            @refresh="refreshList"
          >
            <template #search>
              <SearchInput v-model="keyword" />
            </template>
            <template #filters>
              <VFilterDropdown
                v-model="selectedVisible"
                :label="$t('core.page.filters.visible.label')"
                show-clear-option
                :clear-label="t('core.common.filters.item_labels.all')"
                :options="[
                  {
                    label: t('core.page.filters.visible.items.public'),
                    value: 'PUBLIC',
                  },
                  {
                    label: t('core.page.filters.visible.items.private'),
                    value: 'PRIVATE',
                  },
                ]"
              />
              <HasPermission :permissions="['system:users:view']">
                <UserFilterDropdown
                  v-model="selectedContributor"
                  :label="$t('core.page.filters.author.label')"
                />
              </HasPermission>
              <VFilterDropdown
                v-model="selectedSort"
                :label="$t('core.common.filters.labels.sort')"
                show-clear-option
                :clear-label="t('core.common.filters.item_labels.default')"
                :options="sortOptions"
              />
            </template>
            <template #batchActions>
              <VButton
                color="danger"
                variant="soft"
                @click="handleDeleteInBatch"
              >
                <template #icon>
                  <IconDeleteBin />
                </template>
                {{ $t("core.common.buttons.delete") }}
              </VButton>
              <BatchOperationItems
                :operations="batchOperations || []"
                :context="batchOperationContext"
              />
            </template>
          </VListToolbar>
        </template>
        <VLoading v-if="isLoading" />
        <Transition v-else-if="!singlePages?.length" appear name="fade">
          <VEmpty
            :message="
              hasActiveFilters
                ? $t('core.page.empty.filtered.message')
                : $t('core.page.empty.message')
            "
            :title="
              hasActiveFilters
                ? $t('core.page.empty.filtered.title')
                : $t('core.page.empty.title')
            "
          >
            <template #actions>
              <VSpace>
                <VButton
                  v-if="hasActiveFilters"
                  color="primary"
                  @click="resetAllFilters"
                >
                  {{ $t("core.page.empty.clear_filters") }}
                </VButton>
                <VButton
                  v-else
                  v-permission="['system:singlepages:manage']"
                  :route="{ name: 'SinglePageEditor' }"
                  color="primary"
                >
                  <template #icon>
                    <IconAddCircle />
                  </template>
                  {{ $t("core.common.buttons.new") }}
                </VButton>
                <VButton @click="refreshList">
                  {{ $t("core.common.buttons.refresh") }}
                </VButton>
              </VSpace>
            </template>
          </VEmpty>
        </Transition>
        <Transition v-else appear name="fade">
          <VEntityContainer>
            <SinglePageListItem
              v-for="singlePage in singlePages"
              :key="singlePage.page.metadata.name"
              :single-page="singlePage"
              :is-selected="checkSelection(singlePage.page)"
              @open-setting-modal="handleOpenSettingModal"
            />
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
    </div>
  </VPageShell>
</template>
