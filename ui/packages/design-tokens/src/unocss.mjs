const color = (name) => `var(--ui-color-${name})`;

const stateColor = (name) => ({
  DEFAULT: color(name),
  foreground: color(`${name}-foreground`),
  soft: color(`${name}-soft`),
  strong: color(`${name}-strong`),
});

const interactiveStateColor = (name) => ({
  ...stateColor(name),
  hover: color(`${name}-hover`),
  active: color(`${name}-active`),
});

const palette = (name) => ({
  50: color(`${name}-soft`),
  100: color(`${name}-soft`),
  200: `color-mix(in oklab, ${color(name)} 30%, ${color("surface")})`,
  300: `color-mix(in oklab, ${color(name)} 45%, ${color("surface")})`,
  400: `color-mix(in oklab, ${color(name)} 65%, ${color("surface")})`,
  500: color(name),
  600: color(name),
  700: color(`${name}-strong`),
  800: color(`${name}-strong`),
  900: color(`${name}-strong`),
  950: color(`${name}-strong`),
});

const linkPalette = {
  50: color("link-soft"),
  100: color("link-soft"),
  200: `color-mix(in oklab, ${color("link")} 30%, ${color("surface")})`,
  300: `color-mix(in oklab, ${color("link")} 45%, ${color("surface")})`,
  400: `color-mix(in oklab, ${color("link")} 65%, ${color("surface")})`,
  500: color("link"),
  600: color("link"),
  700: color("link-hover"),
  800: color("link-hover"),
  900: color("link-hover"),
};

/**
 * UnoCSS preset for Halo plugin UIs.
 *
 * The Halo host already defines the CSS variables globally. Import
 * `@halo-dev/design-tokens/theme.css` only when rendering outside the host,
 * for example in a standalone documentation site or visual test.
 */
export default function presetHaloDesignTokens() {
  return {
    name: "@halo-dev/design-tokens",
    theme: {
      colors: {
        background: color("background"),
        surface: {
          DEFAULT: color("surface"),
          subtle: color("surface-subtle"),
          muted: color("surface-muted"),
        },
        overlay: color("overlay"),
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
        primary: interactiveStateColor("primary"),
        secondary: interactiveStateColor("secondary"),
        danger: interactiveStateColor("danger"),
        success: stateColor("success"),
        warning: stateColor("warning"),
        info: stateColor("info"),
        link: {
          DEFAULT: color("link"),
          hover: color("link-hover"),
          soft: color("link-soft"),
        },
        gray: {
          50: color("surface-subtle"),
          100: color("surface-muted"),
          200: color("border"),
          300: color("border-strong"),
          400: color("foreground-subtle"),
          500: color("foreground-muted"),
          600: color("foreground-secondary"),
          700: color("foreground-secondary"),
          800: color("foreground"),
          900: color("foreground"),
          950: color("foreground"),
        },
        green: palette("success"),
        red: palette("danger"),
        orange: palette("warning"),
        yellow: palette("warning"),
        sky: palette("info"),
        blue: linkPalette,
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
      },
    },
  };
}
