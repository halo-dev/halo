<script lang="ts" setup>
import type { Payload } from "@ckpack/vue-color";
import type { Tokens, UITheme, UIThemeOverride } from "@halo-dev/api-client";
import { coreApiClient } from "@halo-dev/api-client";
import {
  Dialog,
  Toast,
  VAlert,
  VButton,
  VModal,
  VSpace,
  VSwitch,
  VTabbar,
} from "@halo-dev/components";
import { useQueryClient } from "@tanstack/vue-query";
import {
  computed,
  nextTick,
  onBeforeUnmount,
  reactive,
  ref,
  toRaw,
  watch,
} from "vue";
import { useI18n } from "vue-i18n";
import { useThemeStore } from "@/stores/theme";
import {
  countTokens,
  diffThemeTokenGroups,
  getThemeAppearance,
  getThemeDisplayName,
  mergeThemeTokenGroups,
  type UIThemeAppearance,
  type UIThemeTokenMode,
} from "@/utils/ui-theme";
import { useUIThemeTokenForm } from "../composables/use-ui-theme-token-form";
import {
  UI_THEME_QUERY_KEY,
  sortUIThemeEntries,
  type UIThemeEntry,
} from "../composables/use-ui-themes";
import { hexToCssColor } from "../ui-theme-color";
import {
  isValidThemeName,
  parseUIThemeOverrideSource,
  parseUIThemeSource,
  serializeUIThemeOverrideSource,
  serializeUIThemeSource,
  type UIThemeSourceError,
} from "../ui-theme-source";
import UIThemeEditorPreview from "./UIThemeEditorPreview.vue";
import UIThemeTokenEditor from "./UIThemeTokenEditor.vue";

type EditorMode = "create" | "clone" | "edit" | "override";
type EditorView = "form" | "source";

const props = withDefaults(
  defineProps<{
    visible: boolean;
    entries?: UIThemeEntry[];
    mode?: EditorMode;
    entry?: UIThemeEntry;
  }>(),
  {
    entries: () => [],
    mode: "create",
    entry: undefined,
  }
);

const emit = defineEmits<{
  (event: "update:visible", value: boolean): void;
  (event: "saved"): void;
}>();

const FORM_ID = "ui-theme-editor-form";
const NAME_PATTERN =
  /^[a-z0-9]([-a-z0-9]*[a-z0-9])?(\.[a-z0-9]([-a-z0-9]*[a-z0-9])?)*$/;

const { t } = useI18n();
const queryClient = useQueryClient();
const themeStore = useThemeStore();

const isSaving = ref(false);
const editorView = ref<EditorView>("form");
const sourceText = ref("");
const sourceError = ref("");
const sourceDirty = ref(false);
let skipSourceApply = false;

const draft = reactive({
  name: "",
  displayName: "",
  userSelectable: true,
  baseName: "",
  appearance: "both" as UIThemeAppearance,
});

const isCreate = computed(() => props.mode === "create");
const isClone = computed(() => props.mode === "clone");
const isEdit = computed(() => props.mode === "edit");
const isOverride = computed(() => props.mode === "override");

const modalTitle = computed(() => {
  if (isOverride.value) {
    return t("core.setting.ui_theme.editor.titles.override", {
      name: props.entry ? getThemeDisplayName(props.entry.theme) : "",
    });
  }
  if (isClone.value) {
    return t("core.setting.ui_theme.editor.titles.clone");
  }
  if (isEdit.value) {
    return t("core.setting.ui_theme.editor.titles.edit");
  }
  return t("core.setting.ui_theme.editor.titles.create");
});

const baseOptions = computed(() => [
  {
    label: t("core.setting.ui_theme.editor.fields.base_theme.blank"),
    value: "",
  },
  ...props.entries.map((entry) => ({
    label: getThemeDisplayName(entry.theme),
    value: entry.theme.metadata.name,
  })),
]);

