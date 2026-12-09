import type { Tokens } from "@halo-dev/api-client";
import { dump, load } from "js-yaml";
import { isSafeToken, type UIThemeAppearance } from "@/utils/ui-theme";

const TOKEN_MODES = ["shared", "light", "dark"] as const;
const THEME_FIELDS = new Set([
  "name",
  "displayName",
  "appearance",
  "userSelectable",
  "tokens",
]);
const OVERRIDE_FIELDS = new Set(["tokens"]);
const THEME_NAME_PATTERN =
  /^[a-z0-9]([-a-z0-9]*[a-z0-9])?(\.[a-z0-9]([-a-z0-9]*[a-z0-9])?)*$/;

export interface UIThemeYamlState {
  name?: string;
  displayName: string;
  appearance: UIThemeAppearance;
  userSelectable: boolean;
  tokens: Tokens;
}

export interface UIThemeOverrideYamlState {
  tokens: Required<Tokens>;
}

export interface UIThemeYamlError {
  messageKey: string;
  params?: Record<string, string>;
}

export type UIThemeYamlParseResult<T> =
  | {
      ok: true;
      data: T;
    }
  | ({
      ok: false;
    } & UIThemeYamlError);

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

function emptyTokens(): Required<Tokens> {
  return {
    shared: {},
    light: {},
    dark: {},
  };
}

function fail(
  messageKey: string,
  params?: Record<string, string>
): UIThemeYamlParseResult<never> {
  return {
    ok: false,
    messageKey,
    params,
  };
}

function isTokenName(value: string) {
  return /^--ui-[a-zA-Z0-9-]+$/.test(value);
}

function parseTokens(
  value: unknown,
  appearance?: UIThemeAppearance
): UIThemeYamlParseResult<Required<Tokens>> {
  const tokens = emptyTokens();
  if (value === undefined || value === null) {
    return { ok: true, data: tokens };
  }
  if (!isRecord(value)) {
    return fail(
      /* @x18n-key */ "core.setting.ui_theme.editor.yaml.errors.tokens_invalid"
    );
  }

  for (const group of Object.keys(value)) {
    if (!TOKEN_MODES.includes(group as (typeof TOKEN_MODES)[number])) {
      return fail(
        /* @x18n-key */ "core.setting.ui_theme.editor.yaml.errors.unknown_field",
        {
          field: `tokens.${group}`,
        }
      );
    }
  }

  for (const mode of TOKEN_MODES) {
    const group = value[mode];
    if (group === undefined) {
      continue;
    }
    if (!isRecord(group)) {
      return fail(
        /* @x18n-key */ "core.setting.ui_theme.editor.yaml.errors.token_group_invalid"
      );
    }
    for (const [name, tokenValue] of Object.entries(group)) {
      if (!isTokenName(name)) {
        return fail(
          /* @x18n-key */ "core.setting.ui_theme.editor.yaml.errors.token_name_invalid",
          { name }
        );
      }
      if (typeof tokenValue !== "string" || !isSafeToken(name, tokenValue)) {
        return fail(
          /* @x18n-key */ "core.setting.ui_theme.editor.yaml.errors.token_value_invalid",
          { name }
        );
      }
      tokens[mode][name] = tokenValue.trim();
    }
  }

  if (appearance === "light" && Object.keys(tokens.dark).length > 0) {
    return fail(
      /* @x18n-key */ "core.setting.ui_theme.editor.yaml.errors.appearance_light_mismatch"
    );
  }
  if (appearance === "dark" && Object.keys(tokens.light).length > 0) {
    return fail(
      /* @x18n-key */ "core.setting.ui_theme.editor.yaml.errors.appearance_dark_mismatch"
    );
  }

  return { ok: true, data: tokens };
}

function compactTokens(tokens: Tokens | undefined) {
  const result: Record<string, Record<string, string>> = {};
  for (const mode of TOKEN_MODES) {
    const group = tokens?.[mode];
    if (group && Object.keys(group).length > 0) {
      result[mode] = group;
    }
  }
  return result;
}

