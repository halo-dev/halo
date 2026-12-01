/**
 * WCAG contrast helpers for colors that cannot use theme tokens, such as
 * user-provided tag backgrounds and the theme playground.
 *
 * Supports 3/6-digit hex and opaque `oklch()` colors. Theme tokens are
 * authored in OKLCH, while user content and color inputs usually provide
 * sRGB hex, so both formats need to resolve to the same linear RGB space.
 */

const HEX_COLOR = /^#([0-9a-f]{3}|[0-9a-f]{6})$/i;
const OKLCH_COLOR =
  /^oklch\(\s*([+-]?(?:\d+\.?\d*|\.\d+)%?)\s+([+-]?(?:\d+\.?\d*|\.\d+)%?)\s+([+-]?(?:\d+\.?\d*|\.\d+)(?:deg|grad|rad|turn)?)(?:\s*\/\s*([+-]?(?:\d+\.?\d*|\.\d+)%?))?\s*\)$/i;
// User content cannot depend on the active theme, so keep this pair explicit.
const LIGHT_FOREGROUND = "#ffffff"; // design-token-allow
const DARK_FOREGROUND = "#0e1731"; // design-token-allow

type LinearRgb = readonly [number, number, number];

function normalizeHex(color: string): string | undefined {
  const match = HEX_COLOR.exec(color);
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

function parseNumber(value: string, scale = 1): number {
  return value.endsWith("%")
    ? (Number.parseFloat(value) / 100) * scale
    : Number.parseFloat(value);
}

function parseAngle(value: string): number {
  const angle = Number.parseFloat(value);

  if (value.endsWith("turn")) {
    return angle * 360;
  }

  if (value.endsWith("rad")) {
    return (angle * 180) / Math.PI;
  }

  if (value.endsWith("grad")) {
    return angle * 0.9;
  }

  return angle;
}

function hexToLinearRgb(color: string): LinearRgb | undefined {
  const hex = normalizeHex(color);
  if (!hex) {
    return undefined;
  }

  const channels = [0, 2, 4].map((offset) => {
    const value = parseInt(hex.slice(offset, offset + 2), 16) / 255;
    return value <= 0.04045 ? value / 12.92 : ((value + 0.055) / 1.055) ** 2.4;
  });

  return [channels[0], channels[1], channels[2]] as const;
}

function oklchToLinearRgb(color: string): LinearRgb | undefined {
  const match = OKLCH_COLOR.exec(color);
  if (!match) {
    return undefined;
  }

  const alpha = match[4] === undefined ? 1 : parseNumber(match[4]);
  if (alpha < 1) {
    return undefined;
  }

  const lightness = Math.min(1, Math.max(0, parseNumber(match[1])));
  const chroma = Math.max(0, parseNumber(match[2], 0.4));
  const hue = (parseAngle(match[3]) * Math.PI) / 180;
  const a = chroma * Math.cos(hue);
  const b = chroma * Math.sin(hue);

  const l = (lightness + 0.3963377774 * a + 0.2158037573 * b) ** 3;
  const m = (lightness - 0.1055613458 * a - 0.0638541728 * b) ** 3;
  const s = (lightness - 0.0894841775 * a - 1.291485548 * b) ** 3;

  const clamp = (value: number) => Math.min(1, Math.max(0, value));

  return [
    clamp(4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s),
    clamp(-1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s),
    clamp(-0.0041960863 * l - 0.7034186147 * m + 1.707614701 * s),
  ] as const;
}

function toLinearRgb(color: string): LinearRgb | undefined {
  const value = color.trim();

  return HEX_COLOR.test(value)
    ? hexToLinearRgb(value)
    : oklchToLinearRgb(value);
}

function getRelativeLuminance(color: string): number | undefined {
  const linear = toLinearRgb(color);

  if (!linear) {
    return undefined;
  }

  return 0.2126 * linear[0] + 0.7152 * linear[1] + 0.0722 * linear[2];
}

/**
 * Chooses the shared light or dark foreground with the higher WCAG contrast
 * ratio. Returns `undefined` for colors outside the supported formats.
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
 * Returns the WCAG 2.1 contrast ratio between two hex or opaque OKLCH colors.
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
