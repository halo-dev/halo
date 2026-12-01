const color = (name) => `var(--ui-color-${name})`;
const mix = (name, percent, base) =>
  `color-mix(in oklab, ${color(name)} ${percent}%, ${base})`;

const surface = color("surface");
const foreground = color("foreground");
const mixColor = color("mix");

const stateColor = (name, strongPercent = 60) => ({
  DEFAULT: color(name),
  foreground: color(`${name}-foreground`),
  soft: mix(name, 12, surface),
  strong: mix(name, strongPercent, foreground),
  hover: mix(name, 90, mixColor),
  active: mix(name, 82, mixColor),
});

const legacyState = (name) => ({
  50: mix(name, 12, surface),
  100: mix(name, 12, surface),
  200: mix(name, 30, surface),
  300: mix(name, 45, surface),
  400: mix(name, 65, surface),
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
  600: `color-mix(in oklab, ${color("foreground-secondary")} 88%, ${foreground})`,
  700: color("foreground-secondary"),
  800: `color-mix(in oklab, ${foreground} 88%, ${color("foreground-secondary")})`,
  900: foreground,
  950: foreground,
};

const legacyLink = {
  50: mix("primary", 12, surface),
  100: mix("primary", 12, surface),
  200: mix("primary", 30, surface),
  300: mix("primary", 45, surface),
  400: mix("primary", 65, surface),
  500: color("primary"),
  600: mix("primary", 88, foreground),
  700: mix("primary", 52, foreground),
  800: mix("primary", 46, foreground),
  900: mix("primary", 40, foreground),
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
        secondary: stateColor("secondary"),
        danger: stateColor("danger"),
        success: stateColor("success"),
        warning: stateColor("warning"),
        info: stateColor("info"),
        link: {
          DEFAULT: mix("primary", 52, foreground),
          hover: color("primary"),
          soft: mix("primary", 12, surface),
        },
        gray: legacyGray,
        green: legacyState("success"),
        red: legacyState("danger"),
        orange: legacyState("warning"),
        yellow: legacyState("warning"),
        sky: legacyState("info"),
        blue: legacyLink,
        teal: {
          50: mix("primary", 12, surface),
          500: color("primary"),
          600: mix("primary", 88, foreground),
          700: mix("primary", 52, foreground),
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
