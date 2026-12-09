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
}

export const UI_THEME_TOKEN_GROUPS: {
  id: UIThemeTokenGroupId;
  labelKey: string;
}[] = [
  {
    id: "base",
    labelKey: /* @x18n-key */ "core.setting.ui_theme.token_groups.base",
  },
  {
    id: "text",
    labelKey: /* @x18n-key */ "core.setting.ui_theme.token_groups.text",
  },
  {
    id: "border",
    labelKey: /* @x18n-key */ "core.setting.ui_theme.token_groups.border",
  },
  {
    id: "brand",
    labelKey: /* @x18n-key */ "core.setting.ui_theme.token_groups.brand",
  },
  {
    id: "shadow",
    labelKey: /* @x18n-key */ "core.setting.ui_theme.token_groups.shadow",
  },
  {
    id: "type",
    labelKey: /* @x18n-key */ "core.setting.ui_theme.token_groups.type",
  },
  {
    id: "advanced",
    labelKey: /* @x18n-key */ "core.setting.ui_theme.token_groups.advanced",
  },
  {
    id: "custom",
    labelKey: /* @x18n-key */ "core.setting.ui_theme.token_groups.custom",
  },
];

export const UI_THEME_TOKENS: UIThemeTokenDefinition[] = [
  {
    token: "--ui-radius",
    labelKey: "core.setting.ui_theme.token_names.radius",
    group: "type",
    mode: "shared",
    type: "value",
  },
  {
    token: "--ui-font-sans",
    labelKey: "core.setting.ui_theme.token_names.font_sans",
    group: "type",
    mode: "shared",
    type: "value",
  },
  {
    token: "--ui-font-mono",
    labelKey: "core.setting.ui_theme.token_names.font_mono",
    group: "type",
    mode: "shared",
    type: "value",
  },
  {
    token: "--ui-focus-ring-width",
    labelKey: "core.setting.ui_theme.token_names.focus_ring_width",
    group: "type",
    mode: "shared",
    type: "value",
  },
  {
    token: "--ui-page-padding-inline",
    labelKey: "core.setting.ui_theme.token_names.page_padding_inline",
    group: "type",
    mode: "shared",
    type: "value",
  },
  {
    token: "--ui-page-padding-block",
    labelKey: "core.setting.ui_theme.token_names.page_padding_block",
    group: "type",
    mode: "shared",
    type: "value",
  },
  ...[
    ["--ui-color-background", "background"],
    ["--ui-color-surface", "surface"],
    ["--ui-color-surface-subtle", "surface_subtle"],
    ["--ui-color-surface-muted", "surface_muted"],
    ["--ui-color-surface-hover-subtle", "surface_hover_subtle"],
    ["--ui-color-surface-hover", "surface_hover"],
    ["--ui-color-surface-hover-strong", "surface_hover_strong"],
    ["--ui-color-surface-fill", "surface_fill"],
    ["--ui-color-surface-selected", "surface_selected"],
    ["--ui-color-surface-pressed", "surface_pressed"],
    ["--ui-color-surface-pressed-strong", "surface_pressed_strong"],
    ["--ui-color-surface-elevated", "surface_elevated"],
    ["--ui-color-overlay", "overlay"],
    ["--ui-color-scrim", "scrim"],
    ["--ui-color-scrim-strong", "scrim_strong"],
  ].map(([token, name]) => ({
    token,
    labelKey: `core.setting.ui_theme.token_names.${name}`,
    group: "base" as const,
    mode: "appearance" as const,
    type: "color" as const,
  })),
  ...[
    ["--ui-color-foreground", "foreground"],
    ["--ui-color-foreground-secondary", "foreground_secondary"],
    ["--ui-color-foreground-muted", "foreground_muted"],
    ["--ui-color-foreground-subtle", "foreground_subtle"],
    ["--ui-color-foreground-inverse", "foreground_inverse"],
    ["--ui-color-inverse", "inverse"],
  ].map(([token, name]) => ({
    token,
    labelKey: `core.setting.ui_theme.token_names.${name}`,
    group: "text" as const,
    mode: "appearance" as const,
    type: "color" as const,
  })),
  ...[
    ["--ui-color-border", "border"],
    ["--ui-color-border-strong", "border_strong"],
    ["--ui-color-input", "input"],
  ].map(([token, name]) => ({
    token,
    labelKey: `core.setting.ui_theme.token_names.${name}`,
    group: "border" as const,
    mode: "appearance" as const,
    type: "color" as const,
  })),
  ...[
    ["--ui-color-primary", "primary"],
    ["--ui-color-primary-foreground", "primary_foreground"],
    ["--ui-color-ring", "ring"],
    ["--ui-color-neutral", "neutral"],
    ["--ui-color-neutral-foreground", "neutral_foreground"],
    ["--ui-color-secondary", "secondary"],
    ["--ui-color-secondary-foreground", "secondary_foreground"],
    ["--ui-color-danger", "danger"],
    ["--ui-color-danger-foreground", "danger_foreground"],
    ["--ui-color-success", "success"],
    ["--ui-color-success-foreground", "success_foreground"],
    ["--ui-color-warning", "warning"],
    ["--ui-color-warning-foreground", "warning_foreground"],
    ["--ui-color-info", "info"],
    ["--ui-color-info-foreground", "info_foreground"],
    ["--ui-color-code-background", "code_background"],
    ["--ui-color-code-foreground", "code_foreground"],
  ].map(([token, name]) => ({
    token,
    labelKey: `core.setting.ui_theme.token_names.${name}`,
    group: "brand" as const,
    mode: "appearance" as const,
    type: "color" as const,
  })),
  ...[
    ["--ui-shadow-2xs", "shadow_2xs"],
    ["--ui-shadow-xs", "shadow_xs"],
    ["--ui-shadow-sm", "shadow_sm"],
    ["--ui-shadow-md", "shadow_md"],
    ["--ui-shadow-lg", "shadow_lg"],
    ["--ui-shadow-xl", "shadow_xl"],
    ["--ui-shadow-2xl", "shadow_2xl"],
    ["--ui-shadow-up", "shadow_up"],
  ].map(([token, name]) => ({
    token,
    labelKey: `core.setting.ui_theme.token_names.${name}`,
    group: "shadow" as const,
    mode: "appearance" as const,
    type: "value" as const,
  })),
  ...[
    ["--ui-neutral-hue", "neutral_hue"],
    ["--ui-neutral-chroma", "neutral_chroma"],
    ["--ui-color-mix", "color_mix"],
  ].map(([token, name]) => ({
    token,
    labelKey: `core.setting.ui_theme.token_names.${name}`,
    group: "advanced" as const,
    mode: "appearance" as const,
    type: name === "color_mix" ? ("color" as const) : ("value" as const),
  })),
];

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
 * Token labels are composed dynamically, so x18n cannot resolve the keys from
 * the catalog above. Keep the literal keys here for the translation checker.
 */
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
