import fs from "node:fs";
import path, { resolve } from "node:path";
import { fileURLToPath } from "node:url";
import VueI18n from "@intlify/unplugin-vue-i18n/vite";
import tailwindcss from "@tailwindcss/vite";
import Vue from "@vitejs/plugin-vue";
import VueJsx from "@vitejs/plugin-vue-jsx";
import Gzip from "rollup-plugin-gzip";
import Icons from "unplugin-icons/vite";
import { defineConfig } from "vite-plus";
import { configDefaults } from "vite-plus";
import { setupLibraryExternal } from "./src/vite/library-external.ts";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const isDevBuild = (command: string, mode: string) =>
  command === "build" && mode === "development";

export default defineConfig(({ command, mode }) => ({
  run: {
    tasks: {
      "app:build": {
        command: "vp build",
        dependsOn: ["build:packages"],
      },
      "app:build:dev": {
        command: "vp build --mode development",
        dependsOn: ["build:packages"],
        cache: false,
      },
      "app:test:unit": {
        command:
          "vp test --run && vp run --parallel --filter @halo-dev/* test:unit",
        dependsOn: ["build:packages"],
        cache: false,
      },
      "app:test:unit:watch": {
        command: "vp test --watch",
        dependsOn: ["build:packages"],
        cache: false,
      },
      "app:test:unit:ui": {
        command: "vp test --watch --ui",
        dependsOn: ["build:packages"],
        cache: false,
      },
      "app:typecheck": {
        command:
          "vue-tsc --noEmit -p tsconfig.app.json --composite false && vp run --parallel --filter @halo-dev/* typecheck",
        dependsOn: ["build:packages"],
        cache: false,
      },
      "app:lint": {
        command:
          "eslint . --max-warnings=0 -f html -o build/lint-result/index.html",
        dependsOn: ["build:packages"],
        cache: false,
      },
    },
  },
  plugins: [
    tailwindcss(),
    Vue(),
    VueJsx(),
    Gzip(),
    Icons({
      compiler: "vue3",
      customCollections: {
        core: {
          logo: () => fs.readFileSync("./src/assets/logo.svg", "utf-8"),
        },
      },
    }),
    VueI18n({
      include: [path.resolve(__dirname, "./src/locales/*.json")],
    }),
    setupLibraryExternal(mode),
  ],
  resolve: {
    alias: {
      "@": path.resolve(__dirname, "src"),
      "@console": path.resolve(__dirname, "console-src"),
      "@uc": path.resolve(__dirname, "uc-src"),
    },
  },
  build: {
    outDir: path.resolve(
      __dirname,
      isDevBuild(command, mode) ? "build/dist-dev/ui" : "build/dist/ui"
    ),
    emptyOutDir: true,
    assetsDir: "ui-assets",
    sourcemap: isDevBuild(command, mode),
    minify: isDevBuild(command, mode) ? false : true,
    rolldownOptions: {
      input: {
        console: resolve(import.meta.dirname, "console.html"),
        uc: resolve(import.meta.dirname, "uc.html"),
      },
      output: {
        codeSplitting: {
          groups: [
            {
              name: "vendor",
              test: /node_modules/,
              entriesAware: true,
              entriesAwareMergeThreshold: 28000, // bytes
            },
          ],
        },
      },
    },
  },
  test: {
    // Vitest v4 compatibility: preserve mock call history.
    // Remove after tests no longer rely on calls from setup or earlier tests.
    // https://viteplus.dev/guide/vitest-v5#remove-unneeded-compatibility-settings
    // https://vitest.dev/guide/migration/#clearmocks-is-enabled-by-default
    clearMocks: false,
    environment: "jsdom",
    include: ["**/*.spec.ts"],
    root: fileURLToPath(new URL("./", import.meta.url)),
    exclude: [...configDefaults.exclude, "./packages/**/*.ts"],
    reporters: [["html", { outputDir: "build/test-result" }]],
  },
  fmt: {
    sortTailwindcss: {},
    sortImports: {
      newlinesBetween: false,
    },
    trailingComma: "es5",
    printWidth: 80,
    sortPackageJson: true,
    tabWidth: 2,
    useTabs: false,
    insertFinalNewline: true,
    ignorePatterns: [
      "packages/api-client/src",
      "packages/design-tokens/src/derived/generated.css",
      "packages/design-tokens/src/tailwind/generated.css",
      "packages/design-tokens/src/themes/generated.css",
      "docs",
      "**/dist/**",
      "build/**",
      "storybook-static",
      ".idea",
    ],
    overrides: [
      {
        files: ["**/*.html"],
        options: {
          printWidth: 120,
        },
      },
    ],
  },
}));
