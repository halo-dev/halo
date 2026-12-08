import { readdirSync, readFileSync } from "node:fs";
import { join, relative } from "node:path";
import { fileURLToPath } from "node:url";
import presetHaloDesignTokens from "./unocss.mjs";

const normalize = (value) =>
  value
    .replace(/\s+/g, " ")
    .replace(/\(\s+/g, "(")
    .replace(/\s+\)/g, ")")
    .trim();

const flatten = (value, prefix = "", result = new Map()) => {
  for (const [key, entry] of Object.entries(value)) {
    const name =
      key === "DEFAULT" ? prefix : [prefix, key].filter(Boolean).join("-");

    if (typeof entry === "object") {
      flatten(entry, name, result);
    } else {
      result.set(name, normalize(entry));
    }
  }

  return result;
};

const css = readFileSync(new URL("./tailwind.css", import.meta.url), "utf8");
const defaultThemeCss = readFileSync(
  new URL("./themes/default.css", import.meta.url),
  "utf8"
);
const readThemePresetCss = (name) =>
  readFileSync(new URL(`./themes/${name}.css`, import.meta.url), "utf8");
const tailwind = new Map();
const declaration = /--color-([a-z0-9-]+)\s*:\s*([\s\S]*?);/g;
let match;

while ((match = declaration.exec(css))) {
  tailwind.set(match[1], normalize(match[2]));
}

const wind3 = presetHaloDesignTokens();
const wind4 = presetHaloDesignTokens({ preset: "wind4" });
const unocss = flatten(wind3.theme.colors);
const problems = [];

const compare = (label, expected, actual) => {
  for (const [name, value] of expected) {
    if (!actual.has(name)) {
      problems.push(`missing in UnoCSS ${label}: ${name}`);
    } else if (actual.get(name) !== value) {
      problems.push(
        `value mismatch for ${label} ${name}:\n  tailwind: ${value}\n  unocss: ${actual.get(name)}`
      );
    }
  }

  for (const name of actual.keys()) {
    if (!expected.has(name)) {
      problems.push(`missing in Tailwind ${label}: ${name}`);
    }
  }
};

compare("color", tailwind, unocss);
compare("Wind4 color", tailwind, flatten(wind4.theme.colors));

const blockAt = (source, selector) => {
  const start = source.indexOf(selector);

  if (start === -1) {
    return "";
  }

  const open = source.indexOf("{", start);
  let depth = 0;

  for (let index = open; index < source.length; index += 1) {
    if (source[index] === "{") {
      depth += 1;
    }

    if (source[index] === "}") {
      depth -= 1;

      if (depth === 0) {
        return source.slice(open, index + 1);
      }
    }
  }

  return "";
};

const themeBlock = (name) => blockAt(defaultThemeCss, `[data-theme="${name}"]`);
const themePresetBlock = (preset, theme) =>
  blockAt(
    readThemePresetCss(preset),
    `[data-theme-preset="${preset}"][data-theme="${theme}"]`
  );

const declaredColors = (block) =>
  new Set(
    [...block.matchAll(/(--ui-color-[a-z0-9-]+)\s*:/g)].map(([, name]) => name)
  );

const lightBlock = themeBlock("light");
const darkBlock = themeBlock("dark");
const lightColors = declaredColors(lightBlock);
const darkColors = declaredColors(darkBlock);

if (!lightColors.size || !darkColors.size) {
  problems.push("missing light or dark theme color declarations");
}

for (const name of new Set([...lightColors, ...darkColors])) {
  if (!lightColors.has(name)) {
    problems.push(`missing in light theme: ${name}`);
  }

  if (!darkColors.has(name)) {
    problems.push(`missing in dark theme: ${name}`);
  }
}

const themePresetNames = readdirSync(new URL("./themes/", import.meta.url))
  .filter((file) => file.endsWith(".css") && file !== "default.css")
  .map((file) => file.slice(0, -".css".length))
  .sort();
const themePresetBlocks = [];

