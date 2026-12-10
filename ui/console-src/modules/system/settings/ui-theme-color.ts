export function hexToCssColor(hex: string, alpha?: string) {
  const normalized = hex.replace("#", "");
  const red = Number.parseInt(normalized.slice(0, 2), 16);
  const green = Number.parseInt(normalized.slice(2, 4), 16);
  const blue = Number.parseInt(normalized.slice(4, 6), 16);
  return alpha ? `rgb(${red} ${green} ${blue} / ${alpha})` : hex;
}

let colorProbe: HTMLDivElement | undefined;
let colorCanvas: HTMLCanvasElement | undefined;
const colorHexCache = new Map<string, string>();

export function resolveColorToHex(
  value: string,
  variables: Record<string, string>
) {
  if (!value) {
    return "#000000"; // design-token-allow
  }

  const cacheKey = `${value}|${Object.entries(variables)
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
  colorProbe.style.backgroundColor = value;
  const resolved = getComputedStyle(colorProbe).backgroundColor;

  if (!colorCanvas) {
    colorCanvas = document.createElement("canvas");
    colorCanvas.width = 1;
    colorCanvas.height = 1;
  }
  const context = colorCanvas.getContext("2d", { willReadFrequently: true });
  if (!context) {
    return "#000000"; // design-token-allow
  }
  context.fillStyle = resolved;
  context.fillRect(0, 0, 1, 1);
  const [red, green, blue, alpha] = context.getImageData(0, 0, 1, 1).data;
  const hex = `#${[red, green, blue, alpha]
    .map((channel) => channel.toString(16).padStart(2, "0"))
    .join("")}`;
  colorHexCache.set(cacheKey, hex);
  return hex;
}
