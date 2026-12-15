const color = (name) => `var(--ui-color-${name})`;
const mix = (name, percent, base) =>
  `color-mix(in oklab, ${color(name)} ${percent}%, ${base})`;
const strongColor = (name) =>
  `oklch(from ${color(name)} clamp(var(--ui-strong-lightness-min, 0), l, var(--ui-strong-lightness-max, 0.58)) c h)`;

const stateColors = [
  "primary",
  "neutral",
  "danger",
  "success",
  "warning",
  "info",
];

const state = (name) => ({
  soft: mix(name, 12, "transparent"),
  strong: strongColor(name),
  hover: mix(name, 90, color("mix")),
  active: mix(name, 82, color("mix")),
});

const stateColor = (name) => ({
  DEFAULT: color(name),
  foreground: color(`${name}-foreground`),
  ...state(name),
});

export const surfaceStateAlphas = {
  light: {
    hover: 3,
    selected: 5,
    pressed: 7,
  },
  dark: {
    hover: 4,
    selected: 6,
    pressed: 8,
  },
};

export const colors = {
  background: color("background"),
  surface: {
    DEFAULT: color("surface"),
    subtle: color("surface-subtle"),
    muted: color("surface-muted"),
    hover: color("surface-hover"),
    fill: color("surface-fill"),
    selected: color("surface-selected"),
    pressed: color("surface-pressed"),
    elevated: color("surface-elevated"),
  },
  overlay: color("overlay"),
  scrim: {
    DEFAULT: color("scrim"),
    strong: color("scrim-strong"),
  },
  inverse: color("inverse"),
  foreground: {
    DEFAULT: color("foreground"),
    secondary: color("foreground-secondary"),
    muted: color("foreground-muted"),
    subtle: color("foreground-subtle"),
    inverse: color("foreground-inverse"),
  },
  border: {
    DEFAULT: color("border"),
    strong: color("border-strong"),
  },
  input: color("input"),
  ring: color("ring"),
  code: {
    DEFAULT: color("code-background"),
    foreground: color("code-foreground"),
  },
  ...Object.fromEntries(stateColors.map((name) => [name, stateColor(name)])),
  link: {
    DEFAULT: strongColor("primary"),
    hover: `color-mix(in oklab, ${strongColor("primary")} 84%, ${color("foreground")})`,
    soft: mix("primary", 12, "transparent"),
  },
};

export const derivedColors = [
  ...Object.entries(surfaceStateAlphas.light).map(([name, fallback]) => ({
    token: `--ui-color-surface-${name}`,
    value: `color-mix(in oklab, ${color("mix")} var(--ui-surface-${name}-alpha, ${fallback}%), transparent)`,
  })),
  ...stateColors.flatMap((name) =>
    Object.entries(state(name)).map(([suffix, value]) => ({
      token: `--ui-color-${name}-${suffix}`,
      value,
    }))
  ),
  { token: "--ui-color-link", value: "var(--ui-color-primary-strong)" },
  {
    token: "--ui-color-link-hover",
    value: `color-mix(in oklab, ${strongColor("primary")} 84%, ${color("foreground")})`,
  },
  {
    token: "--ui-color-link-soft",
    value: "var(--ui-color-primary-soft)",
  },
  {
    token: "--ui-color-selection-background",
    value: mix("primary", 30, "transparent"),
  },
  {
    token: "--ui-scrollbar-thumb",
    value: mix("foreground-subtle", 60, "transparent"),
  },
  {
    token: "--ui-scrollbar-thumb-hover",
    value: mix("foreground-muted", 70, "transparent"),
  },
];

