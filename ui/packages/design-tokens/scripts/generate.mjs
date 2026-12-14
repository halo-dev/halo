import { existsSync, readFileSync, readdirSync, writeFileSync } from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import yaml from "js-yaml";
import {
  boxShadows,
  colors,
  derivedColors,
  extraThemeVars,
  flattenColors,
  fontFamilies,
  fontSizes,
  radiusScale,
  ringWidth,
  sizeScale,
} from "../src/theme-map.mjs";

const scriptDir = path.dirname(fileURLToPath(import.meta.url));
const packageRoot = path.resolve(scriptDir, "..");
const repoRoot = path.resolve(packageRoot, "../../..");
const themeDir = path.join(
  repoRoot,
  "application/src/main/resources/extensions"
);
const catalogPath = path.join(packageRoot, "src/tokens.json");
const tokensCssPath = path.join(packageRoot, "src/tokens.css");
const outputPath = path.join(packageRoot, "src/themes/generated.css");
const derivedPath = path.join(packageRoot, "src/derived/generated.css");
const tailwindPath = path.join(packageRoot, "src/tailwind/generated.css");
const tokenKeysPath = path.join(
  repoRoot,
  "ui/console-src/modules/system/settings/ui-theme-token-keys.generated.ts"
);
const checkOnly = process.argv.includes("--check");

const fail = (message) => {
  console.error(`Design token generation failed: ${message}`);
  process.exit(1);
};

const isTokenName = (value) => /^--ui-[a-zA-Z0-9-]+$/.test(value);
const normalizeValue = (value) => value.replace(/\s+/g, " ").trim();
const isSafeValue = (value) =>
  value.length > 0 &&
  value.length <= 1024 &&
  !/[<>{}\\]|;/.test(value) &&
  !value.toLowerCase().includes("url(");

const catalog = JSON.parse(readFileSync(catalogPath, "utf8"));

if (catalog.version !== 1) {
  fail(`unsupported catalog version: ${catalog.version}`);
}

const groupIds = new Set();
for (const group of catalog.groups ?? []) {
  if (!group.id || !group.labelKey) {
    fail("every token group needs an id and a labelKey");
  }
  if (groupIds.has(group.id)) {
    fail(`duplicate token group: ${group.id}`);
  }
  groupIds.add(group.id);
}

const catalogTokens = new Map();
for (const token of catalog.tokens ?? []) {
  if (!isTokenName(token.token)) {
    fail(`invalid token name: ${token.token}`);
  }
  if (catalogTokens.has(token.token)) {
    fail(`duplicate token: ${token.token}`);
  }
  if (!groupIds.has(token.group)) {
    fail(`token ${token.token} references unknown group ${token.group}`);
  }
  if (!["shared", "appearance"].includes(token.mode)) {
    fail(`token ${token.token} has an invalid mode: ${token.mode}`);
  }
  if (token.type && !["color", "value"].includes(token.type)) {
    fail(`token ${token.token} has an invalid type: ${token.type}`);
  }
  if (!token.label) {
    fail(`token ${token.token} needs a label`);
  }
  catalogTokens.set(token.token, token);
}

const themeFiles = readdirSync(themeDir)
  .filter((file) => /^uitheme-.+\.ya?ml$/.test(file))
  .sort();

if (!themeFiles.length) {
  fail(`no UITheme resources found in ${themeDir}`);
}

const themes = themeFiles.map((file) => {
  const source = readFileSync(path.join(themeDir, file), "utf8");
  const data = yaml.load(source);
  const name = data?.metadata?.name;

  if (data?.kind !== "UITheme") {
    fail(`${file} is not a UITheme resource`);
  }
  if (!name || !/^[a-z0-9]([-a-z0-9]*[a-z0-9])?$/.test(name)) {
    fail(`${file} has an invalid metadata.name`);
  }

  const tokens = data?.spec?.tokens ?? {};
  const normalized = { shared: {}, light: {}, dark: {} };

  for (const mode of ["shared", "light", "dark"]) {
    const group = tokens[mode] ?? {};
    if (typeof group !== "object" || Array.isArray(group)) {
      fail(`${file} has an invalid tokens.${mode} group`);
    }

    for (const [token, value] of Object.entries(group)) {
      if (!catalogTokens.has(token)) {
        fail(`${file} uses ${token}, which is missing from tokens.json`);
      }
      if (typeof value !== "string") {
        fail(`${file} has a non-string value for ${token}`);
      }
      const normalizedValue = normalizeValue(value);
      if (!isSafeValue(normalizedValue)) {
        fail(`${file} has an unsafe value for ${token}`);
      }
      normalized[mode][token] = normalizedValue;
    }
  }

  return {
    name,
    file,
    ...normalized,
  };
});

themes.sort((left, right) => {
  if (left.name === "default") {
    return -1;
  }
  if (right.name === "default") {
    return 1;
  }
  return left.name.localeCompare(right.name);
});

const defaultTheme = themes.find((theme) => theme.name === "default");
if (!defaultTheme) {
  fail("a UITheme named default is required");
}

for (const token of catalogTokens.values()) {
  if (token.structural) {
    continue;
  }
  if (token.mode === "shared" && !(token.token in defaultTheme.shared)) {
    fail(`default theme is missing shared token ${token.token}`);
  }
  if (
    token.mode === "appearance" &&
    !(token.token in defaultTheme.light) &&
    !(token.token in defaultTheme.dark)
  ) {
    fail(`default theme is missing appearance token ${token.token}`);
  }
}

