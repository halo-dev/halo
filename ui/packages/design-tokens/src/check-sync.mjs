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
