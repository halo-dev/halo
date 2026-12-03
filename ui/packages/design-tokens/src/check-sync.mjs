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

const unocss = flatten(presetHaloDesignTokens().theme.colors);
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

const spacing = new Map();
const spacingDeclaration = /--spacing-([a-z0-9-]+)\s*:\s*([\s\S]*?);/g;
while ((match = spacingDeclaration.exec(css))) {
  spacing.set(match[1], normalize(match[2]));
}

const spacingUno = flatten(presetHaloDesignTokens().theme.spacing ?? {});
compare("spacing", spacing, spacingUno);

const heightUno = flatten(presetHaloDesignTokens().theme.height ?? {});
compare("height", spacing, heightUno);

const widthUno = flatten(presetHaloDesignTokens().theme.width ?? {});
compare("width", spacing, widthUno);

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

const fontSizeUno = new Map();
for (const [name, value] of Object.entries(
  presetHaloDesignTokens().theme.fontSize ?? {}
)) {
  if (Array.isArray(value)) {
    fontSizeUno.set(name, normalize(String(value[0])));
    const lineHeight = value[1];
    if (typeof lineHeight === "string") {
      fontSizeUno.set(`line-height:${name}`, normalize(lineHeight));
    } else if (
      lineHeight &&
      typeof lineHeight === "object" &&
      "lineHeight" in lineHeight
    ) {
      fontSizeUno.set(
        `line-height:${name}`,
        normalize(String(lineHeight.lineHeight))
      );
    }
  } else if (typeof value === "string") {
    fontSizeUno.set(name, normalize(value));
  }
}

compare("font size", fontSize, fontSizeUno);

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
