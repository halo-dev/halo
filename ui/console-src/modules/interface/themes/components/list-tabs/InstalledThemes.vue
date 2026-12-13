<script lang="ts" setup>
import BatchOperationItems from "@console/components/batch-operations/BatchOperationItems.vue";
import { invalidateThemeQueries } from "@console/composables/use-activated-theme";
import { useBatchOperationExtensionPoint } from "@console/composables/use-batch-operation-extension-point";
import type { Theme } from "@halo-dev/api-client";
import { coreApiClient } from "@halo-dev/api-client";
import {
  Dialog,
  IconAddCircle,
  IconArrowUpLine,
  IconDeleteBin,
  IconRefreshLine,
  Toast,
  VActionBar,
  VButton,
  VDropdown,
  VDropdownItem,
  VEmpty,
  VLoading,
  VSpace,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { useQueryClient } from "@tanstack/vue-query";
import { useFuse } from "@vueuse/integrations/useFuse";
import { computed, inject, ref, shallowRef, watch, type Ref } from "vue";
import { useI18n } from "vue-i18n";
import { useInstalledThemes } from "../../composables/use-installed-themes";
import ThemePreviewModal from "../preview/ThemePreviewModal.vue";
import ThemeListItem from "../ThemeListItem.vue";

const { t } = useI18n();
const queryClient = useQueryClient();

const selectedTheme = inject<Ref<Theme | undefined>>("selectedTheme", ref());
const activeTabId = inject<Ref<string>>("activeTabId", ref(""));
const keyword = shallowRef<string>("");

function handleSelectTheme(theme: Theme) {
  selectedTheme.value = theme;
}

const { data: themes, isLoading, isFetching, refetch } = useInstalledThemes();

const { results } = useFuse(
  keyword,
  computed(() => themes.value || []),
  {
    fuseOptions: {
      keys: ["metadata.name", "spec.displayName", "spec.description"],
    },
    matchAllWhenSearchEmpty: true,
  }
);

// preview
const previewVisible = ref(false);
const selectedPreviewTheme = ref<Theme>();

const handleOpenPreview = (theme: Theme) => {
  selectedPreviewTheme.value = theme;
  previewVisible.value = true;
};

// Selected themes for batch operations (like uninstall)
const canManageThemes = computed(() =>
  utils.permission.has(["system:themes:manage"])
);
const selectedThemeNames = ref<string[]>([]);
const allThemesSelected = computed(
  () =>
    Boolean(results.value.length) &&
    results.value.every((entry) =>
      selectedThemeNames.value.includes(entry.item.metadata.name)
    )
);

function handleToggleSelectAll() {
  if (allThemesSelected.value) {
    selectedThemeNames.value = [];
    return;
  }

  selectedThemeNames.value = results.value.map(
    (entry) => entry.item.metadata.name
  );
}
const selectedThemes = computed(() => {
  return (
    themes.value?.filter((theme) =>
      selectedThemeNames.value.includes(theme.metadata.name)
    ) || []
  );
});

const { data: batchOperations, context: batchOperationContext } =
  useBatchOperationExtensionPoint({
    extensionPoint: "theme:list:batch-operation:create",
    items: selectedThemes,
    selectionKey: selectedThemeNames,
    refresh: () => invalidateThemeQueries(queryClient),
    clearSelection: () => (selectedThemeNames.value = []),
  });

watch(
  () => themes.value,
  (themes) => {
    selectedThemeNames.value = selectedThemeNames.value.filter((name) =>
      themes?.some((theme) => theme.metadata.name === name)
    );
  },
  {
    immediate: true,
  }
);

const deleteThemeExtensions = async (theme: Theme) => {
  const { settingName, configMapName } = theme.spec;

  if (settingName) {
    await coreApiClient.setting.deleteSetting(
      {
        name: settingName,
      },
      {
        mute: true,
      }
    );
  }

  if (configMapName) {
    await coreApiClient.configMap.deleteConfigMap(
      {
        name: configMapName,
      },
      {
        mute: true,
      }
    );
  }
};

const uninstallSelectedThemes = async (
  themesToUninstall: Theme[],
  deleteExtensions: boolean
) => {
  try {
    for (const theme of themesToUninstall) {
      await coreApiClient.theme.theme.deleteTheme(
        {
          name: theme.metadata.name,
        },
        {
          mute: true,
        }
      );

      if (deleteExtensions) {
        await deleteThemeExtensions(theme);
      }
    }

    selectedThemeNames.value.length = 0;
    Toast.success(t("core.common.toast.uninstall_success"));
  } catch (error) {
    Toast.error(t("core.common.toast.operation_failed"));
    console.error("Failed to uninstall themes in batch", error);
  } finally {
    await invalidateThemeQueries(queryClient);
  }
};

const confirmDevelopmentThemesUninstall = (
  themesToUninstall: Theme[],
  deleteExtensions: boolean
) => {
  Dialog.warning({
    title: t(
      "core.theme.operations.uninstall_in_batch.possible_development_title"
    ),
    description: t(
      "core.theme.operations.uninstall_in_batch.possible_development_description"
    ),
    confirmType: "danger",
    onConfirm: () =>
      uninstallSelectedThemes(themesToUninstall, deleteExtensions),
  });
};

const handleUninstallInBatch = (deleteExtensions: boolean) => {
  const themesToUninstall = [...selectedThemes.value];

  Dialog.warning({
    title: deleteExtensions
      ? t("core.theme.operations.uninstall_and_delete_config_in_batch.title")
      : t("core.theme.operations.uninstall_in_batch.title"),
    description: t("core.common.dialog.descriptions.cannot_be_recovered"),
    confirmType: "danger",
    onConfirm: () => {
      if (
        themesToUninstall.some((theme) => theme.status?.inDevelopment === true)
      ) {
        confirmDevelopmentThemesUninstall(themesToUninstall, deleteExtensions);
        return;
      }

      return uninstallSelectedThemes(themesToUninstall, deleteExtensions);
    },
  });
};
</script>

<template>
  <div id="installed-themes-wrapper">
    <div
      class=":uno: bg-surface-subtle rounded-base mb-3 block w-full px-3 py-2"
    >
      <div
        class=":uno: relative flex flex-col items-start sm:flex-row! sm:items-center!"
      >
        <div class=":uno: flex w-full flex-1 items-center sm:w-auto!">
          <SearchInput v-model="keyword" sync />
        </div>
        <div class=":uno: mt-4 flex sm:mt-0!">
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
      </div>
    </div>
    <VLoading v-if="isLoading" />
    <Transition v-else-if="!themes?.length" appear name="fade">
      <VEmpty
        :message="$t('core.theme.list_modal.empty.message')"
        :title="$t('core.theme.list_modal.empty.title')"
      >
        <template #actions>
          <VSpace>
            <VButton
              v-permission="['system:themes:manage']"
              color="primary"
              @click="activeTabId = 'local-upload'"
            >
              <template #icon>
                <IconAddCircle />
              </template>
              {{ $t("core.theme.common.buttons.install") }}
            </VButton>
            <VButton :loading="isFetching" @click="refetch()">
              {{ $t("core.common.buttons.refresh") }}
            </VButton>
          </VSpace>
        </template>
      </VEmpty>
    </Transition>
    <Transition v-else appear name="fade">
      <ul class="box-border h-full w-full space-y-3" role="list">
        <li
          v-for="theme in results"
          :key="theme.item.metadata.name"
          class="group relative"
        >
          <ThemeListItem
            :theme="theme.item"
            :is-selected="
              theme.item.metadata.name === selectedTheme?.metadata?.name
            "
            @select="handleSelectTheme"
            @preview="handleOpenPreview(theme.item)"
          />
          <input
            v-model="selectedThemeNames"
            v-permission="['system:themes:manage']"
            class="absolute top-1.5 right-1.5 opacity-0 group-hover:opacity-100"
            :class="{
              '!opacity-100': selectedThemeNames.length > 0,
            }"
            :value="theme.item.metadata.name"
            type="checkbox"
          />
        </li>
      </ul>
    </Transition>
    <ThemePreviewModal
      v-if="previewVisible"
      :theme="selectedPreviewTheme"
      @close="previewVisible = false"
    />
  </div>

  <VActionBar
    :open="canManageThemes && selectedThemeNames.length > 0"
    :count="selectedThemeNames.length"
    :all-selected="allThemesSelected"
    :hide-on-modal="false"
    teleport-to='.modal-content[data-state="open"]'
    @toggle-select-all="handleToggleSelectAll"
    @close="selectedThemeNames = []"
  >
    <VDropdown placement="top">
      <VButton color="danger" variant="soft">
        <template #icon>
          <IconDeleteBin />
        </template>
        <span class="inline-flex items-center gap-1">
          {{ $t("core.common.buttons.uninstall") }}
          <IconArrowUpLine class="size-3.5 opacity-70" aria-hidden="true" />
        </span>
      </VButton>
      <template #popper>
        <VDropdownItem type="danger" @click="handleUninstallInBatch(false)">
          {{ $t("core.common.buttons.uninstall") }}
        </VDropdownItem>
        <VDropdownItem type="danger" @click="handleUninstallInBatch(true)">
          {{ $t("core.theme.operations.uninstall_and_delete_config.button") }}
        </VDropdownItem>
      </template>
    </VDropdown>
    <BatchOperationItems
      :operations="batchOperations || []"
      :context="batchOperationContext"
    />
  </VActionBar>
</template>
