<script lang="ts" setup>
import { Sketch, type Payload } from "@ckpack/vue-color";
import type { Tokens, UITheme, UIThemeOverride } from "@halo-dev/api-client";
import { coreApiClient } from "@halo-dev/api-client";
import {
  Dialog,
  IconAddCircle,
  IconCheck,
  IconDeleteBin,
  IconRefreshLine,
  Toast,
  VAlert,
  VButton,
  VModal,
  VPopover,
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
import UIThemePreview from "@/components/UIThemePreview.vue";
import { useThemeStore } from "@/stores/theme";
import {
  countTokens,
  diffThemeTokenGroups,
  getThemeAppearance,
  getThemeDisplayName,
  isSafeToken,
  mergeThemeTokenGroups,
  mergeThemeTokens,
  type UIThemeAppearance,
  type UIThemeTokenMode,
} from "@/utils/ui-theme";
import {
  UI_THEME_QUERY_KEY,
  sortUIThemeEntries,
  type UIThemeEntry,
} from "../composables/use-ui-themes";
import {
  isValidThemeName,
  parseUIThemeOverrideSource,
  parseUIThemeSource,
  serializeUIThemeOverrideSource,
  serializeUIThemeSource,
  type UIThemeSourceError,
} from "../ui-theme-source";
import { tokensForMode, UI_THEME_TOKEN_GROUPS } from "../ui-theme-tokens";

type EditorMode = "create" | "clone" | "edit" | "override";
type EditorView = "form" | "source";

interface CustomTokenRow {
  id: number;
  key: string;
  value: string;
}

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
const MODES: UIThemeTokenMode[] = ["shared", "light", "dark"];

const { t } = useI18n();
const queryClient = useQueryClient();
const themeStore = useThemeStore();

const tokenMode = ref<UIThemeTokenMode>("shared");
const search = ref("");
const isSaving = ref(false);
const closedGroups = ref<string[]>([]);
const editorView = ref<EditorView>("form");
const sourceText = ref("");
const sourceError = ref("");
const sourceDirty = ref(false);
let skipSourceApply = false;
let nextCustomId = 1;

const draft = reactive({
  name: "",
  displayName: "",
  userSelectable: true,
  baseName: "",
  appearance: "both" as UIThemeAppearance,
});

const values = reactive<Record<UIThemeTokenMode, Record<string, string>>>({
  shared: {},
  light: {},
  dark: {},
});

const customRows = reactive<Record<UIThemeTokenMode, CustomTokenRow[]>>({
  shared: [],
  light: [],
  dark: [],
});

const initialTokens = ref<Tokens>();
const originalTokens = ref<Tokens>();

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

function catalogTokens(mode: UIThemeTokenMode) {
  return tokensForMode(mode);
}

function resetValueState(tokens?: Tokens) {
  for (const mode of MODES) {
    const next: Record<string, string> = {};
    for (const definition of catalogTokens(mode)) {
      next[definition.token] = tokens?.[mode]?.[definition.token] ?? "";
    }
    values[mode] = next;

    const catalogNames = new Set(
      catalogTokens(mode).map((definition) => definition.token)
    );
    customRows[mode] = Object.entries(tokens?.[mode] ?? {})
      .filter(([name]) => !catalogNames.has(name))
      .map(([key, value]) => ({
        id: nextCustomId++,
        key,
        value,
      }));
  }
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
    draft.name = `${entry?.theme.metadata.name}-copy`;
    draft.displayName = `${entry ? getThemeDisplayName(entry.theme) : ""} ${t(
      "core.setting.ui_theme.editor.copy_suffix"
    )}`;
  }

  initialTokens.value = effectiveSource;
  originalTokens.value = isOverride.value
    ? entry?.theme.spec?.tokens
    : effectiveSource;
  resetValueState(effectiveSource);
  tokenMode.value = "shared";
  search.value = "";
  closedGroups.value = [];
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
  initialTokens.value = base?.tokens;
  originalTokens.value = base?.tokens;
  resetValueState(base?.tokens);
}

