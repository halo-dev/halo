import {
  boxShadows,
  colors,
  fontFamilies,
  fontSizes,
  radiusScale,
  ringWidth,
  sizeScale,
} from "./theme-map.mjs";

const createWind4Preflight = (theme) => {
  const declarations = [];

  for (const [name, value] of Object.entries(theme.radius)) {
    declarations.push(`--radius-${name}: ${value};`);
  }

  for (const [name, value] of Object.entries(theme.font)) {
    declarations.push(`--font-${name}: ${value};`);
  }

  for (const [name, value] of Object.entries(theme.text)) {
    declarations.push(`--text-${name}-fontSize: ${value.fontSize};`);
    declarations.push(`--text-${name}-lineHeight: ${value.lineHeight};`);
  }

  for (const [name, value] of Object.entries(theme.spacing)) {
    declarations.push(`--spacing-${name}: ${value};`);
  }

  return `*, ::before, ::after, ::backdrop { ${declarations.join(" ")} }`;
};

/**
 * UnoCSS preset for Halo plugin UIs.
 *
 * Pass `{ preset: "wind4" }` when the project uses `presetWind4`. The
 * default mapping targets `presetWind3`.
 *
 * The Halo host defines the CSS variables globally. Import
 * `@halo-dev/design-tokens/tokens.css` only when rendering outside the host,
 * for example in a standalone documentation site or visual test.
 */
export default function presetHaloDesignTokens({ preset = "wind3" } = {}) {
  if (preset === "wind4") {
    const wind3 = presetHaloDesignTokens();
    const theme = {
      colors: wind3.theme.colors,
      spacing: wind3.theme.spacing,
      font: wind3.theme.fontFamily,
      text: Object.fromEntries(
        Object.entries(wind3.theme.fontSize).map(
          ([name, [fontSize, lineHeight]]) => [name, { fontSize, lineHeight }]
        )
      ),
      radius: wind3.theme.borderRadius,
      shadow: wind3.theme.boxShadow,
    };

    return {
      name: wind3.name,
      theme,
      shortcuts: [["ring", `ring-[length:${ringWidth}]`]],
      preflights: [
        {
          getCSS: () => createWind4Preflight(theme),
        },
      ],
    };
  }

  if (preset !== "wind3") {
    throw new Error(
      `Unsupported UnoCSS preset "${preset}". Expected "wind3" or "wind4".`
    );
  }

  return {
    name: "@halo-dev/design-tokens",
    theme: {
      colors,
      borderRadius: radiusScale,
      spacing: sizeScale,
      height: sizeScale,
      width: sizeScale,
      fontSize: fontSizes,
      fontFamily: fontFamilies,
      boxShadow: boxShadows,
      ringWidth: {
        DEFAULT: ringWidth,
      },
      opacity: {
        disabled: "var(--ui-opacity-disabled)",
      },
    },
  };
}
