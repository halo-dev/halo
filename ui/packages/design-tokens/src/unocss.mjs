const color = (name) => `var(--ui-color-${name})`;
const mix = (name, percent, base) =>
  `color-mix(in oklab, ${color(name)} ${percent}%, ${base})`;

const surface = color("surface");
const foreground = color("foreground");
const mixColor = color("mix");

const stateColor = (name, strongPercent = 60) => ({
  DEFAULT: color(name),
  foreground: color(`${name}-foreground`),
  soft: mix(name, 12, "transparent"),
  strong: mix(name, strongPercent, foreground),
  hover: mix(name, 90, mixColor),
  active: mix(name, 82, mixColor),
});

const legacyState = (name) => ({
  50: mix(name, 12, "transparent"),
  100: mix(name, 12, "transparent"),
  200: mix(name, 30, "transparent"),
  300: mix(name, 45, "transparent"),
  400: mix(name, 65, "transparent"),
  500: color(name),
  600: mix(name, 88, foreground),
  700: mix(name, 60, foreground),
  800: mix(name, 50, foreground),
  900: mix(name, 42, foreground),
  950: mix(name, 36, foreground),
});

const legacyGray = {
  50: color("surface-subtle"),
  100: color("surface-muted"),
  200: color("border"),
  300: color("border-strong"),
  400: color("foreground-subtle"),
  500: color("foreground-muted"),
  600: mix("foreground-muted", 50, color("foreground-secondary")),
  700: color("foreground-secondary"),
  800: `color-mix(in oklab, ${foreground} 88%, ${color("foreground-secondary")})`,
  900: foreground,
  950: foreground,
};

const legacyLink = {
  50: mix("primary", 12, "transparent"),
  100: mix("primary", 12, "transparent"),
  200: mix("primary", 30, "transparent"),
  300: mix("primary", 45, "transparent"),
  400: mix("primary", 65, "transparent"),
  500: color("primary"),
  600: mix("primary", 52, foreground),
  700: mix("primary", 40, foreground),
  800: mix("primary", 36, foreground),
  900: mix("primary", 32, foreground),
};

/**
 * UnoCSS preset for Halo plugin UIs.
 *
 * The Halo host defines the CSS variables globally. Import
 * `@halo-dev/design-tokens/tokens.css` only when rendering outside the host,
 * for example in a standalone documentation site or visual test.
 */
export default function presetHaloDesignTokens() {
  return {
    name: "@halo-dev/design-tokens",
    theme: {
      colors: {
        background: color("background"),
        surface: {
          DEFAULT: surface,
          subtle: color("surface-subtle"),
          muted: color("surface-muted"),
          elevated: color("surface-elevated"),
        },
        overlay: color("overlay"),
        scrim: {
          DEFAULT: color("scrim"),
          strong: color("scrim-strong"),
        },
        inverse: color("inverse"),
        foreground: {
          DEFAULT: foreground,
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
        primary: stateColor("primary", 52),
        neutral: stateColor("neutral"),
        secondary: stateColor("neutral"),
        danger: stateColor("danger"),
        success: stateColor("success"),
        warning: stateColor("warning"),
        info: stateColor("info"),
        link: {
          DEFAULT: mix("primary", 52, foreground),
          hover: mix("primary", 40, foreground),
          soft: mix("primary", 12, "transparent"),
        },
        gray: legacyGray,
        green: legacyState("success"),
        red: legacyState("danger"),
        orange: legacyState("warning"),
        yellow: legacyState("warning"),
        sky: legacyState("info"),
        blue: legacyLink,
        teal: {
          50: mix("primary", 12, "transparent"),
          500: color("primary"),
          600: mix("primary", 52, foreground),
          700: mix("primary", 40, foreground),
        },
      },
      borderRadius: {
        xs: "var(--ui-radius-xs)",
        sm: "var(--ui-radius-sm)",
        md: "var(--ui-radius-md)",
        lg: "var(--ui-radius-lg)",
        xl: "var(--ui-radius-xl)",
        "2xl": "var(--ui-radius-2xl)",
        "3xl": "var(--ui-radius-3xl)",
        base: "var(--ui-radius)",
      },
      spacing: {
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
      },
      fontSize: {
        "control-xs": [
          "var(--ui-control-font-size-xs)",
          { lineHeight: "var(--ui-control-line-height-xs)" },
        ],
        "control-sm": [
          "var(--ui-control-font-size-sm)",
          { lineHeight: "var(--ui-control-line-height-sm)" },
        ],
        "control-md": [
          "var(--ui-control-font-size-md)",
          { lineHeight: "var(--ui-control-line-height-md)" },
        ],
        "control-lg": [
          "var(--ui-control-font-size-lg)",
          { lineHeight: "var(--ui-control-line-height-lg)" },
        ],
        "control-xl": [
          "var(--ui-control-font-size-xl)",
          { lineHeight: "var(--ui-control-line-height-xl)" },
        ],
        "tag-xs": [
          "var(--ui-tag-font-size-xs)",
          { lineHeight: "var(--ui-tag-line-height-xs)" },
        ],
        "tag-sm": [
          "var(--ui-tag-font-size-sm)",
          { lineHeight: "var(--ui-tag-line-height-sm)" },
        ],
        "tag-md": [
          "var(--ui-tag-font-size-md)",
          { lineHeight: "var(--ui-tag-line-height-md)" },
        ],
        "tag-lg": [
          "var(--ui-tag-font-size-lg)",
          { lineHeight: "var(--ui-tag-line-height-lg)" },
        ],
        "tag-xl": [
          "var(--ui-tag-font-size-xl)",
          { lineHeight: "var(--ui-tag-line-height-xl)" },
        ],
      },
      fontFamily: {
        sans: "var(--ui-font-sans)",
        mono: "var(--ui-font-mono)",
      },
      boxShadow: {
        "2xs": "var(--ui-shadow-2xs)",
        xs: "var(--ui-shadow-xs)",
        sm: "var(--ui-shadow-sm)",
        md: "var(--ui-shadow-md)",
        lg: "var(--ui-shadow-lg)",
        xl: "var(--ui-shadow-xl)",
        "2xl": "var(--ui-shadow-2xl)",
        up: "var(--ui-shadow-up)",
      },
    },
  };
}