const activeModes = computed<UIThemeTokenMode[]>(() => {
  if (draft.appearance === "light") {
    return ["shared", "light"];
  }
  if (draft.appearance === "dark") {
    return ["shared", "dark"];
  }
  return ["shared", "light", "dark"];
});

const appearanceOptions = computed(() => [
  {
    label: t("core.setting.ui_theme.editor.fields.appearance.both"),
    value: "both",
  },
  {
    label: t("core.setting.ui_theme.editor.fields.appearance.light"),
    value: "light",
  },
  {
    label: t("core.setting.ui_theme.editor.fields.appearance.dark"),
    value: "dark",
  },
]);

const tokenModeOptions = computed(() =>
  [
    {
      id: "shared",
      label: t("core.setting.ui_theme.editor.tokens.shared"),
    },
    {
      id: "light",
      label: t("core.setting.ui_theme.editor.tokens.light"),
    },
    {
      id: "dark",
      label: t("core.setting.ui_theme.editor.tokens.dark"),
    },
  ].filter((option) =>
    activeModes.value.includes(option.id as UIThemeTokenMode)
  )
);

const editorViewOptions = computed(() => [
  {
    id: "form",
    label: t("core.setting.ui_theme.editor.views.form"),
  },
  {
    id: "source",
    label: t("core.setting.ui_theme.editor.views.source"),
  },
]);

const fallbackEntry = computed(
  () =>
    props.entries.find((entry) => entry.theme.metadata.name === "default") ??
    props.entries.find((entry) => entry.theme.metadata.name === draft.baseName)
);

const {
  tokenMode,
  search,
  values,
  customRows,
  initialTokens,
  originalTokens,
  resetValueState,
  resetViewState,
  setBaseTokens,
  isGroupOpen,
  toggleGroup,
  groups,
  visibleCustomRows,
  isChanged,
  revertToken,
  addCustomRow,
  removeCustomRow,
  collectTokens,
  changedCount,
  draftTokenGroups,
  previewTokens: buildPreviewTokens,
  currentModeVariables,
} = useUIThemeTokenForm({
  isOverride,
  activeModes,
  fallbackEntry,
});

function cloneThemeName(baseName: string) {
  const existing = new Set(
    props.entries.map((entry) => entry.theme.metadata.name)
  );
  let candidate = "";
  let index = 1;
  do {
    const suffix = index === 1 ? "-copy" : `-copy-${index}`;
    candidate = `${baseName.slice(0, 63 - suffix.length)}${suffix}`;
    index += 1;
  } while (existing.has(candidate));
  return candidate;
}

function resetDraft() {
  const entry = props.entry;
  const sourceTokens = isOverride.value
    ? entry?.tokens
    : isClone.value
      ? entry?.tokens
      : isEdit.value
        ? entry?.theme.spec?.tokens
        : props.entries.find(
            (item) => item.theme.metadata.name === draft.baseName
          )?.tokens;

  if (isCreate.value) {
    const initialBase =
      props.entries.find((item) => item.theme.metadata.name === "default")
        ?.theme.metadata.name ??
      props.entries[0]?.theme.metadata.name ??
      "";
    draft.baseName = initialBase;
  } else if (isClone.value) {
    draft.baseName = entry?.theme.metadata.name ?? "";
  } else {
    draft.baseName = "";
  }

  const effectiveSource = isCreate.value
    ? props.entries.find((item) => item.theme.metadata.name === draft.baseName)
        ?.tokens
    : sourceTokens;

  draft.name = isEdit.value ? (entry?.theme.metadata.name ?? "") : "";
  draft.displayName =
    (isClone.value || isEdit.value ? entry?.theme.spec?.displayName : "") ?? "";
  draft.userSelectable =
    (isClone.value || isEdit.value
      ? entry?.theme.spec?.userSelectable
      : true) !== false;
  draft.appearance =
    isClone.value || isEdit.value || isOverride.value
      ? getThemeAppearance(entry?.theme ?? {})
      : getThemeAppearance(
          props.entries.find(
            (item) => item.theme.metadata.name === draft.baseName
          )?.theme ?? {}
        );

  if (isClone.value) {
    draft.name = cloneThemeName(entry?.theme.metadata.name ?? "");
    draft.displayName = `${entry ? getThemeDisplayName(entry.theme) : ""} ${t(
      "core.setting.ui_theme.editor.copy_suffix"
    )}`.slice(0, 100);
  }

  initialTokens.value = effectiveSource;
  originalTokens.value = isOverride.value
    ? entry?.theme.spec?.tokens
    : effectiveSource;
  resetValueState(effectiveSource);
  resetViewState();
  editorView.value = "form";
  sourceText.value = "";
  sourceError.value = "";
  sourceDirty.value = false;
}

