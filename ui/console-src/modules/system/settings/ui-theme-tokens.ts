import catalog from "@halo-dev/design-tokens/tokens.json";

export type UIThemeTokenGroupId =
  | "surface"
  | "text"
  | "border"
  | "status"
  | "code"
  | "shape"
  | "type"
  | "advanced";

export type UIThemeTokenMode = "shared" | "light" | "dark";

export interface UIThemeTokenDefinition {
  token: string;
  labelKey: string;
  group: UIThemeTokenGroupId;
  mode: "shared" | "appearance";
  type?: "color" | "value";
  structural?: boolean;
  visibility?: "public" | "advanced";
}

export const UI_THEME_TOKEN_GROUPS = catalog.groups as unknown as {
  id: UIThemeTokenGroupId;
  labelKey: string;
}[];

export const UI_THEME_TOKENS: UIThemeTokenDefinition[] = catalog.tokens.map(
  ({ label, ...token }) => ({
    ...token,
    labelKey: `core.setting.ui_theme.token_names.${label}`,
  })
) as UIThemeTokenDefinition[];

export function tokensForMode(
  mode: UIThemeTokenMode
): UIThemeTokenDefinition[] {
  if (mode === "shared") {
    return UI_THEME_TOKENS.filter((token) => token.mode === "shared");
  }
  return UI_THEME_TOKENS.filter((token) => token.mode === "appearance");
}

export function findTokenDefinition(token: string) {
  return UI_THEME_TOKENS.find((definition) => definition.token === token);
}

/**
 * Group and token labels are composed dynamically, so x18n cannot resolve the
 * keys from the catalog. The literal keys are generated from `tokens.json` so
 * they cannot drift when the catalog changes.
 */

export {
  UI_THEME_TOKEN_GROUP_LABEL_KEYS,
  UI_THEME_TOKEN_LABEL_KEYS,
} from "./ui-theme-token-keys.generated";
