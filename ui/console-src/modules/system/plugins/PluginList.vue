<script lang="ts" setup>
import BatchOperationItems from "@console/components/batch-operations/BatchOperationItems.vue";
import { useBatchOperationExtensionPoint } from "@console/composables/use-batch-operation-extension-point";
import {
  consoleApiClient,
  paginate,
  type Plugin,
  type PluginV1alpha1ConsoleApiListPluginsRequest,
} from "@halo-dev/api-client";
import {
  IconAddCircle,
  IconArrowUpLine,
  IconCheck,
  IconDeleteBin,
  IconForbidLine,
  IconPlug,
  VButton,
  VCard,
  VDropdown,
  VDropdownItem,
  VEmpty,
  VEntityContainer,
  VFilterDropdown,
  VLoading,
  VListToolbar,
  VPageShell,
  VPageHeader,
  VSegmentedControl,
  VSpace,
  type SegmentedControlOption,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { useQuery } from "@tanstack/vue-query";
import { useFuse } from "@vueuse/integrations/useFuse";
import { useRouteQuery } from "@vueuse/router";
import type { Ref } from "vue";
import { computed, provide, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import PluginInstallationModal from "./components/PluginInstallationModal.vue";
import PluginListItem from "./components/PluginListItem.vue";
import {
  getPluginListRefetchInterval,
  usePluginBatchOperations,
} from "./composables/use-plugin";

const { t } = useI18n();

const pluginInstallationModalVisible = ref(false);

const keyword = useRouteQuery<string>("keyword", "");

const selectedEnabledValue = useRouteQuery<string | undefined>("enabled");
const selectedAuthorName = useRouteQuery<string | undefined>("author");
const selectedAuthorWebsite = useRouteQuery<string | undefined>(
  "authorWebsite"
);
const selectedSortValue = useRouteQuery<string | undefined>("sort");

const selectedStatusTab = computed({
  get: () =>
    selectedEnabledValue.value === "true" ||
    selectedEnabledValue.value === "false"
      ? selectedEnabledValue.value
      : "all",
  set: (value: string | number) => {
    selectedEnabledValue.value = value === "all" ? undefined : String(value);
  },
});

function getAuthorKey(author: Plugin["spec"]["author"]) {
  return JSON.stringify([author?.name, author?.website?.trim() || ""]);
}

const selectedAuthor = computed({
  get: () =>
    selectedAuthorName.value
      ? getAuthorKey({
          name: selectedAuthorName.value,
          website: selectedAuthorWebsite.value,
        })
      : undefined,
  set: (value: string | undefined) => {
    const [name, website] = value
      ? (JSON.parse(value) as [string, string])
      : [];
    selectedAuthorName.value = name;
    selectedAuthorWebsite.value = website || undefined;
  },
});

const { data, isLoading, isFetching, refetch } = useQuery({
  queryKey: ["plugins", selectedSortValue],
  queryFn: async () => {
    return await paginate<PluginV1alpha1ConsoleApiListPluginsRequest, Plugin>(
      (params) => consoleApiClient.plugin.plugin.listPlugins(params),
      {
        size: 1000,
        sort: [selectedSortValue.value].filter(Boolean) as string[],
      }
    );
  },
  keepPreviousData: true,
  refetchInterval: (data) => getPluginListRefetchInterval(data),
});

const statusCounts = computed(() => {
  if (!data.value) {
    return undefined;
  }

  const plugins = data.value;
  const active = plugins.filter((plugin) => plugin.spec.enabled).length;

  return {
    all: plugins.length,
    active,
    inactive: plugins.length - active,
  };
});

const statusTabItems = computed<SegmentedControlOption<string>[]>(() => [
  {
    label: t("core.common.filters.item_labels.all"),
    value: "all",
    badge: statusCounts.value?.all,
  },
  {
    label: t("core.plugin.filters.status.items.active"),
    value: "true",
    badge: statusCounts.value?.active,
  },
  {
    label: t("core.plugin.filters.status.items.inactive"),
    value: "false",
    badge: statusCounts.value?.inactive,
  },
]);

const statusFilteredPlugins = computed(() => {
  const plugins = data.value || [];

  if (selectedStatusTab.value === "true") {
    return plugins.filter((plugin) => plugin.spec.enabled);
  }

  if (selectedStatusTab.value === "false") {
    return plugins.filter((plugin) => !plugin.spec.enabled);
  }

  return plugins;
});

const authorOptions = computed(() => {
  const authors = new Map<
    string,
    { name: string; count: number; website?: string; homepage?: string }
  >();

  for (const plugin of statusFilteredPlugins.value) {
    const name = plugin.spec.author?.name;
    if (!name?.trim()) continue;

    const key = getAuthorKey(plugin.spec.author);
    const author = authors.get(key) || {
      name,
      count: 0,
      website: plugin.spec.author?.website?.trim() || undefined,
    };
    author.count++;
    author.homepage ||= plugin.spec.homepage?.trim() || undefined;
    authors.set(key, author);
  }

  return [...authors]
    .map(([key, author]) => ({
      label: author.name,
      value: key,
      description: author.website || author.homepage,
      count: author.count,
    }))
    .sort(
      (a, b) =>
        b.count - a.count ||
        a.label.localeCompare(b.label) ||
        a.value.localeCompare(b.value)
    );
});

const filteredPlugins = computed(() => {
  return selectedAuthor.value
    ? statusFilteredPlugins.value.filter(
        (plugin) => getAuthorKey(plugin.spec.author) === selectedAuthor.value
      )
    : statusFilteredPlugins.value;
});

const { results } = useFuse(keyword, filteredPlugins, {
  fuseOptions: {
    keys: ["metadata.name", "spec.displayName", "spec.description"],
  },
  matchAllWhenSearchEmpty: true,
});

// selection
const selectedNames = ref<string[]>([]);
provide<Ref<string[]>>("selectedNames", selectedNames);
const canManagePlugins = computed(() =>
  utils.permission.has(["system:plugins:manage"])
);

watch(selectedAuthor, () => {
  selectedNames.value = [];
});

watch(
  () => results.value,
  (items) => {
    if (!selectedNames.value.length) {
      return;
    }

    const visibleNames = new Set(items.map((item) => item.item.metadata.name));
    const next = selectedNames.value.filter((name) => visibleNames.has(name));

    if (next.length !== selectedNames.value.length) {
      selectedNames.value = next;
    }
  }
);

const handleSelectAllChange = (checked: boolean) => {
  if (checked) {
    selectedNames.value =
      results.value?.map((plugin) => {
        return plugin.item.metadata.name;
      }) || [];
  } else {
    selectedNames.value = [];
  }
};

const { handleChangeStatusInBatch, handleUninstallInBatch } =
  usePluginBatchOperations(selectedNames);

const selectedPlugins = computed(() =>
  results.value
    .map((result) => result.item)
    .filter((plugin) => selectedNames.value.includes(plugin.metadata.name))
);

const { data: batchOperations, context: batchOperationContext } =
  useBatchOperationExtensionPoint({
    extensionPoint: "plugin:list:batch-operation:create",
    items: selectedPlugins,
    selectionKey: selectedNames,
    refresh: refetch,
    clearSelection: () => (selectedNames.value = []),
  });

const hasActiveFilters = computed(
  () =>
    selectedStatusTab.value !== "all" ||
    !!selectedAuthorName.value ||
    !!selectedSortValue.value ||
    !!keyword.value.trim()
);

function resetAllFilters() {
  selectedStatusTab.value = "all";
  selectedAuthorName.value = undefined;
  selectedAuthorWebsite.value = undefined;
  selectedSortValue.value = undefined;
  keyword.value = "";
}
</script>
<template>
  <PluginInstallationModal
    v-if="
      pluginInstallationModalVisible &&
      utils.permission.has(['system:plugins:manage'])
    "
    @close="pluginInstallationModalVisible = false"
  />

  <VPageShell>
    <template #header>
      <VPageHeader :title="$t('core.plugin.title')">
        <template #icon>
          <IconPlug />
        </template>
        <template #actions>
          <VButton
            v-permission="['system:plugins:manage']"
            color="primary"
            @click="pluginInstallationModalVisible = true"
          >
            <template #icon>
              <IconAddCircle />
            </template>
            {{ $t("core.common.buttons.install") }}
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
            :selectable="canManagePlugins"
            :selected-count="selectedNames.length"
            :item-count="results?.length || 0"
            :refreshing="isFetching"
            batch-actions-placement="action-bar"
            @select-all-change="handleSelectAllChange"
            @clear-filters="resetAllFilters"
            @clear-selection="selectedNames = []"
            @refresh="refetch"
          >
            <template #search>
              <SearchInput v-model="keyword" sync />
            </template>
            <template #filters>
              <VFilterDropdown
                v-model="selectedAuthor"
                :label="$t('core.plugin.filters.author.label')"
                :options="authorOptions"
                :selected-label="selectedAuthorName"
                searchable
                :search-placeholder="$t('core.common.placeholder.search')"
                :empty-text="$t('core.components.global_search.no_results')"
                show-clear-option
                :clear-label="t('core.common.filters.item_labels.all')"
                panel-width="22rem"
              >
                <template #option="{ option, selected }">
                  <div class="flex min-w-0 flex-1 flex-col">
                    <span
                      class="truncate text-sm"
                      :class="
                        selected
                          ? 'text-foreground font-medium'
                          : 'text-foreground-secondary'
                      "
                    >
                      {{ option.label }}
                    </span>
                    <span
                      v-if="option.description"
                      class="text-foreground-muted truncate text-xs"
                      :title="option.description"
                    >
                      {{ option.description }}
                    </span>
                  </div>
                  <span
                    v-if="option.count"
                    class="text-foreground-muted shrink-0 text-xs"
                  >
                    {{ option.count }}
                  </span>
                </template>
              </VFilterDropdown>
              <VFilterDropdown
                v-model="selectedSortValue"
                :label="$t('core.common.filters.labels.sort')"
                show-clear-option
                :clear-label="t('core.common.filters.item_labels.default')"
                :options="[
                  {
                    label: t('core.plugin.filters.sort.items.create_time_desc'),
                    value: 'creationTimestamp,desc',
                  },
                  {
                    label: t('core.plugin.filters.sort.items.create_time_asc'),
                    value: 'creationTimestamp,asc',
                  },
                ]"
              />
            </template>
            <template #batchActions>
              <VButton
                color="primary"
                variant="soft"
                @click="handleChangeStatusInBatch(true)"
              >
                <template #icon>
                  <IconCheck />
                </template>
                {{ $t("core.common.buttons.activate") }}
              </VButton>
              <VButton
                variant="ghost"
                @click="handleChangeStatusInBatch(false)"
              >
                <template #icon>
                  <IconForbidLine />
                </template>
                {{ $t("core.common.buttons.inactivate") }}
              </VButton>
              <VDropdown placement="top">
                <VButton color="danger" variant="ghost">
                  <template #icon>
                    <IconDeleteBin />
                  </template>
                  <span class="inline-flex items-center gap-1">
                    {{ $t("core.common.buttons.uninstall") }}
                    <IconArrowUpLine
                      class="size-3.5 opacity-70"
                      aria-hidden="true"
                    />
                  </span>
                </VButton>
                <template #popper>
                  <VDropdownItem
                    type="danger"
                    @click="handleUninstallInBatch(false)"
                  >
                    {{ $t("core.common.buttons.uninstall") }}
                  </VDropdownItem>
                  <VDropdownItem
                    type="danger"
                    @click="handleUninstallInBatch(true)"
                  >
                    {{
                      $t(
                        "core.plugin.operations.uninstall_and_delete_config.button"
                      )
                    }}
                  </VDropdownItem>
                </template>
              </VDropdown>
              <BatchOperationItems
                :operations="batchOperations || []"
                :context="batchOperationContext"
              />
            </template>
          </VListToolbar>
        </template>

        <VLoading v-if="isLoading" />

        <Transition v-else-if="!results?.length" appear name="fade">
          <VEmpty
            :message="
              hasActiveFilters
                ? $t('core.plugin.empty.filtered.message')
                : $t('core.plugin.empty.message')
            "
            :title="
              hasActiveFilters
                ? $t('core.plugin.empty.filtered.title')
                : $t('core.plugin.empty.title')
            "
          >
            <template #actions>
              <VSpace>
                <VButton
                  v-if="hasActiveFilters"
                  color="primary"
                  @click="resetAllFilters"
                >
                  {{ $t("core.plugin.empty.clear_filters") }}
                </VButton>
                <VButton
                  v-else
                  v-permission="['system:plugins:manage']"
                  color="primary"
                  @click="pluginInstallationModalVisible = true"
                >
                  <template #icon>
                    <IconAddCircle />
                  </template>
                  {{ $t("core.plugin.empty.actions.install") }}
                </VButton>
                <VButton :loading="isFetching" @click="refetch()">
                  {{ $t("core.common.buttons.refresh") }}
                </VButton>
              </VSpace>
            </template>
          </VEmpty>
        </Transition>

        <Transition v-else appear name="fade">
          <VEntityContainer>
            <PluginListItem
              v-for="result in results"
              :key="result.item.metadata.name"
              :plugin="result.item"
              :is-selected="selectedNames.includes(result.item.metadata.name)"
            />
          </VEntityContainer>
        </Transition>

        <template #footer>
          <div class="flex h-8 items-center">
            <span class="text-foreground-muted text-sm">
              {{
                $t("core.components.pagination.total_label", {
                  total: results?.length,
                })
              }}
            </span>
          </div>
        </template>
      </VCard>
    </div>
  </VPageShell>
</template>