for (const preset of themePresetNames) {
  for (const theme of ["light", "dark"]) {
    const label = `theme preset "${preset}" ${theme}`;
    const block = themePresetBlock(preset, theme);

    if (!block) {
      problems.push(`missing ${label} theme block`);
      continue;
    }

    const colors = declaredColors(block);

    if (!colors.size) {
      problems.push(`missing ${label} color declarations`);
      continue;
    }

    for (const name of lightColors) {
      if (!colors.has(name)) {
        problems.push(`missing in ${label}: ${name}`);
      }
    }

    for (const name of colors) {
      if (!lightColors.has(name)) {
        problems.push(`unknown token in ${label}: ${name}`);
      }
    }

    themePresetBlocks.push({ label, block, ascending: theme === "dark" });
  }
}

for (const [name, value] of tailwind) {
  const reference = /^var\((--ui-color-[a-z0-9-]+)\)$/.exec(value);

  if (reference && !lightColors.has(reference[1])) {
    problems.push(
      `color ${name} references an undefined token: ${reference[1]}`
    );
  }
}

const neutralStateRamp = [
  "surface-subtle",
  "surface-muted",
  "surface-selected",
  "surface-pressed",
  "surface-pressed-strong",
];

const lightnessOf = (block, token) => {
  const declaration = new RegExp(
    `--ui-color-${token}\\s*:\\s*oklch\\(\\s*([\\d.]+)`
  ).exec(block);

  return declaration ? Number(declaration[1]) : undefined;
};

const themeBlocks = [
  { label: "light", block: lightBlock, ascending: false },
  { label: "dark", block: darkBlock, ascending: true },
  ...themePresetBlocks,
];

for (const { label, block, ascending } of themeBlocks) {
  const steps = neutralStateRamp.map((token) => lightnessOf(block, token));

  if (steps.some((step) => step === undefined)) {
    problems.push(`missing neutral state ramp in ${label}`);
    continue;
  }

  for (let index = 1; index < steps.length; index += 1) {
    const ordered = ascending
      ? steps[index] > steps[index - 1]
      : steps[index] < steps[index - 1];

    if (!ordered) {
      problems.push(
        `neutral state ramp is out of order in ${label}: ` +
          `${neutralStateRamp[index - 1]} (${steps[index - 1]}) -> ` +
          `${neutralStateRamp[index]} (${steps[index]})`
      );
    }
  }
}

const hoverRamp = [
  "surface-hover-subtle",
  "surface-hover",
  "surface-hover-strong",
];

for (const { label, block, ascending } of themeBlocks) {
  const steps = hoverRamp.map((token) => lightnessOf(block, token));

  if (steps.some((step) => step === undefined)) {
    problems.push(`missing hover ramp in ${label}`);
    continue;
  }

  for (let index = 1; index < steps.length; index += 1) {
    const ordered = ascending
      ? steps[index] > steps[index - 1]
      : steps[index] < steps[index - 1];

    if (!ordered) {
      problems.push(
        `hover ramp is out of order in ${label}: ` +
          `${hoverRamp[index - 1]} (${steps[index - 1]}) -> ` +
          `${hoverRamp[index]} (${steps[index]})`
      );
    }
  }
}

const spacing = new Map();
const spacingDeclaration = /--spacing-([a-z0-9-]+)\s*:\s*([\s\S]*?);/g;
while ((match = spacingDeclaration.exec(css))) {
  spacing.set(match[1], normalize(match[2]));
}

const spacingUno = flatten(wind3.theme.spacing ?? {});
compare("spacing", spacing, spacingUno);

const heightUno = flatten(wind3.theme.height ?? {});
compare("height", spacing, heightUno);

const widthUno = flatten(wind3.theme.width ?? {});
compare("width", spacing, widthUno);

compare("Wind4 spacing", spacing, flatten(wind4.theme.spacing ?? {}));

const radius = new Map();
const radiusDeclaration = /--radius-([a-z0-9-]+)\s*:\s*([\s\S]*?);/g;
while ((match = radiusDeclaration.exec(css))) {
  radius.set(match[1], normalize(match[2]));
}

