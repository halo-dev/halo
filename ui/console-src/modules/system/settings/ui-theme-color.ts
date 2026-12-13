import Color from "colorjs.io";

export function hexToCssColor(hex: string, alpha?: string) {
  const normalized = hex.replace("#", "");
  const red = Number.parseInt(normalized.slice(0, 2), 16);
  const green = Number.parseInt(normalized.slice(2, 4), 16);
  const blue = Number.parseInt(normalized.slice(4, 6), 16);
  return alpha ? `rgb(${red} ${green} ${blue} / ${alpha})` : hex;
}

let colorProbe: HTMLDivElement | undefined;
const colorHexCache = new Map<string, string>();

type SrgbColor = {
  coords: number[];
  alpha: number;
};

const ColorConstructor = Color as unknown as new (value: string) => {
  to(space: string): SrgbColor;
};

export function cssColorToHex(value: string) {
  try {
    const color = new ColorConstructor(value).to("srgb");
    const [red, green, blue] = color.coords;
    const alpha = Number(color.alpha);

    const channels =
      Number.isFinite(alpha) && alpha < 1
        ? [red, green, blue, alpha]
        : [red, green, blue];

    return `#${channels
      .map((channel) => {
        if (!Number.isFinite(channel)) {
          return "00";
        }
        return Math.round(Math.min(1, Math.max(0, channel)) * 255)
          .toString(16)
          .padStart(2, "0");
      })
      .join("")}`;
  } catch {
    return undefined;
  }
}

export function resolveColorToHex(
  value: string,
  variables: Record<string, string>,
  appearance?: "light" | "dark"
) {
  if (!value) {
    return "#000000"; // design-token-allow
  }

  const cacheKey = `${appearance ?? "none"}|${value}|${Object.entries(variables)
    .map(([name, variable]) => `${name}:${variable}`)
    .join(";")}`;
  const cached = colorHexCache.get(cacheKey);
  if (cached) {
    return cached;
  }

  if (!colorProbe) {
    colorProbe = document.createElement("div");
    colorProbe.style.cssText =
      "position:fixed;left:-9999px;top:-9999px;width:1px;height:1px;pointer-events:none;";
    document.body.appendChild(colorProbe);
  }
  for (const name of Array.from(colorProbe.style)) {
    if (name.startsWith("--ui-")) {
      colorProbe.style.removeProperty(name);
    }
  }
  for (const [name, variable] of Object.entries(variables)) {
    colorProbe.style.setProperty(name, variable);
  }
  if (appearance) {
    colorProbe.dataset.theme = appearance;
  } else {
    delete colorProbe.dataset.theme;
  }
  colorProbe.style.backgroundColor = value;
  const resolved = getComputedStyle(colorProbe).backgroundColor;

  const hex = cssColorToHex(resolved) ?? "#000000"; // design-token-allow
  colorHexCache.set(cacheKey, hex);
  return hex;
}