watch(
  () => props.visible,
  (visible) => {
    if (visible) {
      resetDraft();
    } else {
      themeStore.clearPreview();
    }
  },
  { immediate: true }
);

onBeforeUnmount(() => {
  themeStore.clearPreview();
});

watch(
  () => draft.appearance,
  () => {
    if (!activeModes.value.includes(tokenMode.value)) {
      tokenMode.value = "shared";
    }
  }
);

function handleBaseChange(value: string | undefined) {
  const themeName = value ?? "";
  const base = props.entries.find(
    (entry) => entry.theme.metadata.name === themeName
  );
  draft.appearance = getThemeAppearance(base?.theme ?? {});
  setBaseTokens(base?.tokens);
}

function serializeCurrentSource() {
  if (isOverride.value) {
    return serializeUIThemeOverrideSource(
      diffThemeTokenGroups(originalTokens.value, draftTokenGroups.value)
    );
  }
  return serializeUIThemeSource({
    name: draft.name,
    displayName: draft.displayName,
    appearance: draft.appearance,
    userSelectable: draft.userSelectable,
    tokens: draftTokenGroups.value,
  });
}

function setSourceError(error: UIThemeSourceError) {
  sourceError.value = t(error.messageKey, error.params ?? {});
}

function applySource(text = sourceText.value) {
  if (isOverride.value) {
    const result = parseUIThemeOverrideSource(text, draft.appearance);
    if (!result.ok) {
      setSourceError(result);
      return false;
    }
    resetValueState(
      mergeThemeTokenGroups(originalTokens.value, result.data.tokens)
    );
    sourceError.value = "";
    return true;
  }

  const result = parseUIThemeSource(text, { draft: true });
  if (!result.ok) {
    setSourceError(result);
    return false;
  }
  if (isEdit.value && result.data.name && result.data.name !== draft.name) {
    sourceError.value = t(
      "core.setting.ui_theme.editor.source.errors.name_immutable"
    );
    return false;
  }
  if (!isEdit.value) {
    draft.name = result.data.name ?? "";
  }
  draft.displayName = result.data.displayName;
  draft.appearance = result.data.appearance;
  draft.userSelectable = result.data.userSelectable;
  resetValueState(result.data.tokens);
  sourceError.value = "";
  return true;
}

function switchEditorView(view: string | number) {
  if (view !== "form" && view !== "source") {
    return;
  }
  if (view === editorView.value) {
    return;
  }
  if (view === "source") {
    sourceText.value = serializeCurrentSource();
    skipSourceApply = true;
    void nextTick(() => {
      skipSourceApply = false;
    });
    sourceError.value = "";
    sourceDirty.value = false;
    editorView.value = "source";
    return;
  }
  if (sourceDirty.value) {
    if (!applySource()) {
      return;
    }
  }
  editorView.value = "form";
}

function formatSource() {
  if (!applySource()) {
    return;
  }
  sourceText.value = serializeCurrentSource();
}

watch(sourceText, (value) => {
  if (!skipSourceApply && editorView.value === "source") {
    sourceDirty.value = true;
    applySource(value);
  }
});

function previewTokens(appearance: "light" | "dark") {
  return buildPreviewTokens(appearance);
}

function previewDraft(appearance: "light" | "dark") {
  themeStore.previewTheme({
    appearance,
    tokens: previewTokens(appearance),
  });
}