compare("radius", radius, flatten(wind3.theme.borderRadius ?? {}));
compare("Wind4 radius", radius, flatten(wind4.theme.radius ?? {}));

const fontFamily = new Map();
const fontDeclaration = /--font-([a-z0-9-]+)\s*:\s*([\s\S]*?);/g;
while ((match = fontDeclaration.exec(css))) {
  fontFamily.set(match[1], normalize(match[2]));
}

compare("font family", fontFamily, flatten(wind3.theme.fontFamily ?? {}));
compare("Wind4 font family", fontFamily, flatten(wind4.theme.font ?? {}));

const shadow = new Map();
const shadowDeclaration = /--shadow-([a-z0-9-]+)\s*:\s*([\s\S]*?);/g;
while ((match = shadowDeclaration.exec(css))) {
  shadow.set(match[1], normalize(match[2]));
}

compare("shadow", shadow, flatten(wind3.theme.boxShadow ?? {}));
compare("Wind4 shadow", shadow, flatten(wind4.theme.shadow ?? {}));

const fontSize = new Map();
const textDeclaration = /--text-([a-z0-9-]+)\s*:\s*([\s\S]*?);/g;
while ((match = textDeclaration.exec(css))) {
  const name = match[1];
  if (name.endsWith("--line-height")) {
    fontSize.set(`line-height:${name.slice(0, -13)}`, normalize(match[2]));
  } else {
    fontSize.set(name, normalize(match[2]));
  }
}

const toFontSizeMap = (values) => {
  const result = new Map();

  for (const [name, value] of Object.entries(values)) {
    if (Array.isArray(value)) {
      result.set(name, normalize(String(value[0])));
      const lineHeight = value[1];
      if (typeof lineHeight === "string") {
        result.set(`line-height:${name}`, normalize(lineHeight));
      } else if (
        lineHeight &&
        typeof lineHeight === "object" &&
        "lineHeight" in lineHeight
      ) {
        result.set(
          `line-height:${name}`,
          normalize(String(lineHeight.lineHeight))
        );
      }
    } else if (typeof value === "string") {
      result.set(name, normalize(value));
    } else if (value && typeof value === "object") {
      result.set(name, normalize(String(value.fontSize)));
      if (value.lineHeight) {
        result.set(`line-height:${name}`, normalize(String(value.lineHeight)));
      }
    }
  }

  return result;
};

compare("font size", fontSize, toFontSizeMap(wind3.theme.fontSize ?? {}));
compare("Wind4 font size", fontSize, toFontSizeMap(wind4.theme.text ?? {}));

const defaultRingWidth = /--default-ring-width\s*:\s*([\s\S]*?);/.exec(
  css
)?.[1];
const wind3RingWidth = wind3.theme.ringWidth?.DEFAULT;
const wind4RingShortcut = wind4.shortcuts?.find(
  ([name]) => name === "ring"
)?.[1];

if (!defaultRingWidth) {
  problems.push("missing in Tailwind default ring width");
}

if (!wind3RingWidth) {
  problems.push("missing in UnoCSS Wind3 default ring width");
}

if (
  defaultRingWidth &&
  wind3RingWidth &&
  normalize(defaultRingWidth) !== normalize(wind3RingWidth)
) {
  problems.push(
    "value mismatch for Wind3 default ring width:\n" +
      `  tailwind: ${normalize(defaultRingWidth)}\n` +
      `  unocss: ${normalize(wind3RingWidth)}`
  );
}

if (!wind4RingShortcut) {
  problems.push("missing in UnoCSS Wind4 default ring width");
}

if (defaultRingWidth && wind4RingShortcut) {
  const expected = `ring-[length:${normalize(defaultRingWidth)}]`;

  if (normalize(wind4RingShortcut) !== normalize(expected)) {
    problems.push(
      "value mismatch for Wind4 default ring width:\n" +
        `  tailwind: ${normalize(defaultRingWidth)}\n` +
        `  unocss: ${normalize(wind4RingShortcut)}`
    );
  }
}

