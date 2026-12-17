import type {
  Surface,
  Tokens,
  UITheme,
  UIThemeDescriptor,
  UIThemeSettings,
} from "@halo-dev/api-client";

export type Appearance = "light" | "dark";
export type AppearanceMode = "auto" | Appearance;
export type UIThemeAppearance = Appearance | "both";
export type UISurface = "console" | "uc";
export type UIThemeTokenMode = "shared" | "light" | "dark";

export interface UIThemePreference {
  appearance?: AppearanceMode;
  lightTheme?: string;
  darkTheme?: string;
}

export interface UIThemeTokenCacheEntry {
  name: string;
  version?: string;
  tokens: Record<string, string>;
}

export type UIThemeTokenCache = Partial<
  Record<Appearance, UIThemeTokenCacheEntry>
>;

export const DEFAULT_UI_THEME = "default";
export const UI_THEME_STORAGE_KEY = "halo:ui-theme";

export function isBuiltinTheme(theme: UITheme) {
  return theme.metadata.labels?.["ui.halo.run/builtin"] === "true";
}

export function getThemePluginName(theme: UITheme) {
  return theme.metadata.labels?.["plugin.halo.run/plugin-name"];
}

export function getThemeDisplayName(theme: UITheme) {
  return theme.spec?.displayName || theme.metadata.name || DEFAULT_UI_THEME;
}

export function getThemeAppearance(theme: {
  appearance?: string;
  spec?: { appearance?: string };
}): UIThemeAppearance {
  const appearance = theme.appearance ?? theme.spec?.appearance;
  return appearance === "light" || appearance === "dark" ? appearance : "both";
}

export function supportsAppearance(
  theme: { appearance?: string; spec?: { appearance?: string } },
  appearance: Appearance
) {
  const themeAppearance = getThemeAppearance(theme);
  return themeAppearance === "both" || themeAppearance === appearance;
}

export function getSurfaceSettings(
  settings: UIThemeSettings | null | undefined,
  surface: UISurface
): Surface | undefined {
  return surface === "uc" ? settings?.uc : settings?.console;
}

export function getThemeVersion(
  versions: Record<string, string> | null | undefined,
  name: string | undefined
): string | undefined {
  if (
    !versions ||
    typeof versions !== "object" ||
    !name ||
    !Object.prototype.hasOwnProperty.call(versions, name)
  ) {
    return undefined;
  }
  const version = versions[name];
  return typeof version === "string" ? version : undefined;
}

export function themeVersionSupportsAppearance(
  version: unknown,
  appearance: Appearance
) {
  if (typeof version !== "string" || version.length === 0) {
    return false;
  }
  return version.startsWith("both:") || version.startsWith(`${appearance}:`);
}

export function sanitizeThemeTokens(tokens: unknown): Record<string, string> {
  if (!tokens || typeof tokens !== "object" || Array.isArray(tokens)) {
    return {};
  }
  const sanitized: Record<string, string> = {};
  for (const [name, value] of Object.entries(tokens)) {
    if (typeof value === "string" && isSafeToken(name, value)) {
      sanitized[name] = value.trim();
    }
  }
  return sanitized;
}

export function normalizeAppearanceMode(
  value: string | null | undefined
): AppearanceMode {
  return value === "light" || value === "dark" ? value : "auto";
}

export function isAppearance(value: unknown): value is Appearance {
  return value === "light" || value === "dark";
}

export function findTheme(
  themes: UIThemeDescriptor[],
  name: string | undefined,
  requireSelectable = false,
  appearance?: Appearance
) {
  if (!name) {
    return undefined;
  }
  return themes.find(
    (theme) =>
      theme.name === name &&
      (!requireSelectable || theme.userSelectable !== false) &&
      (!appearance || supportsAppearance(theme, appearance))
  );
}

export function resolveThemeName(
  themes: UIThemeDescriptor[],
  candidates: (string | undefined)[],
  appearance?: Appearance
): string {
  for (const candidate of candidates) {
    if (candidate && findTheme(themes, candidate, false, appearance)) {
      return candidate;
    }
  }
  return (
    findTheme(themes, DEFAULT_UI_THEME, false, appearance)?.name ??
    themes.find((theme) => !appearance || supportsAppearance(theme, appearance))
      ?.name ??
    DEFAULT_UI_THEME
  );
}

export function mergeThemeTokenGroups(
  base: Tokens | null | undefined,
  override: Tokens | null | undefined
): Tokens {
  const merge = (mode: UIThemeTokenMode) => ({
    ...(base?.[mode] ?? {}),
    ...(override?.[mode] ?? {}),
  });
  return {
    shared: merge("shared"),
    light: merge("light"),
    dark: merge("dark"),
  };
}

export function diffThemeTokenGroups(
  base: Tokens | null | undefined,
  current: Tokens | null | undefined
): Tokens {
  const diff = (mode: UIThemeTokenMode) => {
    const values: Record<string, string> = {};
    for (const [name, value] of Object.entries(current?.[mode] ?? {})) {
      if (base?.[mode]?.[name] !== value) {
        values[name] = value;
      }
    }
    return values;
  };
  return {
    shared: diff("shared"),
    light: diff("light"),
    dark: diff("dark"),
  };
}

export function countTokens(tokens: Tokens | null | undefined) {
  return (
    Object.keys(tokens?.shared ?? {}).length +
    Object.keys(tokens?.light ?? {}).length +
    Object.keys(tokens?.dark ?? {}).length
  );
}

export interface ThemeTokenSource {
  tokens?: Tokens;
}

export function mergeThemeTokens(
  theme: ThemeTokenSource | undefined,
  appearance: Appearance
): Record<string, string> {
  const merged: Record<string, string> = {};
  const apply = (tokens: Record<string, string> | undefined) => {
    if (!tokens) {
      return;
    }
    for (const [name, value] of Object.entries(tokens)) {
      if (isSafeToken(name, value)) {
        merged[name] = value.trim();
      }
    }
  };

  apply(theme?.tokens?.shared);
  apply(theme?.tokens?.[appearance]);

  return merged;
}

export function isSafeToken(name: string, value: string) {
  if (typeof name !== "string" || typeof value !== "string") {
    return false;
  }
  const normalized = value.trim();
  const lower = normalized.toLowerCase();
  return (
    /^--ui-[a-zA-Z0-9-]+$/.test(name) &&
    normalized.length > 0 &&
    normalized.length <= 1024 &&
    !/[<>{}\\]|;|[\u0000-\u001F\u007F]/.test(normalized) &&
    !["url(", "image-set(", "src(", "expression(", "@import"].some((token) =>
      lower.includes(token)
    )
  );
}

export function clearThemeInlineTokens(element: HTMLElement) {
  const names: string[] = [];
  for (let index = 0; index < element.style.length; index += 1) {
    const name = element.style.item(index);
    if (name.startsWith("--ui-")) {
      names.push(name);
    }
  }
  names.forEach((name) => element.style.removeProperty(name));
}

export function applyThemeTokens(
  element: HTMLElement,
  tokens: Record<string, string>
) {
  clearThemeInlineTokens(element);
  for (const [name, value] of Object.entries(tokens)) {
    if (isSafeToken(name, value)) {
      element.style.setProperty(name, value);
    }
  }
}
