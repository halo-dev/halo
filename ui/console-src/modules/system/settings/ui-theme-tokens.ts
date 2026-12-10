import catalog from "@halo-dev/design-tokens/tokens.json";

export type UIThemeTokenGroupId =
  | "base"
  | "text"
  | "border"
  | "brand"
  | "shadow"
  | "type"
  | "advanced"
  | "custom";

export type UIThemeTokenMode = "shared" | "light" | "dark";

export interface UIThemeTokenDefinition {
  token: string;
  labelKey: string;
  group: UIThemeTokenGroupId;
  mode: "shared" | "appearance";
  type?: "color" | "value";
  structural?: boolean;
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
 * keys from the catalog above. Keep the literal keys here for the translation
 * checker.
 */
export const UI_THEME_TOKEN_GROUP_LABEL_KEYS = [
  /* @x18n-key */ "core.setting.ui_theme.token_groups.base",
  /* @x18n-key */ "core.setting.ui_theme.token_groups.text",
  /* @x18n-key */ "core.setting.ui_theme.token_groups.border",
  /* @x18n-key */ "core.setting.ui_theme.token_groups.brand",
  /* @x18n-key */ "core.setting.ui_theme.token_groups.shadow",
  /* @x18n-key */ "core.setting.ui_theme.token_groups.type",
  /* @x18n-key */ "core.setting.ui_theme.token_groups.advanced",
  /* @x18n-key */ "core.setting.ui_theme.token_groups.custom",
];

export const UI_THEME_TOKEN_LABEL_KEYS = [
  /* @x18n-key */ "core.setting.ui_theme.token_names.radius",
  /* @x18n-key */ "core.setting.ui_theme.token_names.font_sans",
  /* @x18n-key */ "core.setting.ui_theme.token_names.font_mono",
  /* @x18n-key */ "core.setting.ui_theme.token_names.focus_ring_width",
  /* @x18n-key */ "core.setting.ui_theme.token_names.page_padding_inline",
  /* @x18n-key */ "core.setting.ui_theme.token_names.page_padding_block",
  /* @x18n-key */ "core.setting.ui_theme.token_names.background",
  /* @x18n-key */ "core.setting.ui_theme.token_names.surface",
  /* @x18n-key */ "core.setting.ui_theme.token_names.surface_subtle",
  /* @x18n-key */ "core.setting.ui_theme.token_names.surface_muted",
  /* @x18n-key */ "core.setting.ui_theme.token_names.surface_hover_subtle",
  /* @x18n-key */ "core.setting.ui_theme.token_names.surface_hover",
  /* @x18n-key */ "core.setting.ui_theme.token_names.surface_hover_strong",
  /* @x18n-key */ "core.setting.ui_theme.token_names.surface_fill",
  /* @x18n-key */ "core.setting.ui_theme.token_names.surface_selected",
  /* @x18n-key */ "core.setting.ui_theme.token_names.surface_pressed",
  /* @x18n-key */ "core.setting.ui_theme.token_names.surface_pressed_strong",
  /* @x18n-key */ "core.setting.ui_theme.token_names.surface_elevated",
  /* @x18n-key */ "core.setting.ui_theme.token_names.overlay",
  /* @x18n-key */ "core.setting.ui_theme.token_names.scrim",
  /* @x18n-key */ "core.setting.ui_theme.token_names.scrim_strong",
  /* @x18n-key */ "core.setting.ui_theme.token_names.foreground",
  /* @x18n-key */ "core.setting.ui_theme.token_names.foreground_secondary",
  /* @x18n-key */ "core.setting.ui_theme.token_names.foreground_muted",
  /* @x18n-key */ "core.setting.ui_theme.token_names.foreground_subtle",
  /* @x18n-key */ "core.setting.ui_theme.token_names.foreground_inverse",
  /* @x18n-key */ "core.setting.ui_theme.token_names.inverse",
  /* @x18n-key */ "core.setting.ui_theme.token_names.border",
  /* @x18n-key */ "core.setting.ui_theme.token_names.border_strong",
  /* @x18n-key */ "core.setting.ui_theme.token_names.input",
  /* @x18n-key */ "core.setting.ui_theme.token_names.primary",
  /* @x18n-key */ "core.setting.ui_theme.token_names.primary_foreground",
  /* @x18n-key */ "core.setting.ui_theme.token_names.ring",
  /* @x18n-key */ "core.setting.ui_theme.token_names.neutral",
  /* @x18n-key */ "core.setting.ui_theme.token_names.neutral_foreground",
  /* @x18n-key */ "core.setting.ui_theme.token_names.secondary",
  /* @x18n-key */ "core.setting.ui_theme.token_names.secondary_foreground",
  /* @x18n-key */ "core.setting.ui_theme.token_names.danger",
  /* @x18n-key */ "core.setting.ui_theme.token_names.danger_foreground",
  /* @x18n-key */ "core.setting.ui_theme.token_names.success",
  /* @x18n-key */ "core.setting.ui_theme.token_names.success_foreground",
  /* @x18n-key */ "core.setting.ui_theme.token_names.warning",
  /* @x18n-key */ "core.setting.ui_theme.token_names.warning_foreground",
  /* @x18n-key */ "core.setting.ui_theme.token_names.info",
  /* @x18n-key */ "core.setting.ui_theme.token_names.info_foreground",
  /* @x18n-key */ "core.setting.ui_theme.token_names.code_background",
  /* @x18n-key */ "core.setting.ui_theme.token_names.code_foreground",
  /* @x18n-key */ "core.setting.ui_theme.token_names.shadow_2xs",
  /* @x18n-key */ "core.setting.ui_theme.token_names.shadow_xs",
  /* @x18n-key */ "core.setting.ui_theme.token_names.shadow_sm",
  /* @x18n-key */ "core.setting.ui_theme.token_names.shadow_md",
  /* @x18n-key */ "core.setting.ui_theme.token_names.shadow_lg",
  /* @x18n-key */ "core.setting.ui_theme.token_names.shadow_xl",
  /* @x18n-key */ "core.setting.ui_theme.token_names.shadow_2xl",
  /* @x18n-key */ "core.setting.ui_theme.token_names.shadow_up",
  /* @x18n-key */ "core.setting.ui_theme.token_names.neutral_hue",
  /* @x18n-key */ "core.setting.ui_theme.token_names.neutral_chroma",
  /* @x18n-key */ "core.setting.ui_theme.token_names.color_mix",
];