if (problems.length) {
  console.error("Design token mappings are out of sync:\n");
  console.error(problems.join("\n"));
  process.exit(1);
}

const uiRoot = fileURLToPath(new URL("../../../", import.meta.url));
const sourceRoots = [
  "console-src",
  "uc-src",
  "src",
  "packages/components/src",
  "packages/editor/src",
];
const sourceExtensions = new Set([".css", ".mts", ".ts", ".vue"]);
// These files carry user content colors or color-picker defaults, not UI chrome.
const allowedFiles = new Set([
  "packages/editor/src/components/common/ColorPickerDropdown.vue",
  "packages/editor/src/extensions/color/index.ts",
  "packages/editor/src/extensions/highlight/HighlightBubbleItem.vue",
  "packages/editor/src/extensions/highlight/HighlightToolbarItem.vue",
  "packages/editor/src/extensions/highlight/index.ts",
  "packages/editor/src/extensions/table/table-cell.ts",
  "packages/editor/src/extensions/table/table-header.ts",
  "packages/editor/src/extensions/text-style/index.ts",
  "packages/editor/src/styles/search.css",
  "src/formkit/inputs/color/ColorInput.vue",
]);
const banned = [
  { pattern: /\bbg-white\b/, message: "use bg-surface instead of bg-white" },
  {
    pattern: /\bring-white\b/,
    message: "use ring-surface instead of ring-white",
  },
  {
    pattern: /\b(?:fill|stroke)-(?:white|black|gray-\d{2,3})\b/,
    message:
      "use a semantic fill/stroke token (for example fill-surface-elevated or stroke-border), or mark deliberate content colors with design-token-allow",
  },
  {
    pattern: /#(?:[0-9a-f]{3}|[0-9a-f]{6})\b/i,
    message:
      "use a design token instead of a raw hex color, or mark user content with design-token-allow",
  },
  {
    pattern: /\brgba?\(\s*\d/,
    message:
      "use a design token instead of a raw rgb color, or mark user content with design-token-allow",
  },
  {
    pattern: /\boklch\(\s*[\d.]/i,
    message:
      "use a design token instead of a raw oklch color, or mark user content with design-token-allow",
  },
  {
    pattern:
      /\b(?:hover|group-hover|active):bg-surface-(?:muted|subtle|fill)\b/,
    message:
      "use surface-hover/selected/pressed for interaction states instead of a static surface token",
  },
  {
    pattern: /\bactive:bg-surface-(?:hover|hover-subtle|hover-strong)\b/,
    message: "use surface-pressed for pressed states instead of a hover token",
  },
  {
    pattern: /\b(?:hover|group-hover|active):bg-border\b/,
    message:
      "use a surface state token instead of border as an interaction fill",
  },
];
const violations = [];

const walk = (root) => {
  for (const entry of readdirSync(root, { withFileTypes: true })) {
    if (
      ["dist", "node_modules", "stories", "storybook-static"].includes(
        entry.name
      )
    ) {
      continue;
    }

    const path = join(root, entry.name);
    if (entry.isDirectory()) {
      walk(path);
      continue;
    }

    if (
      !sourceExtensions.has(entry.name.slice(entry.name.lastIndexOf("."))) ||
      entry.name.endsWith(".spec.ts") ||
      entry.name.endsWith(".stories.ts")
    ) {
      continue;
    }

    const file = relative(uiRoot, path).replaceAll("\\", "/");
    if (allowedFiles.has(file)) {
      continue;
    }

    const lines = readFileSync(path, "utf8").split("\n");
    for (const [index, line] of lines.entries()) {
      if (line.includes("design-token-allow")) {
        continue;
      }

      for (const rule of banned) {
        if (rule.pattern.test(line)) {
          violations.push(`${file}:${index + 1}: ${rule.message}`);
        }
      }
    }
  }
};

for (const root of sourceRoots) {
  walk(join(uiRoot, root));
}

if (violations.length) {
  console.error("Design token policy violations:\n");
  console.error(violations.join("\n"));
  process.exit(1);
}