export const sizeScale = {
  "control-xs": "var(--ui-control-height-xs)",
  "control-sm": "var(--ui-control-height-sm)",
  "control-md": "var(--ui-control-height-md)",
  "control-lg": "var(--ui-control-height-lg)",
  "control-xl": "var(--ui-control-height-xl)",
  "control-x-xs": "var(--ui-control-padding-x-xs)",
  "control-x-sm": "var(--ui-control-padding-x-sm)",
  "control-x-md": "var(--ui-control-padding-x-md)",
  "control-x-lg": "var(--ui-control-padding-x-lg)",
  "control-x-xl": "var(--ui-control-padding-x-xl)",
  "control-icon-xs": "var(--ui-control-icon-size-xs)",
  "control-icon-sm": "var(--ui-control-icon-size-sm)",
  "control-icon-md": "var(--ui-control-icon-size-md)",
  "control-icon-lg": "var(--ui-control-icon-size-lg)",
  "control-icon-xl": "var(--ui-control-icon-size-xl)",
  "control-gap-xs": "var(--ui-control-gap-xs)",
  "control-gap-sm": "var(--ui-control-gap-sm)",
  "control-gap-md": "var(--ui-control-gap-md)",
  "control-gap-lg": "var(--ui-control-gap-lg)",
  "control-gap-xl": "var(--ui-control-gap-xl)",
  "tag-xs": "var(--ui-tag-height-xs)",
  "tag-sm": "var(--ui-tag-height-sm)",
  "tag-md": "var(--ui-tag-height-md)",
  "tag-lg": "var(--ui-tag-height-lg)",
  "tag-xl": "var(--ui-tag-height-xl)",
  "tag-x-xs": "var(--ui-tag-padding-x-xs)",
  "tag-x-sm": "var(--ui-tag-padding-x-sm)",
  "tag-x-md": "var(--ui-tag-padding-x-md)",
  "tag-x-lg": "var(--ui-tag-padding-x-lg)",
  "tag-x-xl": "var(--ui-tag-padding-x-xl)",
  "tag-icon-xs": "var(--ui-tag-icon-size-xs)",
  "tag-icon-sm": "var(--ui-tag-icon-size-sm)",
  "tag-icon-md": "var(--ui-tag-icon-size-md)",
  "tag-icon-lg": "var(--ui-tag-icon-size-lg)",
  "tag-icon-xl": "var(--ui-tag-icon-size-xl)",
  "tag-gap-xs": "var(--ui-tag-gap-xs)",
  "tag-gap-sm": "var(--ui-tag-gap-sm)",
  "tag-gap-md": "var(--ui-tag-gap-md)",
  "tag-gap-lg": "var(--ui-tag-gap-lg)",
  "tag-gap-xl": "var(--ui-tag-gap-xl)",
  "page-inline": "var(--ui-page-padding-inline)",
  "page-block": "var(--ui-page-padding-block)",
};

export const radiusScale = {
  xs: "var(--ui-radius-xs)",
  sm: "var(--ui-radius-sm)",
  md: "var(--ui-radius-md)",
  lg: "var(--ui-radius-lg)",
  xl: "var(--ui-radius-xl)",
  "2xl": "var(--ui-radius-2xl)",
  "3xl": "var(--ui-radius-3xl)",
  base: "var(--ui-radius)",
};

export const fontFamilies = {
  sans: "var(--ui-font-sans)",
  mono: "var(--ui-font-mono)",
};

export const boxShadows = {
  "2xs": "var(--ui-shadow-2xs)",
  xs: "var(--ui-shadow-xs)",
  sm: "var(--ui-shadow-sm)",
  md: "var(--ui-shadow-md)",
  lg: "var(--ui-shadow-lg)",
  xl: "var(--ui-shadow-xl)",
  "2xl": "var(--ui-shadow-2xl)",
  up: "var(--ui-shadow-up)",
};

export const fontSizes = {
  "control-xs": [
    "var(--ui-control-font-size-xs)",
    "var(--ui-control-line-height-xs)",
  ],
  "control-sm": [
    "var(--ui-control-font-size-sm)",
    "var(--ui-control-line-height-sm)",
  ],
  "control-md": [
    "var(--ui-control-font-size-md)",
    "var(--ui-control-line-height-md)",
  ],
  "control-lg": [
    "var(--ui-control-font-size-lg)",
    "var(--ui-control-line-height-lg)",
  ],
  "control-xl": [
    "var(--ui-control-font-size-xl)",
    "var(--ui-control-line-height-xl)",
  ],
  "tag-xs": ["var(--ui-tag-font-size-xs)", "var(--ui-tag-line-height-xs)"],
  "tag-sm": ["var(--ui-tag-font-size-sm)", "var(--ui-tag-line-height-sm)"],
  "tag-md": ["var(--ui-tag-font-size-md)", "var(--ui-tag-line-height-md)"],
  "tag-lg": ["var(--ui-tag-font-size-lg)", "var(--ui-tag-line-height-lg)"],
  "tag-xl": ["var(--ui-tag-font-size-xl)", "var(--ui-tag-line-height-xl)"],
};

export const ringWidth = "var(--ui-focus-ring-width)";

export const extraThemeVars = {
  "--opacity-disabled": "var(--ui-opacity-disabled)",
};

export const flattenColors = (value, prefix = "", result = {}) => {
  for (const [key, entry] of Object.entries(value)) {
    const name =
      key === "DEFAULT" ? prefix : [prefix, key].filter(Boolean).join("-");

    if (typeof entry === "object") {
      flattenColors(entry, name, result);
    } else {
      result[name] = entry;
    }
  }

  return result;
};