function isGroupOpen(id: string) {
  return !closedGroups.value.includes(id);
}

function toggleGroup(id: string) {
  if (isGroupOpen(id)) {
    closedGroups.value = [...closedGroups.value, id];
  } else {
    closedGroups.value = closedGroups.value.filter((item) => item !== id);
  }
}

const normalizedSearch = computed(() => search.value.trim().toLowerCase());

function matchesSearch(token: string, label: string) {
  if (!normalizedSearch.value) {
    return true;
  }
  return (
    token.toLowerCase().includes(normalizedSearch.value) ||
    label.toLowerCase().includes(normalizedSearch.value)
  );
}

const groups = computed(() =>
  UI_THEME_TOKEN_GROUPS.filter((group) => group.id !== "custom")
    .map((group) => ({
      ...group,
      tokens: catalogTokens(tokenMode.value).filter(
        (definition) =>
          definition.group === group.id &&
          matchesSearch(definition.token, t(definition.labelKey))
      ),
    }))
    .filter((group) => group.tokens.length > 0)
);

const visibleCustomRows = computed(() =>
  customRows[tokenMode.value].filter((row) => {
    if (!normalizedSearch.value) {
      return true;
    }
    return (
      row.key.toLowerCase().includes(normalizedSearch.value) ||
      row.value.toLowerCase().includes(normalizedSearch.value)
    );
  })
);

function originalValue(mode: UIThemeTokenMode, token: string) {
  return originalTokens.value?.[mode]?.[token] ?? "";
}

function isChanged(mode: UIThemeTokenMode, token: string) {
  const current = values[mode][token] ?? "";
  return current !== originalValue(mode, token);
}

function revertToken(mode: UIThemeTokenMode, token: string) {
  values[mode][token] = originalValue(mode, token);
}

function addCustomRow() {
  customRows[tokenMode.value].push({
    id: nextCustomId++,
    key: "",
    value: "",
  });
}

function removeCustomRow(id: number) {
  const rows = customRows[tokenMode.value];
  const index = rows.findIndex((row) => row.id === id);
  if (index >= 0) {
    rows.splice(index, 1);
  }
}

function collectTokens() {
  const result: Required<Tokens> = {
    shared: {},
    light: {},
    dark: {},
  };
  const catalogNames = new Set(
    catalogTokens("shared")
      .concat(catalogTokens("light"))
      .concat(catalogTokens("dark"))
      .map((definition) => definition.token)
  );

  for (const mode of activeModes.value) {
    for (const definition of catalogTokens(mode)) {
      const value = (values[mode][definition.token] ?? "").trim();
      if (!value) {
        continue;
      }
      if (!isSafeToken(definition.token, value)) {
        throw new Error(
          t("core.setting.ui_theme.editor.tokens.validation.invalid_value", {
            name: definition.token,
          })
        );
      }
      result[mode][definition.token] = value;
    }

    for (const row of customRows[mode]) {
      const key = row.key.trim();
      const value = row.value.trim();
      if (!key && !value) {
        continue;
      }
      if (!key || !value) {
        throw new Error(
          t("core.setting.ui_theme.editor.tokens.validation.incomplete", {
            mode: t(`core.setting.ui_theme.editor.tokens.${mode}`),
          })
        );
      }
      if (catalogNames.has(key) || result[mode][key] !== undefined) {
        throw new Error(
          t("core.setting.ui_theme.editor.tokens.validation.duplicate", {
            name: key,
          })
        );
      }
      if (!/^--ui-[a-zA-Z0-9-]+$/.test(key)) {
        throw new Error(
          t("core.setting.ui_theme.editor.tokens.validation.invalid_name", {
            name: key,
          })
        );
      }
      if (!isSafeToken(key, value)) {
        throw new Error(
          t("core.setting.ui_theme.editor.tokens.validation.invalid_value", {
            name: key,
          })
        );
      }
      result[mode][key] = value;
    }
  }

  return result;
}

