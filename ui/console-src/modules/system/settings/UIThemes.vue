<script lang="ts" setup>
import { coreApiClient } from "@halo-dev/api-client";
import {
  Dialog,
  IconAddCircle,
  IconArrowLeft,
  IconDeleteBin,
  IconMore,
  IconPalette,
  IconRefreshLine,
  IconRiPencilFill,
  Toast,
  IconUpload,
  VButton,
  VCard,
  VDropdown,
  VDropdownDivider,
  VDropdownItem,
  VEmpty,
  VLoading,
  VPageHeader,
  VPageShell,
  VTag,
} from "@halo-dev/components";
import { useQueryClient } from "@tanstack/vue-query";
import { useMediaQuery } from "@vueuse/core";
import { computed, onBeforeUnmount, ref } from "vue";
import { useI18n } from "vue-i18n";
import RiDownload2Line from "~icons/ri/download-2-line";
import RiFileCopyLine from "~icons/ri/file-copy-line";
import UIThemePreview from "@/components/UIThemePreview.vue";
import { useThemeStore } from "@/stores/theme";
import {
  countTokens,
  getThemeAppearance,
  getThemeDisplayName,
  getThemePluginName,
  isBuiltinTheme,
  mergeThemeTokenGroups,
  mergeThemeTokens,
} from "@/utils/ui-theme";
import UIThemeEditorModal from "./components/UIThemeEditorModal.vue";
import {
  sortUIThemeEntries,
  UI_THEME_QUERY_KEY,
  useUIThemes,
  type UIThemeEntry,
} from "./composables/use-ui-themes";
import {
  parseUIThemeSource,
  serializeUIThemeSource,
  uniqueThemeName,
} from "./ui-theme-source";

type EditorMode = "create" | "clone" | "edit" | "override";

const { t } = useI18n();
const isMobile = useMediaQuery("(max-width: 639px)");
const themeStore = useThemeStore();
const queryClient = useQueryClient();
const { data, isLoading } = useUIThemes();

const editorVisible = ref(false);
const editorMode = ref<EditorMode>("create");
const editingEntry = ref<UIThemeEntry>();
const importInput = ref<HTMLInputElement>();
const isImporting = ref(false);

const entries = computed(() => data.value ?? []);

function isCustomTheme(entry: UIThemeEntry) {
  return !isBuiltinTheme(entry.theme) && !getThemePluginName(entry.theme);
}

function sourceLabel(entry: UIThemeEntry) {
  if (isBuiltinTheme(entry.theme)) {
    return t("core.setting.ui_theme.source.builtin");
  }
  const pluginName = getThemePluginName(entry.theme);
  if (pluginName) {
    return t("core.setting.ui_theme.source.plugin", { name: pluginName });
  }
  return t("core.setting.ui_theme.source.custom");
}

function lightTokens(entry: UIThemeEntry) {
  return mergeThemeTokens({ tokens: entry.tokens }, "light");
}

function darkTokens(entry: UIThemeEntry) {
  return mergeThemeTokens({ tokens: entry.tokens }, "dark");
}

function supportsLight(entry: UIThemeEntry) {
  return getThemeAppearance(entry.theme) !== "dark";
}

function supportsDark(entry: UIThemeEntry) {
  return getThemeAppearance(entry.theme) !== "light";
}

function appearanceLabel(entry: UIThemeEntry) {
  const appearance = getThemeAppearance(entry.theme);
  if (appearance === "light") {
    return t("core.setting.ui_theme.appearance_light_only");
  }
  if (appearance === "dark") {
    return t("core.setting.ui_theme.appearance_dark_only");
  }
  return "";
}

function overrideCount(entry: UIThemeEntry) {
  return countTokens(entry.override?.spec?.tokens);
}

function primaryActionLabel(entry: UIThemeEntry) {
  return isCustomTheme(entry)
    ? t("core.common.buttons.edit")
    : t("core.setting.ui_theme.actions.customize");
}

function previewEntry(entry: UIThemeEntry, appearance: "light" | "dark") {
  themeStore.previewTheme({
    appearance,
    themeName: entry.theme.metadata.name,
    tokens: appearance === "dark" ? darkTokens(entry) : lightTokens(entry),
  });
}

