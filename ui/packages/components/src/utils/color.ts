/**
 * WCAG contrast helpers for colors that cannot use theme tokens, such as
 * user-provided tag backgrounds and the theme playground.
 */

const HEX_COLOR = /^#([0-9a-f]{3}|[0-9a-f]{6})$/i;
// User content cannot depend on the active theme, so keep this pair explicit.
const LIGHT_FOREGROUND = "#ffffff"; // design-token-allow
const DARK_FOREGROUND = "#0e1731"; // design-token-allow

function normalizeHex(color: string): string | undefined {
  const match = HEX_COLOR.exec(color.trim());
  if (!match) {
    return undefined;
  }

  const value = match[1];
  return value.length === 3
    ? value
        .split("")
        .map((char) => char + char)
        .join("")
    : value;
}

function getRelativeLuminance(color: string): number | undefined {
  const hex = normalizeHex(color);
  if (!hex) {
    return undefined;
  }

  const channels = [0, 2, 4].map((offset) => {
    const value = parseInt(hex.slice(offset, offset + 2), 16) / 255;
    return value <= 0.03928 ? value / 12.92 : ((value + 0.055) / 1.055) ** 2.4;
  });

  return 0.2126 * channels[0] + 0.7152 * channels[1] + 0.0722 * channels[2];
}

/**
 * Chooses the shared light or dark foreground with the higher WCAG contrast
 * ratio. Returns `undefined` for colors outside the supported hex formats.
 */
export function getContrastColor(color: string): string | undefined {
  const lightContrast = getContrastRatio(color, LIGHT_FOREGROUND);
  const darkContrast = getContrastRatio(color, DARK_FOREGROUND);

  if (lightContrast === undefined || darkContrast === undefined) {
    return undefined;
  }

  return lightContrast >= darkContrast ? LIGHT_FOREGROUND : DARK_FOREGROUND;
}

/**
 * Returns the WCAG 2.1 contrast ratio between two hex colors.
 */
export function getContrastRatio(
  background: string,
  foreground: string
): number | undefined {
  const backgroundLuminance = getRelativeLuminance(background);
  const foregroundLuminance = getRelativeLuminance(foreground);

  if (backgroundLuminance === undefined || foregroundLuminance === undefined) {
    return undefined;
  }

  const lighter = Math.max(backgroundLuminance, foregroundLuminance);
  const darker = Math.min(backgroundLuminance, foregroundLuminance);

  return (lighter + 0.05) / (darker + 0.05);
}