const changedCount = computed(() => {
  let count = 0;
  for (const mode of activeModes.value) {
    for (const definition of catalogTokens(mode)) {
      if (isChanged(mode, definition.token)) {
        count += 1;
      }
    }
    for (const row of customRows[mode]) {
      if (!row.key && !row.value) {
        continue;
      }
      const baseValue = originalTokens.value?.[mode]?.[row.key] ?? "";
      if (row.key && row.value.trim() !== baseValue.trim()) {
        count += 1;
      }
    }
  }
  return count;
});

const draftTokenGroups = computed<Tokens>(() => {
  try {
    return collectTokens();
  } catch {
    const result: Required<Tokens> = {
      shared: {},
      light: {},
      dark: {},
    };
    for (const mode of activeModes.value) {
      for (const definition of catalogTokens(mode)) {
        const value = (values[mode][definition.token] ?? "").trim();
        if (value && isSafeToken(definition.token, value)) {
          result[mode][definition.token] = value;
        }
      }
    }
    return result;
  }
});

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
      "core.setting.ui_theme.editor.yaml.errors.name_immutable"
    );
    return false;
  }
  if (!isEdit.value && result.data.name) {
    draft.name = result.data.name;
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
    applySource();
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
  const base = fallbackEntry.value?.tokens;
  const merged = mergeThemeTokenGroups(base, draftTokenGroups.value);
  return mergeThemeTokens({ tokens: merged }, appearance);
}

function previewDraft(appearance: "light" | "dark") {
  themeStore.previewTheme({
    appearance,
    tokens: previewTokens(appearance),
  });
}

function modeVariables(mode: UIThemeTokenMode) {
  const base = fallbackEntry.value?.tokens;
  const merged = mergeThemeTokenGroups(base, draftTokenGroups.value);
  const tokens: Record<string, string> = {};
  for (const [name, value] of Object.entries(merged.shared ?? {})) {
    if (isSafeToken(name, value)) {
      tokens[name] = value;
    }
  }
  for (const [name, value] of Object.entries(merged[mode] ?? {})) {
    if (isSafeToken(name, value)) {
      tokens[name] = value;
    }
  }
  return tokens;
}

const currentModeVariables = computed(() => modeVariables(tokenMode.value));

function alphaFromValue(value: string) {
  return value.match(/\/\s*([0-9.]+%?)\s*\)/)?.[1];
}

function alphaToHex(alpha: string) {
  const value = alpha.endsWith("%")
    ? Number.parseFloat(alpha) / 100
    : Number.parseFloat(alpha);
  return Math.round(value * 255)
    .toString(16)
    .padStart(2, "0");
}

function hexToCssColor(hex: string, alpha?: string) {
  const normalized = hex.replace("#", "");
  const red = Number.parseInt(normalized.slice(0, 2), 16);
  const green = Number.parseInt(normalized.slice(2, 4), 16);
  const blue = Number.parseInt(normalized.slice(4, 6), 16);
  return alpha ? `rgb(${red} ${green} ${blue} / ${alpha})` : hex;
}