function openCreate() {
  themeStore.clearPreview();
  editorMode.value = "create";
  editingEntry.value = undefined;
  editorVisible.value = true;
}

function openWithEntry(mode: EditorMode, entry: UIThemeEntry) {
  themeStore.clearPreview();
  editorMode.value = mode;
  editingEntry.value = entry;
  editorVisible.value = true;
}

function handlePrimaryAction(entry: UIThemeEntry) {
  openWithEntry(isCustomTheme(entry) ? "edit" : "override", entry);
}

function markThemesStale() {
  void queryClient.invalidateQueries({
    queryKey: UI_THEME_QUERY_KEY,
    refetchType: "none",
  });
}

function refreshActiveTheme() {
  themeStore.refresh().catch((error) => {
    console.warn("Failed to refresh the active UI theme.", error);
  });
}

function updateThemeCache(updater: (items: UIThemeEntry[]) => UIThemeEntry[]) {
  queryClient.setQueryData<UIThemeEntry[]>(UI_THEME_QUERY_KEY, (items) =>
    items ? sortUIThemeEntries(updater(items)) : items
  );
}

function handleDelete(entry: UIThemeEntry) {
  themeStore.clearPreview();
  const name = entry.theme.metadata.name;
  const inUse = ["console", "uc"].some((surface) => {
    const settings = themeStore.config[surface as "console" | "uc"];
    return settings?.lightTheme === name || settings?.darkTheme === name;
  });
  Dialog.warning({
    title: t("core.setting.ui_theme.delete.title"),
    description: [
      t("core.setting.ui_theme.delete.description", {
        name: getThemeDisplayName(entry.theme),
      }),
      inUse ? t("core.setting.ui_theme.delete.in_use") : "",
    ]
      .filter(Boolean)
      .join(" "),
    onConfirm: async () => {
      try {
        if (entry.override) {
          await coreApiClient.ui.themeOverride.deleteUIThemeOverride({ name });
        }
        await coreApiClient.ui.theme.deleteUITheme({
          name,
        });
        updateThemeCache((items) =>
          items.filter((item) => item.theme.metadata.name !== name)
        );
        markThemesStale();
        refreshActiveTheme();
        Toast.success(t("core.setting.ui_theme.delete.success"));
      } catch (error) {
        console.error("Failed to delete UI theme.", error);
        Toast.error(t("core.common.toast.operation_failed"));
      }
    },
  });
}

function handleRestore(entry: UIThemeEntry) {
  themeStore.clearPreview();
  Dialog.warning({
    title: t("core.setting.ui_theme.restore.title"),
    description: t("core.setting.ui_theme.restore.description", {
      name: getThemeDisplayName(entry.theme),
    }),
    confirmText: t("core.setting.ui_theme.restore.confirm"),
    onConfirm: async () => {
      try {
        await coreApiClient.ui.themeOverride.deleteUIThemeOverride({
          name: entry.theme.metadata.name,
        });
        updateThemeCache((items) =>
          items.map((item) => {
            if (item.theme.metadata.name !== entry.theme.metadata.name) {
              return item;
            }
            return {
              ...item,
              override: undefined,
              tokens: mergeThemeTokenGroups(item.theme.spec?.tokens, undefined),
            };
          })
        );
        markThemesStale();
        refreshActiveTheme();
        Toast.success(t("core.setting.ui_theme.restore.success"));
      } catch (error) {
        console.error("Failed to delete UI theme override.", error);
        Toast.error(t("core.common.toast.operation_failed"));
      }
    },
  });
}

function handleThemesSaved() {
  markThemesStale();
  refreshActiveTheme();
}

function triggerImport() {
  importInput.value?.click();
}

