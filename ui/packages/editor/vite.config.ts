import path from "node:path";
import { fileURLToPath, URL } from "node:url";
import VueI18nPlugin from "@intlify/unplugin-vue-i18n/vite";
import tailwindcss from "@tailwindcss/vite";
import Vue from "@vitejs/plugin-vue";
import dts from "unplugin-dts/vite";
import Icons from "unplugin-icons/vite";
import { defineConfig } from "vite-plus";

export default ({ mode }: { mode: string }) => {
  const isProduction = mode === "production";

  return defineConfig({
    plugins: [
      tailwindcss(),
      Vue(),
      Icons({
        compiler: "vue3",
      }),
      isProduction &&
        dts({
          processor: "vue",
          tsconfigPath: "./tsconfig.app.json",
          entryRoot: "./src",
          outDirs: "./dist",
          insertTypesEntry: true,
        }),
      VueI18nPlugin({
        include: [path.resolve(__dirname, "./src/locales/*.json")],
      }),
    ],
    css: {
      postcss: {
        plugins: [],
      },
    },
    define: {
      "process.env.NODE_ENV": '"production"',
    },
    resolve: {
      alias: {
        "@": fileURLToPath(new URL("./src", import.meta.url)),
      },
    },
    build: {
      outDir: path.resolve(__dirname, "dist"),
      lib: {
        entry: path.resolve(__dirname, "src/index.ts"),
        name: "RichTextEditor",
        formats: ["es", "iife"],
        fileName: (format) => `index.${format}.js`,
        cssFileName: "style",
      },
      minify: isProduction,
      rollupOptions: {
        external: [
          "vue",
          "@halo-dev/ui-shared",
          "@halo-dev/api-client",
          "@halo-dev/components",
        ],
        output: {
          globals: {
            vue: "Vue",
            "@halo-dev/ui-shared": "HaloUiShared",
            "@halo-dev/api-client": "HaloApiClient",
            "@halo-dev/components": "HaloComponents",
          },
          exports: "named",
        },
      },
      sourcemap: false,
    },
  });
};