function resolveColorToHex(value: string, variables: Record<string, string>) {
  if (!value) {
    return "#000000"; // design-token-allow
  }

  const probe = document.createElement("div");
  probe.style.cssText =
    "position:fixed;left:-9999px;top:-9999px;width:1px;height:1px;pointer-events:none;";
  for (const [name, variable] of Object.entries(variables)) {
    probe.style.setProperty(name, variable);
  }
  probe.style.backgroundColor = value;
  document.body.appendChild(probe);
  const resolved = getComputedStyle(probe).backgroundColor;
  probe.remove();

  const canvas = document.createElement("canvas");
  canvas.width = 1;
  canvas.height = 1;
  const context = canvas.getContext("2d");
  if (!context) {
    return "#000000"; // design-token-allow
  }
  context.fillStyle = resolved;
  context.fillRect(0, 0, 1, 1);
  const [red, green, blue] = context.getImageData(0, 0, 1, 1).data;
  const hex = `#${[red, green, blue]
    .map((channel) => channel.toString(16).padStart(2, "0"))
    .join("")}`;
  const alpha = alphaFromValue(value);
  return alpha ? `${hex}${alphaToHex(alpha)}` : hex;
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
      await coreApiClient.uiThemeOverride.deleteUIThemeOverride({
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
    const { data } = await coreApiClient.uiThemeOverride.updateUIThemeOverride({
      name: entry.theme.metadata.name,
      uIThemeOverride: override,
    });
    return { result: "saved", override: data };
  } else {
    const { data } = await coreApiClient.uiThemeOverride.createUIThemeOverride({
      uIThemeOverride: override,
    });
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
    const { data } = await coreApiClient.uiTheme.updateUITheme({
      name: theme.metadata.name,
      uITheme: theme,
    });
    return data;
  } else {
    const { data } = await coreApiClient.uiTheme.createUITheme({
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
        sourceError.value || t("core.setting.ui_theme.editor.yaml.invalid")
      );
    }
    if (!isEdit.value && !isOverride.value) {
      const name = draft.name.trim();
      if (!name) {
        throw new Error(
          t("core.setting.ui_theme.editor.yaml.errors.name_required")
        );
      }
      if (!isValidThemeName(name)) {
        throw new Error(
          t("core.setting.ui_theme.editor.yaml.errors.name_invalid")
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
  resetValueState(initialTokens.value);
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
      await coreApiClient.uiThemeOverride.deleteUIThemeOverride({
        name: entry.theme.metadata.name,
      });
      updateThemeEntryCache(entry.theme);
      Toast.success(t("core.setting.ui_theme.restore.success"));
      emit("saved");
      emit("update:visible", false);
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
          <div class="mb-4">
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

            <div class="mt-5">
              <div class="mb-2.5 flex flex-wrap items-center gap-2">
                <h3 class="text-foreground text-sm font-medium">
                  {{ t("core.setting.ui_theme.editor.tokens.title") }}
                </h3>
                <span
                  class="bg-surface-muted text-foreground-muted rounded-full px-1.5 py-0.5 text-[10px]"
                >
                  {{
                    t("core.setting.ui_theme.editor.tokens.changed", {
                      count: changedCount,
                    })
                  }}
                </span>
                <span
                  class="text-foreground-muted w-full text-xs sm:ml-auto sm:w-auto"
                >
                  {{ t("core.setting.ui_theme.editor.tokens.help") }}
                </span>
              </div>

              <div class="mb-3 flex flex-wrap items-center gap-2">
                <VTabbar
                  v-model:active-id="tokenMode"
                  :items="tokenModeOptions"
                  variant="outline"
                />
                <div class="w-full sm:ml-auto sm:w-52">
                  <SearchInput
                    v-model="search"
                    sync
                    :placeholder="
                      t('core.setting.ui_theme.editor.tokens.search')
                    "
                  />
                </div>
              </div>

              <div class="border-border rounded-base overflow-hidden border">
                <div
                  v-for="group in groups"
                  :key="group.id"
                  class="border-border border-b last:border-b-0"
                >
                  <button
                    type="button"
                    class="bg-surface-subtle/60 flex w-full items-center gap-2 px-3 py-2 text-left transition-colors"
                    @click="toggleGroup(group.id)"
                  >
                    <span class="text-foreground text-xs font-semibold">
                      {{ t(group.labelKey) }}
                    </span>
                    <span class="text-foreground-subtle text-[10px]">
                      {{ group.tokens.length }}
                    </span>
                    <span class="text-foreground-subtle ml-auto text-xs">
                      {{ isGroupOpen(group.id) ? "−" : "+" }}
                    </span>
                  </button>
                  <div v-if="isGroupOpen(group.id)" class="bg-surface">
                    <div class="px-3 pb-2">
                      <div
                        v-for="definition in group.tokens"
                        :key="definition.token"
                        class="border-border/70 grid grid-cols-[minmax(0,1fr)_28px_minmax(0,1.15fr)_24px] items-center gap-2 border-b py-1.5 last:border-b-0"
                      >
                        <div class="min-w-0">
                          <div class="text-foreground truncate text-xs">
                            {{ t(definition.labelKey) }}
                          </div>
                          <code
                            class="text-foreground-subtle block truncate text-[10px]"
                          >
                            {{ definition.token }}
                          </code>
                        </div>
                        <VPopover
                          v-if="definition.type === 'color'"
                          :offset="4"
                          content-class="!p-0"
                        >
                          <button
                            type="button"
                            class="border-border relative h-6 w-6 overflow-hidden rounded-sm border"
                            :aria-label="t(definition.labelKey)"
                            :title="
                              t(
                                'core.setting.ui_theme.editor.tokens.pick_color'
                              )
                            "
                          >
                            <span
                              class="absolute inset-0"
                              :style="[
                                currentModeVariables,
                                {
                                  backgroundColor: `var(${definition.token})`,
                                },
                              ]"
                            />
                          </button>
                          <template #content>
                            <Sketch
                              :model-value="
                                resolveColorToHex(
                                  currentModeVariables[definition.token] ?? '',
                                  currentModeVariables
                                )
                              "
                              @update:model-value="
                                handleColorChange(definition.token, $event)
                              "
                            />
                          </template>
                        </VPopover>
                        <span v-else />
                        <input
                          v-model="values[tokenMode][definition.token]"
                          type="text"
                          class="bg-surface border-border text-foreground focus:border-primary h-7 rounded-sm border px-2 font-mono text-[11px] outline-none"
                          :aria-label="t(definition.labelKey)"
                        />
                        <button
                          v-if="isChanged(tokenMode, definition.token)"
                          type="button"
                          class="text-foreground-subtle hover:text-foreground grid h-6 w-6 place-items-center rounded-sm"
                          :title="
                            t('core.setting.ui_theme.editor.tokens.revert')
                          "
                          @click="revertToken(tokenMode, definition.token)"
                        >
                          <IconRefreshLine class="size-3.5" />
                        </button>
                        <span
                          v-else
                          class="m-auto h-1.5 w-1.5 rounded-full bg-transparent"
                        />
                      </div>
                    </div>
                  </div>
                </div>

                <div class="border-border border-b last:border-b-0">
                  <div
                    class="bg-surface-subtle/60 flex items-center gap-2 px-3 py-2"
                  >
                    <span class="text-foreground text-xs font-semibold">
                      {{ t("core.setting.ui_theme.token_groups.custom") }}
                    </span>
                    <VButton size="sm" variant="ghost" @click="addCustomRow">
                      <template #icon>
                        <IconAddCircle />
                      </template>
                      {{ t("core.setting.ui_theme.editor.tokens.add") }}
                    </VButton>
                  </div>
                  <div
                    v-if="visibleCustomRows.length"
                    class="bg-surface px-3 pt-1 pb-2"
                  >
                    <div
                      v-for="row in visibleCustomRows"
                      :key="row.id"
                      class="grid grid-cols-[minmax(0,1fr)_minmax(0,1.15fr)_24px] items-center gap-2 py-1.5"
                    >
                      <input
                        v-model="row.key"
                        type="text"
                        class="bg-surface border-border text-foreground focus:border-primary h-7 rounded-sm border px-2 font-mono text-[11px] outline-none"
                        :aria-label="
                          t('core.setting.ui_theme.editor.tokens.fields.key')
                        "
                        placeholder="--ui-*"
                      />
                      <input
                        v-model="row.value"
                        type="text"
                        class="bg-surface border-border text-foreground focus:border-primary h-7 rounded-sm border px-2 font-mono text-[11px] outline-none"
                        :aria-label="
                          t('core.setting.ui_theme.editor.tokens.fields.value')
                        "
                        :placeholder="
                          t('core.setting.ui_theme.editor.tokens.fields.value')
                        "
                      />
                      <button
                        type="button"
                        class="text-foreground-subtle hover:text-danger grid h-6 w-6 place-items-center rounded-sm"
                        @click="removeCustomRow(row.id)"
                      >
                        <IconDeleteBin class="size-3.5" />
                      </button>
                    </div>
                  </div>
                  <p
                    v-else
                    class="text-foreground-muted bg-surface px-3 py-4 text-center text-xs"
                  >
                    {{ t("core.setting.ui_theme.editor.tokens.custom_empty") }}
                  </p>
                </div>
              </div>
            </div>
          </template>

          <div v-else class="space-y-3">
            <VAlert
              v-if="sourceError"
              color="danger"
              :closable="false"
              :title="t('core.setting.ui_theme.editor.yaml.invalid')"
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
                {{ t("core.setting.ui_theme.editor.yaml.live_help") }}
              </p>
              <VButton size="sm" @click="formatSource">
                {{ t("core.setting.ui_theme.editor.yaml.format") }}
              </VButton>
            </div>
          </div>
        </div>

        <aside class="space-y-4 self-start lg:sticky lg:top-0">
          <div>
            <h3 class="text-foreground text-sm font-medium">
              {{ t("core.setting.ui_theme.editor.preview.title") }}
            </h3>
            <p class="text-foreground-muted mt-1 text-xs">
              {{
                draft.appearance === "light"
                  ? t("core.setting.ui_theme.editor.preview.help_light_only")
                  : draft.appearance === "dark"
                    ? t("core.setting.ui_theme.editor.preview.help_dark_only")
                    : t("core.setting.ui_theme.editor.preview.help")
              }}
            </p>
          </div>
          <UIThemePreview
            v-if="activeModes.includes('light')"
            :tokens="previewTokens('light')"
            appearance="light"
            :label="t('core.setting.ui_theme.light_preview')"
            previewable
            :preview-label="t('core.common.buttons.preview')"
            @preview="previewDraft('light')"
            @clear="themeStore.clearPreview()"
          />
          <UIThemePreview
            v-if="activeModes.includes('dark')"
            :tokens="previewTokens('dark')"
            appearance="dark"
            :label="t('core.setting.ui_theme.dark_preview')"
            previewable
            :preview-label="t('core.common.buttons.preview')"
            @preview="previewDraft('dark')"
            @clear="themeStore.clearPreview()"
          />

          <div class="border-border border-t pt-3">
            <div class="flex items-center gap-2 text-xs">
              <IconCheck class="text-success size-3.5" />
              <span class="text-foreground-secondary">
                {{ t("core.setting.ui_theme.editor.preview.instant") }}
              </span>
            </div>
            <p
              v-if="isOverride"
              class="text-foreground-muted mt-2 text-[11px] leading-relaxed"
            >
              {{
                t("core.setting.ui_theme.editor.override.help", {
                  name: entry ? getThemeDisplayName(entry.theme) : "",
                })
              }}
            </p>
          </div>

          <div class="border-border space-y-2 border-t pt-3">
            <VButton size="sm" class="w-full" @click="resetAll">
              {{ t("core.setting.ui_theme.editor.actions.reset_all") }}
            </VButton>
            <VButton
              v-if="isOverride && entry?.override"
              size="sm"
              color="danger"
              variant="ghost"
              class="w-full"
              @click="deleteOverride"
            >
              {{ t("core.setting.ui_theme.editor.actions.delete_override") }}
            </VButton>
          </div>
        </aside>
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
        <span class="text-foreground-muted text-xs">
          {{ t("core.setting.ui_theme.editor.footer_hint") }}
        </span>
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