const tokensCss = readFileSync(tokensCssPath, "utf8").replace(
  /\/\*[\s\S]*?\*\//g,
  ""
);
const declarations = new Set(
  [...tokensCss.matchAll(/(--ui-[a-z0-9-]+)\s*:/g)].map((match) => match[1])
);

for (const token of catalogTokens.values()) {
  if (!token.structural && declarations.has(token.token)) {
    fail(
      `${token.token} is declared in tokens.css; move theme values to the ` +
        "UITheme YAML and keep only structural tokens in tokens.css"
    );
  }
}

const block = (selector, tokens) => {
  const entries = Object.entries(tokens);
  if (!entries.length) {
    return [];
  }
  return [
    selector + " {",
    ...entries.map(([token, value]) => `  ${token}: ${value};`),
    "}",
    "",
  ];
};

const lines = [
  "/*",
  " * AUTO-GENERATED FILE. DO NOT EDIT.",
  " *",
  " * Source: application/src/main/resources/extensions/uitheme-*.yaml",
  " * Generate: pnpm -C ui/packages/design-tokens generate",
  " */",
  "",
  ...block(':root,\n[data-theme="light"]', {
    ...defaultTheme.shared,
    ...defaultTheme.light,
  }),
  ...block('[data-theme="dark"]', defaultTheme.dark),
];

for (const theme of themes) {
  if (theme.name === "default") {
    continue;
  }

  const preset = `[data-theme-preset="${theme.name}"]`;
  lines.push(
    ...block(preset, theme.shared),
    ...block(`${preset}[data-theme="light"]`, theme.light),
    ...block(`${preset}[data-theme="dark"]`, theme.dark)
  );
}

const header = (description) => [
  "/*",
  " * AUTO-GENERATED FILE. DO NOT EDIT.",
  " *",
  ` * ${description}`,
  " * Source: src/theme-map.mjs",
  " * Generate: pnpm -C ui/packages/design-tokens generate",
  " */",
  "",
];

const derivedCss = [
  ...header("Derived color tokens."),
  ':root,\n[data-theme="light"],\n[data-theme="dark"] {',
  ...derivedColors.map(({ token, value }) => `  ${token}: ${value};`),
  "}",
  "",
].join("\n");

const tailwindLines = [
  ...header("Tailwind CSS v4 theme mapping."),
  "@theme inline {",
  `  --default-ring-width: ${ringWidth};`,
  "",
];

for (const [name, value] of Object.entries(flattenColors(colors))) {
  tailwindLines.push(`  --color-${name}: ${value};`);
}

tailwindLines.push("");
for (const [name, value] of Object.entries(radiusScale)) {
  tailwindLines.push(`  --radius-${name}: ${value};`);
}

tailwindLines.push("");
for (const [name, value] of Object.entries(fontFamilies)) {
  tailwindLines.push(`  --font-${name}: ${value};`);
}

tailwindLines.push("");
for (const [name, value] of Object.entries(boxShadows)) {
  tailwindLines.push(`  --shadow-${name}: ${value};`);
}

tailwindLines.push("");
for (const [name, value] of Object.entries(sizeScale)) {
  tailwindLines.push(`  --spacing-${name}: ${value};`);
}

tailwindLines.push("");
for (const [name, [size, lineHeight]] of Object.entries(fontSizes)) {
  tailwindLines.push(`  --text-${name}: ${size};`);
  tailwindLines.push(`  --text-${name}--line-height: ${lineHeight};`);
}

tailwindLines.push("");
for (const [name, value] of Object.entries(extraThemeVars)) {
  tailwindLines.push(`  ${name}: ${value};`);
}

tailwindLines.push("}", "");

const outputs = [
  { path: outputPath, content: lines.join("\n").trimEnd() + "\n" },
  { path: derivedPath, content: derivedCss },
  { path: tailwindPath, content: tailwindLines.join("\n") },
  {
    path: tokenKeysPath,
    content: [
      "// AUTO-GENERATED FILE. DO NOT EDIT.",
      "//",
      "// Source: ui/packages/design-tokens/src/tokens.json",
      "// Generate: pnpm -C ui/packages/design-tokens generate",
      "",
      "export const UI_THEME_TOKEN_GROUP_LABEL_KEYS = [",
      ...catalog.groups.map(
        (group) => `  /* @x18n-key */ "${group.labelKey}",`
      ),
      "];",
      "",
      "export const UI_THEME_TOKEN_LABEL_KEYS = [",
      ...catalog.tokens.map(
        (token) =>
          `  /* @x18n-key */ "core.setting.ui_theme.token_names.${token.label}",`
      ),
      "];",
      "",
    ].join("\n"),
  },
];

if (checkOnly) {
  const stale = outputs.filter(({ path: file, content }) => {
    const current = existsSync(file) ? readFileSync(file, "utf8") : "";
    return current !== content;
  });

  if (stale.length) {
    console.error(
      "Design token files are out of date:\n" +
        stale
          .map(({ path: file }) => `  ${path.relative(repoRoot, file)}`)
          .join("\n") +
        "\nRun `pnpm -C ui/packages/design-tokens generate` and commit the result."
    );
    process.exit(1);
  }

  console.log(
    `Design token files are in sync: ${themes.length} themes, ${catalogTokens.size} tokens.`
  );
} else {
  for (const { path: file, content } of outputs) {
    writeFileSync(file, content);
    console.log(
      `Generated ${path.relative(repoRoot, file)}: ` +
        `${themes.length} themes, ${catalogTokens.size} tokens.`
    );
  }
}