function updateTokenValue(
  mode: UIThemeTokenMode,
  token: string,
  value: string
) {
  values[mode][token] = value;
}

function updateCustomRow(id: number, field: "key" | "value", value: string) {
  const row = customRows[tokenMode.value].find((item) => item.id === id);
  if (row) {
    row[field] = value;
  }
}

function handleColorChange(token: string, payload: Payload) {
  const alpha = payload.a < 1 ? `${Math.round(payload.a * 100)}%` : undefined;
  values[tokenMode.value][token] = hexToCssColor(payload.hex, alpha);
}

async function saveOverride(tokens: Tokens): Promise<{
  result: "saved" | "restored" | "unchanged";
  override?: UIThemeOverride;
}> {
  const entry = props.entry;
  if (!entry) {
    return { result: "unchanged" };
  }
  const diff = diffThemeTokenGroups(entry.theme.spec?.tokens, tokens);
  if (countTokens(diff) === 0) {
    if (entry.override) {
      await coreApiClient.ui.themeOverride.deleteUIThemeOverride({
        name: entry.theme.metadata.name,
      });
      return { result: "restored" };
    }
    return { result: "unchanged" };
  }

  const override: UIThemeOverride = entry.override
    ? {
        ...structuredClone(toRaw(entry.override)),
        spec: {
          tokens: diff,
        },
      }
    : {
        apiVersion: "ui.halo.run/v1alpha1",
        kind: "UIThemeOverride",
        metadata: {
          name: entry.theme.metadata.name,
        },
        spec: {
          tokens: diff,
        },
      };

  if (entry.override) {
    const { data } = await coreApiClient.ui.themeOverride.updateUIThemeOverride(
      {
        name: entry.theme.metadata.name,
        uIThemeOverride: override,
      }
    );
    return { result: "saved", override: data };
  } else {
    const { data } = await coreApiClient.ui.themeOverride.createUIThemeOverride(
      {
        uIThemeOverride: override,
      }
    );
    return { result: "saved", override: data };
  }
}

async function saveTheme(tokens: Tokens) {
  const source = isEdit.value ? props.entry?.theme : undefined;
  const theme: UITheme = source
    ? structuredClone(toRaw(source))
    : {
        apiVersion: "ui.halo.run/v1alpha1",
        kind: "UITheme",
        metadata: {
          name: draft.name.trim(),
        },
        spec: {
          displayName: "",
          tokens: {},
        },
      };

  theme.metadata.name = source?.metadata.name ?? draft.name.trim();
  theme.spec = {
    ...theme.spec,
    displayName: draft.displayName.trim(),
    appearance: draft.appearance,
    formatVersion: theme.spec?.formatVersion ?? 1,
    userSelectable: draft.userSelectable,
    tokens,
  };

  if (source) {
    const { data } = await coreApiClient.ui.theme.updateUITheme({
      name: theme.metadata.name,
      uITheme: theme,
    });
    return data;
  } else {
    const { data } = await coreApiClient.ui.theme.createUITheme({
      uITheme: theme,
    });
    return data;
  }
}

function updateThemeEntryCache(theme: UITheme, override?: UIThemeOverride) {
  const entry: UIThemeEntry = {
    theme,
    override,
    tokens: mergeThemeTokenGroups(theme.spec?.tokens, override?.spec?.tokens),
  };
  queryClient.setQueryData<UIThemeEntry[]>(UI_THEME_QUERY_KEY, (items) => {
    if (!items) {
      return items;
    }
    const exists = items.some(
      (item) => item.theme.metadata.name === theme.metadata.name
    );
    const next = exists
      ? items.map((item) =>
          item.theme.metadata.name === theme.metadata.name ? entry : item
        )
      : [...items, entry];
    return sortUIThemeEntries(next);
  });
  void queryClient.invalidateQueries({
    queryKey: UI_THEME_QUERY_KEY,
    refetchType: "none",
  });
}