async function handleImportFile(event: Event) {
  const input = event.target as HTMLInputElement;
  const file = input.files?.[0];
  input.value = "";
  if (!file) {
    return;
  }

  isImporting.value = true;
  try {
    const result = parseUIThemeSource(await file.text());
    if (!result.ok) {
      Dialog.warning({
        title: t("core.setting.ui_theme.import_failed"),
        description: t(result.messageKey, result.params ?? {}),
      });
      return;
    }
    if (!result.data.name) {
      Dialog.warning({
        title: t("core.setting.ui_theme.import_failed"),
        description: t(
          "core.setting.ui_theme.editor.source.errors.name_required"
        ),
      });
      return;
    }

    const name = uniqueThemeName(
      result.data.name,
      entries.value.map((entry) => entry.theme.metadata.name)
    );
    const { data: theme } = await coreApiClient.ui.theme.createUITheme({
      uITheme: {
        apiVersion: "ui.halo.run/v1alpha1",
        kind: "UITheme",
        metadata: {
          name,
        },
        spec: {
          displayName: result.data.displayName,
          appearance: result.data.appearance,
          formatVersion: 1,
          userSelectable: result.data.userSelectable,
          tokens: result.data.tokens,
        },
      },
    });
    updateThemeCache((items) => [
      ...items,
      {
        theme,
        tokens: mergeThemeTokenGroups(theme.spec?.tokens, undefined),
      },
    ]);
    markThemesStale();
    refreshActiveTheme();
    Toast.success(t("core.setting.ui_theme.import_success", { name }));
  } catch (error) {
    console.error("Failed to import UI theme.", error);
    Toast.error(t("core.common.toast.operation_failed"));
  } finally {
    isImporting.value = false;
  }
}

function handleExport(entry: UIThemeEntry) {
  try {
    const content = serializeUIThemeSource({
      name: entry.theme.metadata.name,
      displayName: getThemeDisplayName(entry.theme),
      appearance: getThemeAppearance(entry.theme),
      userSelectable: entry.theme.spec?.userSelectable !== false,
      tokens: entry.tokens,
    });
    const url = URL.createObjectURL(
      new Blob([content], { type: "application/json;charset=utf-8" })
    );
    const link = document.createElement("a");
    link.href = url;
    link.download = `${entry.theme.metadata.name}.json`;
    document.body.appendChild(link);
    link.click();
    link.remove();
    URL.revokeObjectURL(url);
    Toast.success(t("core.common.toast.download_success"));
  } catch (error) {
    console.error("Failed to export UI theme.", error);
    Toast.error(t("core.common.toast.download_failed"));
  }
}

onBeforeUnmount(() => {
  themeStore.clearPreview();
});
</script>

