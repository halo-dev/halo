import type { Tokens } from "@halo-dev/api-client";
import { computed, reactive, ref, type ComputedRef } from "vue";
import { i18n } from "@/locales";
import {
  isSafeToken,
  mergeThemeTokenGroups,
  mergeThemeTokens,
  type UIThemeTokenMode,
} from "@/utils/ui-theme";
import {
  tokensForMode,
  UI_THEME_TOKEN_GROUPS,
  type UIThemeTokenDefinition,
} from "../ui-theme-tokens";
import type { UIThemeEntry } from "./use-ui-themes";

export interface CustomTokenRow {
  id: number;
  key: string;
  value: string;
}

export interface UIThemeTokenGroup {
  id: string;
  labelKey: string;
  tokens: UIThemeTokenDefinition[];
}

interface UseUIThemeTokenFormOptions {
  isOverride: ComputedRef<boolean>;
  activeModes: ComputedRef<UIThemeTokenMode[]>;
  fallbackEntry: ComputedRef<UIThemeEntry | undefined>;
}

const MODES: UIThemeTokenMode[] = ["shared", "light", "dark"];

export function useUIThemeTokenForm(options: UseUIThemeTokenFormOptions) {
  const tokenMode = ref<UIThemeTokenMode>("shared");
  const search = ref("");
  const closedGroups = ref<string[]>([]);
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
  let nextCustomId = 1;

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

  function resetViewState() {
    tokenMode.value = "shared";
    search.value = "";
    closedGroups.value = [];
  }

  function setBaseTokens(tokens?: Tokens) {
    initialTokens.value = tokens;
    originalTokens.value = tokens;
    resetValueState(tokens);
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

  const groups = computed<UIThemeTokenGroup[]>(() =>
    UI_THEME_TOKEN_GROUPS.filter((group) => group.id !== "custom")
      .map((group) => ({
        ...group,
        tokens: catalogTokens(tokenMode.value).filter(
          (definition) =>
            definition.group === group.id &&
            matchesSearch(definition.token, i18n.global.t(definition.labelKey))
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
    const current = (values[mode][token] ?? "").trim();
    const initial = (initialTokens.value?.[mode]?.[token] ?? "").trim();
    const base = originalValue(mode, token).trim();
    if (options.isOverride.value) {
      if (current === initial) {
        return false;
      }
      return Boolean(current) || initial !== base;
    }
    return current !== initial;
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

    for (const mode of options.activeModes.value) {
      const catalogNames = new Set(
        catalogTokens(mode).map((definition) => definition.token)
      );
      for (const definition of catalogTokens(mode)) {
        const value = (values[mode][definition.token] ?? "").trim();
        if (!value) {
          continue;
        }
        if (!isSafeToken(definition.token, value)) {
          throw new Error(
            i18n.global.t(
              "core.setting.ui_theme.editor.tokens.validation.invalid_value",
              { name: definition.token }
            )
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
            i18n.global.t(
              "core.setting.ui_theme.editor.tokens.validation.incomplete",
              {
                mode: i18n.global.t(
                  `core.setting.ui_theme.editor.tokens.${mode}`
                ),
              }
            )
          );
        }
        if (catalogNames.has(key) || result[mode][key] !== undefined) {
          throw new Error(
            i18n.global.t(
              "core.setting.ui_theme.editor.tokens.validation.duplicate",
              { name: key }
            )
          );
        }
        if (!/^--ui-[a-zA-Z0-9-]+$/.test(key)) {
          throw new Error(
            i18n.global.t(
              "core.setting.ui_theme.editor.tokens.validation.invalid_name",
              { name: key }
            )
          );
        }
        if (!isSafeToken(key, value)) {
          throw new Error(
            i18n.global.t(
              "core.setting.ui_theme.editor.tokens.validation.invalid_value",
              { name: key }
            )
          );
        }
        result[mode][key] = value;
      }
    }

    return result;
  }

  const changedCount = computed(() => {
    let count = 0;
    for (const mode of options.activeModes.value) {
      for (const definition of catalogTokens(mode)) {
        if (isChanged(mode, definition.token)) {
          count += 1;
        }
      }
      for (const row of customRows[mode]) {
        const key = row.key.trim();
        const current = row.value.trim();
        if (!key && !current) {
          continue;
        }
        const initial = (initialTokens.value?.[mode]?.[key] ?? "").trim();
        const base = (originalTokens.value?.[mode]?.[key] ?? "").trim();
        const changed = options.isOverride.value
          ? current === initial
            ? false
            : Boolean(current) || initial !== base
          : current !== initial;
        if (key && changed) {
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
      for (const mode of options.activeModes.value) {
        for (const definition of catalogTokens(mode)) {
          const value = (values[mode][definition.token] ?? "").trim();
          if (value && isSafeToken(definition.token, value)) {
            result[mode][definition.token] = value;
          }
        }
        const catalogNames = new Set(
          catalogTokens(mode).map((definition) => definition.token)
        );
        for (const row of customRows[mode]) {
          const key = row.key.trim();
          const value = row.value.trim();
          if (
            key &&
            value &&
            !catalogNames.has(key) &&
            result[mode][key] === undefined &&
            isSafeToken(key, value)
          ) {
            result[mode][key] = value;
          }
        }
      }
      return result;
    }
  });

  function previewTokens(appearance: "light" | "dark") {
    const base = options.fallbackEntry.value?.tokens;
    const merged = mergeThemeTokenGroups(base, draftTokenGroups.value);
    return mergeThemeTokens({ tokens: merged }, appearance);
  }

  function modeVariables(mode: UIThemeTokenMode) {
    const base = options.fallbackEntry.value?.tokens;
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

  return {
    tokenMode,
    search,
    closedGroups,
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
    previewTokens,
    modeVariables,
    currentModeVariables,
  };
}