async function handleSave() {
  isSaving.value = true;
  try {
    if (editorView.value === "source" && !applySource()) {
      throw new Error(
        sourceError.value || t("core.setting.ui_theme.editor.source.invalid")
      );
    }
    if (!isEdit.value && !isOverride.value) {
      const name = draft.name.trim();
      if (!name) {
        throw new Error(
          t("core.setting.ui_theme.editor.source.errors.name_required")
        );
      }
      if (!isValidThemeName(name)) {
        throw new Error(
          t("core.setting.ui_theme.editor.source.errors.name_invalid")
        );
      }
    }
    const tokens = collectTokens();
    let result: "saved" | "restored" | "unchanged" = "saved";
    if (isOverride.value) {
      const saved = await saveOverride(tokens);
      result = saved.result;
      if (props.entry) {
        updateThemeEntryCache(props.entry.theme, saved.override);
      }
    } else {
      if (!draft.displayName.trim() || draft.displayName.trim().length > 100) {
        throw new Error(
          t("core.setting.ui_theme.editor.fields.display_name.validation")
        );
      }
      const savedTheme = await saveTheme(tokens);
      updateThemeEntryCache(
        savedTheme,
        isEdit.value ? props.entry?.override : undefined
      );
    }
    Toast.success(
      result === "restored"
        ? t("core.setting.ui_theme.restore.success")
        : t("core.common.toast.save_success")
    );
    emit("saved");
    emit("update:visible", false);
  } catch (error) {
    console.error("Failed to save UI theme.", error);
    Toast.error(
      error instanceof Error
        ? error.message
        : t("core.common.toast.save_failed_and_retry")
    );
  } finally {
    isSaving.value = false;
  }
}

function resetAll() {
  resetValueState(originalTokens.value);
  if (editorView.value === "source") {
    skipSourceApply = true;
    sourceText.value = serializeCurrentSource();
    sourceError.value = "";
    sourceDirty.value = false;
    void nextTick(() => {
      skipSourceApply = false;
    });
  }
}

function deleteOverride() {
  const entry = props.entry;
  if (!entry?.override) {
    return;
  }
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
        updateThemeEntryCache(entry.theme);
        Toast.success(t("core.setting.ui_theme.restore.success"));
        emit("saved");
        emit("update:visible", false);
      } catch (error) {
        console.error("Failed to delete UI theme override.", error);
        Toast.error(t("core.common.toast.operation_failed"));
      }
    },
  });
}

function close() {
  if (isSaving.value) {
    return;
  }
  emit("update:visible", false);
}
</script>

