<script lang="ts" setup>
import { coreApiClient } from "@halo-dev/api-client";
import {
  Dialog,
  IconAddCircle,
  IconArrowLeft,
  IconDeleteBin,
  IconPalette,
  IconRiPencilFill,
  Toast,
  IconUpload,
  VButton,
  VCard,
  VEmpty,
  VLoading,
  VPageHeader,
  VPageShell,
  VTag,
} from "@halo-dev/components";
import { useQueryClient } from "@tanstack/vue-query";
import { computed, ref } from "vue";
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
import { parseUIThemeYaml, serializeUIThemeYaml } from "./ui-theme-yaml";

type EditorMode = "create" | "clone" | "edit" | "override";

const { t } = useI18n();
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

function openCreate() {
  editorMode.value = "create";
  editingEntry.value = undefined;
  editorVisible.value = true;
}

function openWithEntry(mode: EditorMode, entry: UIThemeEntry) {
  editorMode.value = mode;
  editingEntry.value = entry;
  editorVisible.value = true;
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
  Dialog.warning({
    title: t("core.setting.ui_theme.delete.title"),
    description: t("core.setting.ui_theme.delete.description", {
      name: getThemeDisplayName(entry.theme),
    }),
    onConfirm: async () => {
      try {
        await coreApiClient.uiTheme.deleteUITheme({
          name: entry.theme.metadata.name,
        });
        updateThemeCache((items) =>
          items.filter(
            (item) => item.theme.metadata.name !== entry.theme.metadata.name
          )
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
  Dialog.warning({
    title: t("core.setting.ui_theme.restore.title"),
    description: t("core.setting.ui_theme.restore.description", {
      name: getThemeDisplayName(entry.theme),
    }),
    confirmText: t("core.setting.ui_theme.restore.confirm"),
    onConfirm: async () => {
      try {
        await coreApiClient.uiThemeOverride.deleteUIThemeOverride({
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

function uniqueThemeName(name: string) {
  const names = new Set(
    entries.value.map((entry) => entry.theme.metadata.name)
  );
  if (!names.has(name)) {
    return name;
  }
  let suffix = 1;
  let candidate = `${name}-imported`;
  while (names.has(candidate)) {
    suffix += 1;
    candidate = `${name}-imported-${suffix}`;
  }
  return candidate;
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
    const result = parseUIThemeYaml(await file.text());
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
          "core.setting.ui_theme.editor.yaml.errors.name_required"
        ),
      });
      return;
    }

    const name = uniqueThemeName(result.data.name);
    const { data: theme } = await coreApiClient.uiTheme.createUITheme({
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
    const content = serializeUIThemeYaml({
      name: entry.theme.metadata.name,
      displayName: getThemeDisplayName(entry.theme),
      appearance: getThemeAppearance(entry.theme),
      userSelectable: entry.theme.spec?.userSelectable !== false,
      tokens: entry.tokens,
    });
    const url = URL.createObjectURL(
      new Blob([content], { type: "application/yaml;charset=utf-8" })
    );
    const link = document.createElement("a");
    link.href = url;
    link.download = `${entry.theme.metadata.name}.yaml`;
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
            :route="{ name: 'SystemSetting', query: { tab: 'uiTheme' } }"
          >
            <template #icon>
              <IconArrowLeft />
            </template>
            {{ $t("core.common.buttons.back") }}
          </VButton>
          <input
            ref="importInput"
            class="hidden"
            type="file"
            accept=".yaml,.yml,.json"
            @change="handleImportFile"
          />
          <VButton
            size="sm"
            :loading="isImporting"
            :disabled="isLoading"
            @click="triggerImport"
          >
            <template #icon>
              <IconUpload />
            </template>
            {{ $t("core.setting.ui_theme.import") }}
          </VButton>
          <VButton size="sm" color="primary" @click="openCreate">
            <template #icon>
              <IconAddCircle />
            </template>
            {{ $t("core.setting.ui_theme.create") }}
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
        :title="getThemeDisplayName(entry.theme)"
      >
        <template #actions>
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
        </template>

        <div class="grid gap-3 sm:grid-cols-2">
          <UIThemePreview
            v-if="supportsLight(entry)"
            :tokens="lightTokens(entry)"
            appearance="light"
            :label="$t('core.setting.ui_theme.light_preview')"
          />
          <UIThemePreview
            v-if="supportsDark(entry)"
            :tokens="darkTokens(entry)"
            appearance="dark"
            :label="$t('core.setting.ui_theme.dark_preview')"
          />
        </div>

        <template #footer>
          <div class="flex flex-wrap items-center justify-end gap-3">
            <div class="flex flex-wrap items-center gap-2">
              <VButton
                v-if="entry.override"
                size="sm"
                variant="ghost"
                @click="handleRestore(entry)"
              >
                {{ $t("core.setting.ui_theme.actions.restore") }}
              </VButton>
              <VButton size="sm" @click="openWithEntry('clone', entry)">
                <template #icon>
                  <RiFileCopyLine />
                </template>
                {{ $t("core.setting.ui_theme.actions.clone") }}
              </VButton>
              <VButton
                v-if="!isCustomTheme(entry)"
                size="sm"
                @click="openWithEntry('override', entry)"
              >
                <template #icon>
                  <IconRiPencilFill />
                </template>
                {{
                  entry.override
                    ? $t("core.setting.ui_theme.actions.edit_override")
                    : $t("core.setting.ui_theme.actions.customize")
                }}
              </VButton>
              <template v-if="isCustomTheme(entry)">
                <VButton size="sm" @click="openWithEntry('edit', entry)">
                  <template #icon>
                    <IconRiPencilFill />
                  </template>
                  {{ $t("core.common.buttons.edit") }}
                </VButton>
              </template>
              <VButton size="sm" variant="ghost" @click="handleExport(entry)">
                <template #icon>
                  <RiDownload2Line />
                </template>
                {{ $t("core.setting.ui_theme.actions.export") }}
              </VButton>
              <VButton
                v-if="isCustomTheme(entry)"
                size="sm"
                color="danger"
                variant="ghost"
                @click="handleDelete(entry)"
              >
                <template #icon>
                  <IconDeleteBin />
                </template>
                {{ $t("core.common.buttons.delete") }}
              </VButton>
            </div>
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
