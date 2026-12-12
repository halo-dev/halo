import { readdirSync, readFileSync } from "node:fs";
import { join, relative } from "node:path";
import { fileURLToPath } from "node:url";

const generatedCss = readFileSync(
  new URL("./themes/generated.css", import.meta.url),
  "utf8"
);
const tailwindCss = readFileSync(
  new URL("./tailwind/generated.css", import.meta.url),
  "utf8"
);
const derivedCss = readFileSync(
  new URL("./derived/generated.css", import.meta.url),
  "utf8"
);
const problems = [];

const tailwind = new Map();
const declaration = /--color-([a-z0-9-]+)\s*:\s*([\s\S]*?);/g;
let match;

while ((match = declaration.exec(tailwindCss))) {
  tailwind.set(match[1], match[2].trim());
}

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

const themeBlock = (name) => blockAt(generatedCss, `[data-theme="${name}"]`);
const themePresetBlock = (preset, theme) =>
  blockAt(
    generatedCss,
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
const derivedColorNames = new Set(
  [...derivedCss.matchAll(/(--ui-color-[a-z0-9-]+)\s*:/g)].map(
    ([, name]) => name
  )
);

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

const themePresetNames = [
  ...new Set(
    [...generatedCss.matchAll(/\[data-theme-preset="([^"]+)"\]/g)].map(
      (match) => match[1]
    )
  ),
]
  .filter((preset) => preset !== "default")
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

  if (
    reference &&
    !lightColors.has(reference[1]) &&
    !derivedColorNames.has(reference[1])
  ) {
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
  {
    pattern:
      /var\(--ui-color-(?:primary|neutral|secondary|danger|success|warning|info|link)-(?:soft|strong|hover|active)\)/,
    message:
      "derive the color from its base token with color-mix() instead of reading a root-scoped derived variable",
  },
  {
    pattern: /var\(--ui-color-(?:link|selection-background)\)/,
    message:
      "derive the color from its base token with color-mix() instead of reading a root-scoped derived variable",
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