<template>
  <VModal
    :visible="visible"
    :title="modalTitle"
    :width="1120"
    height="calc(100vh - 40px)"
    @update:visible="emit('update:visible', $event)"
  >
    <FormKit
      :id="FORM_ID"
      :name="FORM_ID"
      type="form"
      :config="{ validationVisibility: 'submit' }"
      @submit="handleSave"
    >
      <div class="grid gap-5 lg:grid-cols-[minmax(0,1fr)_300px]">
        <div class="min-w-0">
          <div class="mb-4 w-fit">
            <VTabbar
              :active-id="editorView"
              :items="editorViewOptions"
              variant="outline"
              @update:active-id="switchEditorView"
            />
          </div>

          <VAlert
            v-if="isOverride"
            class="mb-4"
            color="primary"
            :closable="false"
            :title="t('core.setting.ui_theme.editor.override.notice_title')"
            :description="
              t('core.setting.ui_theme.editor.override.notice', {
                name: entry ? getThemeDisplayName(entry.theme) : '',
                count: changedCount,
              })
            "
          />

          <template v-if="editorView === 'form'">
            <div v-if="!isOverride" class="grid gap-4 sm:grid-cols-2">
              <FormKit
                v-model="draft.name"
                type="text"
                name="name"
                :label="t('core.setting.ui_theme.editor.fields.name.label')"
                :help="t('core.setting.ui_theme.editor.fields.name.help')"
                :disabled="isEdit"
                :validation="[
                  ['required'],
                  ['length', 1, 63],
                  ['matches', NAME_PATTERN],
                ]"
                :validation-messages="{
                  matches: t(
                    'core.setting.ui_theme.editor.fields.name.validation'
                  ),
                }"
              />
              <FormKit
                v-if="isCreate || isClone"
                v-model="draft.baseName"
                type="select"
                name="baseTheme"
                :label="
                  t('core.setting.ui_theme.editor.fields.base_theme.label')
                "
                :help="t('core.setting.ui_theme.editor.fields.base_theme.help')"
                :options="baseOptions"
                @update:model-value="handleBaseChange"
              />
              <FormKit
                v-model="draft.displayName"
                type="text"
                name="displayName"
                :label="
                  t('core.setting.ui_theme.editor.fields.display_name.label')
                "
                validation="required|length:1,100"
              />
              <FormKit
                v-model="draft.appearance"
                type="select"
                name="appearance"
                :label="
                  t('core.setting.ui_theme.editor.fields.appearance.label')
                "
                :help="t('core.setting.ui_theme.editor.fields.appearance.help')"
                :options="appearanceOptions"
              />
              <div class="flex items-center sm:col-span-2">
                <VSwitch
                  v-model="draft.userSelectable"
                  :label="
                    t(
                      'core.setting.ui_theme.editor.fields.user_selectable.label'
                    )
                  "
                />
              </div>
            </div>

            <UIThemeTokenEditor
              v-model:search="search"
              :groups="groups"
              :custom-rows="visibleCustomRows"
              :token-mode="tokenMode"
              :token-mode-options="tokenModeOptions"
              :values="values"
              :current-mode-variables="currentModeVariables"
              :changed-count="changedCount"
              :is-group-open="isGroupOpen"
              :is-changed="isChanged"
              @update:token-mode="tokenMode = $event"
              @toggle-group="toggleGroup"
              @update-value="updateTokenValue"
              @revert="revertToken"
              @add-custom="addCustomRow"
              @remove-custom="removeCustomRow"
              @update-custom="updateCustomRow"
              @color-change="handleColorChange"
            />
          </template>

          <div v-else class="space-y-3">
            <VAlert
              v-if="sourceError"
              color="danger"
              :closable="false"
              :title="t('core.setting.ui_theme.editor.source.invalid')"
              :description="sourceError"
            />
            <div class="ui-theme-source-editor">
              <FormKit
                v-model="sourceText"
                type="code"
                name="source"
                language="json"
                :label="t('core.setting.ui_theme.editor.views.source')"
                height="calc(100vh - 340px)"
              />
            </div>
            <div class="flex items-center justify-between gap-3">
              <p class="text-foreground-muted text-xs">
                {{ t("core.setting.ui_theme.editor.source.live_help") }}
              </p>
              <VButton size="sm" @click="formatSource">
                {{ t("core.setting.ui_theme.editor.source.format") }}
              </VButton>
            </div>
          </div>
        </div>

        <UIThemeEditorPreview
          :active-modes="activeModes"
          :appearance="draft.appearance"
          :preview-tokens="previewTokens"
          :is-override="isOverride"
          :entry-name="entry ? getThemeDisplayName(entry.theme) : ''"
          :has-override="Boolean(entry?.override)"
          @preview="previewDraft"
          @clear="themeStore.clearPreview()"
          @reset-all="resetAll"
          @delete-override="deleteOverride"
        />
      </div>
    </FormKit>

    <template #footer>
      <VSpace>
        <VButton
          color="primary"
          :loading="isSaving"
          @click="$formkit.submit(FORM_ID)"
        >
          {{ t("core.common.buttons.save") }}
        </VButton>
        <VButton @click="close">
          {{ t("core.common.buttons.cancel") }}
        </VButton>
      </VSpace>
    </template>
  </VModal>
</template>

<style scoped>
.ui-theme-source-editor :deep(.formkit-inner) {
  width: 100%;
  max-width: none;
}
</style>