<template>
  <VPageShell>
    <template #header>
      <VPageHeader :title="$t('core.setting.sections.ui_theme.title')">
        <template #icon>
          <IconPalette />
        </template>
        <template #actions>
          <VButton
            size="sm"
            :label="isMobile ? $t('core.common.buttons.back') : undefined"
            :route="{ name: 'SystemSetting', query: { tab: 'uiTheme' } }"
          >
            <template #icon>
              <IconArrowLeft />
            </template>
            <template v-if="!isMobile" #default>
              {{ $t("core.common.buttons.back") }}
            </template>
          </VButton>
          <input
            ref="importInput"
            class="hidden"
            type="file"
            accept=".json,application/json"
            @change="handleImportFile"
          />
          <VButton
            size="sm"
            :loading="isImporting"
            :disabled="isLoading"
            :label="isMobile ? $t('core.setting.ui_theme.import') : undefined"
            @click="triggerImport"
          >
            <template #icon>
              <IconUpload />
            </template>
            <template v-if="!isMobile" #default>
              {{ $t("core.setting.ui_theme.import") }}
            </template>
          </VButton>
          <VButton
            size="sm"
            color="primary"
            :label="isMobile ? $t('core.setting.ui_theme.create') : undefined"
            @click="openCreate"
          >
            <template #icon>
              <IconAddCircle />
            </template>
            <template v-if="!isMobile" #default>
              {{ $t("core.setting.ui_theme.create") }}
            </template>
          </VButton>
        </template>
      </VPageHeader>
    </template>

    <VLoading v-if="isLoading" />

    <VEmpty
      v-else-if="!entries.length"
      :title="$t('core.setting.ui_theme.empty.title')"
      :message="$t('core.setting.ui_theme.empty.message')"
    >
      <template #actions>
        <VButton @click="openCreate">
          {{ $t("core.setting.ui_theme.create") }}
        </VButton>
      </template>
    </VEmpty>

    <div v-else class="grid gap-4 lg:grid-cols-3">
      <VCard
        v-for="entry in entries"
        :key="entry.theme.metadata.name"
        class="group min-w-0"
      >
        <template #header>
          <div
            class="flex w-full min-w-0 flex-col gap-2 px-4 py-3 sm:flex-row sm:items-center sm:justify-between"
          >
            <h3
              class="text-foreground min-w-0 truncate text-base font-medium sm:flex-1"
            >
              {{ getThemeDisplayName(entry.theme) }}
            </h3>
            <div
              class="flex flex-wrap items-center gap-2 sm:flex-none sm:justify-end"
            >
              <VTag
                :color="isBuiltinTheme(entry.theme) ? 'primary' : undefined"
                :variant="isBuiltinTheme(entry.theme) ? undefined : 'outline'"
              >
                {{ sourceLabel(entry) }}
              </VTag>
              <VTag v-if="entry.override" color="primary" variant="outline">
                {{
                  $t("core.setting.ui_theme.overridden", {
                    count: overrideCount(entry),
                  })
                }}
              </VTag>
              <VTag
                v-if="entry.theme.spec?.userSelectable === false"
                color="warning"
              >
                {{ $t("core.setting.ui_theme.admin_only") }}
              </VTag>
              <VTag v-if="appearanceLabel(entry)" variant="outline">
                {{ appearanceLabel(entry) }}
              </VTag>
            </div>
          </div>
        </template>

        <div class="grid gap-3 sm:grid-cols-2">
          <UIThemePreview
            v-if="supportsLight(entry)"
            :tokens="lightTokens(entry)"
            appearance="light"
            :label="$t('core.setting.ui_theme.light_preview')"
            previewable
            :preview-label="$t('core.common.buttons.preview')"
            @preview="previewEntry(entry, 'light')"
            @clear="themeStore.clearPreview()"
          />
          <UIThemePreview
            v-if="supportsDark(entry)"
            :tokens="darkTokens(entry)"
            appearance="dark"
            :label="$t('core.setting.ui_theme.dark_preview')"
            previewable
            :preview-label="$t('core.common.buttons.preview')"
            @preview="previewEntry(entry, 'dark')"
            @clear="themeStore.clearPreview()"
          />
        </div>

        <template #footer>
          <div class="flex items-center justify-end gap-2">
            <VButton size="sm" @click="handlePrimaryAction(entry)">
              <template #icon>
                <IconRiPencilFill />
              </template>
              {{ primaryActionLabel(entry) }}
            </VButton>
            <VDropdown placement="top-end">
              <VButton
                size="sm"
                variant="ghost"
                shape="circle"
                :aria-label="$t('core.common.buttons.more')"
              >
                <IconMore />
              </VButton>
              <template #popper>
                <VDropdownItem @click="openWithEntry('clone', entry)">
                  <template #prefix-icon>
                    <RiFileCopyLine />
                  </template>
                  {{ $t("core.setting.ui_theme.actions.clone") }}
                </VDropdownItem>
                <VDropdownItem @click="handleExport(entry)">
                  <template #prefix-icon>
                    <RiDownload2Line />
                  </template>
                  {{ $t("core.setting.ui_theme.actions.export") }}
                </VDropdownItem>
                <VDropdownItem
                  v-if="entry.override"
                  @click="handleRestore(entry)"
                >
                  <template #prefix-icon>
                    <IconRefreshLine />
                  </template>
                  {{ $t("core.setting.ui_theme.actions.restore") }}
                </VDropdownItem>
                <template v-if="isCustomTheme(entry)">
                  <VDropdownDivider />
                  <VDropdownItem type="danger" @click="handleDelete(entry)">
                    <template #prefix-icon>
                      <IconDeleteBin />
                    </template>
                    {{ $t("core.common.buttons.delete") }}
                  </VDropdownItem>
                </template>
              </template>
            </VDropdown>
          </div>
        </template>
      </VCard>
    </div>

    <UIThemeEditorModal
      v-model:visible="editorVisible"
      :entries="entries"
      :mode="editorMode"
      :entry="editingEntry"
      @saved="handleThemesSaved"
    />
  </VPageShell>
</template>
