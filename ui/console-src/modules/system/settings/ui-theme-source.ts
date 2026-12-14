import type { Tokens } from "@halo-dev/api-client";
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

export interface UIThemeSourceState {
  name?: string;
  displayName: string;
  appearance: UIThemeAppearance;
  userSelectable: boolean;
  tokens: Tokens;
}

export interface UIThemeOverrideSourceState {
  tokens: Required<Tokens>;
}

export interface UIThemeSourceError {
  messageKey: string;
  params?: Record<string, string>;
}

export type UIThemeSourceParseResult<T> =
  | {
      ok: true;
      data: T;
    }
  | ({
      ok: false;
    } & UIThemeSourceError);

export interface UIThemeSourceParseOptions {
  /**
   * Allow incomplete values while the theme is being drafted in the editor.
   * Imported themes are always parsed strictly.
   */
  draft?: boolean;
}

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
): UIThemeSourceParseResult<never> {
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
): UIThemeSourceParseResult<Required<Tokens>> {
  const tokens = emptyTokens();
  if (value === undefined || value === null) {
    return { ok: true, data: tokens };
  }
  if (!isRecord(value)) {
    return fail(
      /* @x18n-key */ "core.setting.ui_theme.editor.source.errors.tokens_invalid"
    );
  }

  for (const group of Object.keys(value)) {
    if (!TOKEN_MODES.includes(group as (typeof TOKEN_MODES)[number])) {
      return fail(
        /* @x18n-key */ "core.setting.ui_theme.editor.source.errors.unknown_field",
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
        /* @x18n-key */ "core.setting.ui_theme.editor.source.errors.token_group_invalid"
      );
    }
    for (const [name, tokenValue] of Object.entries(group)) {
      if (!isTokenName(name)) {
        return fail(
          /* @x18n-key */ "core.setting.ui_theme.editor.source.errors.token_name_invalid",
          { name }
        );
      }
      if (typeof tokenValue !== "string" || !isSafeToken(name, tokenValue)) {
        return fail(
          /* @x18n-key */ "core.setting.ui_theme.editor.source.errors.token_value_invalid",
          { name }
        );
      }
      tokens[mode][name] = tokenValue.trim();
    }
  }

  if (appearance === "light" && Object.keys(tokens.dark).length > 0) {
    return fail(
      /* @x18n-key */ "core.setting.ui_theme.editor.source.errors.appearance_light_mismatch"
    );
  }
  if (appearance === "dark" && Object.keys(tokens.light).length > 0) {
    return fail(
      /* @x18n-key */ "core.setting.ui_theme.editor.source.errors.appearance_dark_mismatch"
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

function stringifySource(value: Record<string, unknown>) {
  return `${JSON.stringify(value, null, 2)}\n`;
}

function parseSource(text: string): UIThemeSourceParseResult<unknown> {
  try {
    return { ok: true, data: JSON.parse(text) };
  } catch (error) {
    return fail(
      /* @x18n-key */ "core.setting.ui_theme.editor.source.errors.syntax",
      {
        detail: error instanceof Error ? error.message : String(error),
      }
    );
  }
}

export function isValidThemeName(name: string) {
  return name.length > 0 && name.length <= 63 && THEME_NAME_PATTERN.test(name);
}

export function uniqueThemeName(
  name: string,
  existingNames: Iterable<string>,
  options: {
    suffix?: string;
    force?: boolean;
  } = {}
): string {
  const names = new Set(existingNames);
  if (!options.force && !names.has(name)) {
    return name;
  }

  const baseSuffix = options.suffix ?? "-imported";
  const withSuffix = (suffix: string) => {
    const base = name.slice(0, 63 - suffix.length).replace(/[-.]+$/, "");
    return `${base}${suffix}`;
  };

  let index = 1;
  let candidate = withSuffix(baseSuffix);
  while (names.has(candidate)) {
    index += 1;
    candidate = withSuffix(`${baseSuffix}-${index}`);
  }
  return candidate;
}

export function parseUIThemeSource(
  text: string,
  options: UIThemeSourceParseOptions = {}
): UIThemeSourceParseResult<UIThemeSourceState> {
  const parsed = parseSource(text);
  if (!parsed.ok) {
    return parsed;
  }
  const raw = parsed.data;

  if (!isRecord(raw)) {
    return fail(
      /* @x18n-key */ "core.setting.ui_theme.editor.source.errors.root"
    );
  }
  for (const field of Object.keys(raw)) {
    if (!THEME_FIELDS.has(field)) {
      return fail(
        /* @x18n-key */ "core.setting.ui_theme.editor.source.errors.unknown_field",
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
        /* @x18n-key */ "core.setting.ui_theme.editor.source.errors.name_invalid"
      );
    }
  }

  const rawDisplayName = raw.displayName;
  if (rawDisplayName !== undefined && typeof rawDisplayName !== "string") {
    return fail(
      /* @x18n-key */ "core.setting.ui_theme.editor.source.errors.display_name_invalid"
    );
  }
  const displayName =
    typeof rawDisplayName === "string" ? rawDisplayName.trim() : "";
  if (
    displayName.length > 100 ||
    (!options.draft && displayName.length === 0)
  ) {
    return fail(
      /* @x18n-key */ "core.setting.ui_theme.editor.source.errors.display_name_invalid"
    );
  }

  const appearance = raw.appearance ?? "both";
  if (!["light", "dark", "both"].includes(appearance as string)) {
    return fail(
      /* @x18n-key */ "core.setting.ui_theme.editor.source.errors.appearance_invalid"
    );
  }

  const userSelectable = raw.userSelectable ?? true;
  if (typeof userSelectable !== "boolean") {
    return fail(
      /* @x18n-key */ "core.setting.ui_theme.editor.source.errors.user_selectable_invalid"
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
      displayName,
      appearance: appearance as UIThemeAppearance,
      userSelectable,
      tokens: tokens.data,
    },
  };
}

export function parseUIThemeOverrideSource(
  text: string,
  appearance?: UIThemeAppearance
): UIThemeSourceParseResult<UIThemeOverrideSourceState> {
  const parsed = parseSource(text);
  if (!parsed.ok) {
    return parsed;
  }
  const raw = parsed.data;

  if (!isRecord(raw)) {
    return fail(
      /* @x18n-key */ "core.setting.ui_theme.editor.source.errors.root"
    );
  }
  for (const field of Object.keys(raw)) {
    if (!OVERRIDE_FIELDS.has(field)) {
      return fail(
        /* @x18n-key */ "core.setting.ui_theme.editor.source.errors.unknown_field",
        {
          field,
        }
      );
    }
  }

  const tokens = parseTokens(raw.tokens, appearance);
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

export function serializeUIThemeSource(state: UIThemeSourceState) {
  return stringifySource({
    name: state.name ?? "",
    displayName: state.displayName,
    appearance: state.appearance,
    userSelectable: state.userSelectable,
    tokens: compactTokens(state.tokens),
  });
}

export function serializeUIThemeOverrideSource(tokens: Tokens | undefined) {
  return stringifySource({
    tokens: compactTokens(tokens),
  });
}