function dumpYaml(value: Record<string, unknown>) {
  return dump(value, {
    lineWidth: -1,
    noRefs: true,
    sortKeys: false,
  });
}

export function isValidThemeName(name: string) {
  return name.length > 0 && name.length <= 63 && THEME_NAME_PATTERN.test(name);
}

export function parseUIThemeYaml(
  text: string
): UIThemeYamlParseResult<UIThemeYamlState> {
  let raw: unknown;
  try {
    raw = load(text);
  } catch (error) {
    return fail(
      /* @x18n-key */ "core.setting.ui_theme.editor.yaml.errors.syntax",
      {
        detail: error instanceof Error ? error.message : String(error),
      }
    );
  }

  if (!isRecord(raw)) {
    return fail(
      /* @x18n-key */ "core.setting.ui_theme.editor.yaml.errors.root"
    );
  }
  for (const field of Object.keys(raw)) {
    if (!THEME_FIELDS.has(field)) {
      return fail(
        /* @x18n-key */ "core.setting.ui_theme.editor.yaml.errors.unknown_field",
        {
          field,
        }
      );
    }
  }

  const name = raw.name;
  if (name !== undefined) {
    if (
      typeof name !== "string" ||
      (name.length > 0 && !isValidThemeName(name))
    ) {
      return fail(
        /* @x18n-key */ "core.setting.ui_theme.editor.yaml.errors.name_invalid"
      );
    }
  }

  const displayName = raw.displayName;
  if (
    typeof displayName !== "string" ||
    displayName.trim().length === 0 ||
    displayName.trim().length > 100
  ) {
    return fail(
      /* @x18n-key */ "core.setting.ui_theme.editor.yaml.errors.display_name_invalid"
    );
  }

  const appearance = raw.appearance ?? "both";
  if (!["light", "dark", "both"].includes(appearance as string)) {
    return fail(
      /* @x18n-key */ "core.setting.ui_theme.editor.yaml.errors.appearance_invalid"
    );
  }

  const userSelectable = raw.userSelectable ?? true;
  if (typeof userSelectable !== "boolean") {
    return fail(
      /* @x18n-key */ "core.setting.ui_theme.editor.yaml.errors.user_selectable_invalid"
    );
  }

  const tokens = parseTokens(raw.tokens, appearance as UIThemeAppearance);
  if (!tokens.ok) {
    return tokens;
  }

  return {
    ok: true,
    data: {
      name: typeof name === "string" && name.length > 0 ? name : undefined,
      displayName: displayName.trim(),
      appearance: appearance as UIThemeAppearance,
      userSelectable,
      tokens: tokens.data,
    },
  };
}

export function parseUIThemeOverrideYaml(
  text: string
): UIThemeYamlParseResult<UIThemeOverrideYamlState> {
  let raw: unknown;
  try {
    raw = load(text);
  } catch (error) {
    return fail(
      /* @x18n-key */ "core.setting.ui_theme.editor.yaml.errors.syntax",
      {
        detail: error instanceof Error ? error.message : String(error),
      }
    );
  }

  if (!isRecord(raw)) {
    return fail(
      /* @x18n-key */ "core.setting.ui_theme.editor.yaml.errors.root"
    );
  }
  for (const field of Object.keys(raw)) {
    if (!OVERRIDE_FIELDS.has(field)) {
      return fail(
        /* @x18n-key */ "core.setting.ui_theme.editor.yaml.errors.unknown_field",
        {
          field,
        }
      );
    }
  }

  const tokens = parseTokens(raw.tokens);
  if (!tokens.ok) {
    return tokens;
  }

  return {
    ok: true,
    data: {
      tokens: tokens.data,
    },
  };
}

export function serializeUIThemeYaml(state: UIThemeYamlState) {
  return dumpYaml({
    name: state.name ?? "",
    displayName: state.displayName,
    appearance: state.appearance,
    userSelectable: state.userSelectable,
    tokens: compactTokens(state.tokens),
  });
}

export function serializeUIThemeOverrideYaml(tokens: Tokens | undefined) {
  return dumpYaml({
    tokens: compactTokens(tokens),
  });
}
