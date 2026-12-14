# 插件样式与 CSS 层（Cascade Layers）

Halo 2.28 起，Console 与用户中心的 `<head>` 第一个样式块会声明固定的层序：

```css
@layer properties, theme, base, halo-plugins, components, utilities;
```

插件样式由 Halo 插入到这条声明之后、宿主样式之前。层序决定优先级：跨层比较时选择器特异性无效，只有 `!important` 能反转结果。

因此插件样式要落在 `halo-plugins.<pluginId>` 这一层（可以是它的子层）。`<pluginId>` 用 `plugin.yaml` 里的 `metadata.name`，例如 `halo-plugins.plugin-hello-world`。

## 四条硬规则

1. **只用 `halo-plugins` 这个层名（含子层）。** 自创的顶层层名会被追加到层序末尾，排在 `utilities` 之后，等于绕过隔离。
2. **不要输出 `:root`、`html`、`body`、`*` 选择器，也不要定义宿主的主题变量**（`--ui-*`、`--spacing`、`--font-*`、`--default-*`、`--color-*`、`--text-*`、`--radius-*`、`--shadow-*`）。
3. **未分层的规则优先级高于所有层。** 插件自己写的 CSS 必须显式包进 `halo-plugins.<pluginId>`。
4. **全局 at-rule 的名称带插件前缀。** `@property --<pluginId>-*`、`@keyframes <pluginId>-*`、`@font-face` 的 family 名都要加前缀；`--ui-*` 只读。这些 at-rule 不受层保护，插件和宿主同时注册同名项时会互相覆盖（Tailwind 会注册全局 `@property --tw-*`，UnoCSS 会注册 `@property --un-*`）。

与宿主同名的原子类（`hidden`、`text-sm`、`p-4` 等）永远由宿主赢，这是设计目标。插件确实需要覆盖宿主时再用 `!`（Tailwind）或 `!` 前缀（UnoCSS），并且只覆盖自己界面里的元素。

## Tailwind CSS v4

推荐配置：

```css
/* src/style.css */
@reference "tailwindcss";
@import "tailwindcss/utilities.css" layer(halo-plugins.<pluginId>.utilities);
@source "./**/*.{vue,ts,tsx}";
@import "@halo-dev/design-tokens/tailwind.css";

/* 可选：插件自己的设计变量。inline 会把值内联进 utilities，不输出 CSS 变量 */
@theme inline {
  --color-my-plugin-brand: #ff0000;
}
```

这样做的原因：

- `@reference` 只在编译期提供 Tailwind 的主题与 utilities 定义，不输出 CSS，所以不会输出默认主题变量，也不会输出 preflight。
- 生成的 utilities 自带 fallback（如 `var(--spacing, 0.25rem)`）：宿主定义了同名变量就跟随宿主，宿主没定义也能工作。
- 插件样式无论早于还是晚于宿主样式加载，都不会影响宿主。
- Tailwind CLI、`@tailwindcss/vite`、`@tailwindcss/postcss`（Rsbuild）三种链路均已验证可用。
- `@halo-dev/design-tokens/tailwind.css` 只提供映射：`bg-primary`、`text-foreground`、`rounded-base`、`h-control-md`、`dark:*` 等语义 utilities 引用 `var(--ui-*)`，产物里仍然没有 `:root` 块，也没有任何 `--ui-*` 定义。宿主自定义 `--spacing` 这类 Tailwind 变量时不会被插件覆盖。

不要这样写：

|                                写法                                |                                            实测后果                                             |
|------------------------------------------------------------------|---------------------------------------------------------------------------------------------|
| `@import "tailwindcss" layer(halo-plugins.<id>)`                 | 默认主题进入 `halo-plugins` 层，高于宿主 `theme`，宿主 `--default-font-family` 被覆盖，页面字体变成 `-apple-system…` |
| `@import "tailwindcss"`（默认）                                      | 产物落在宿主同名层。插件样式早于宿主加载时无害，一旦晚于宿主加载（运行时重插、懒加载）就覆盖宿主主题变量，实测字体被改                                 |
| `@import "tailwindcss/theme.css" layer(halo-plugins.<id>.theme)` | 同上，主题变量进入插件层并覆盖宿主                                                                           |
| 不加 `@reference` 的 `@theme { … }`                                 | 变量定义输出在层外（未分层），优先级最高                                                                        |

插件需要运行时可覆盖的主题变量时，变量名带插件前缀并手写定义：

```css
@layer halo-plugins.<pluginId>.theme {
  :root, :host {
    --my-plugin-brand: #ff0000;
  }
}
```

`@theme` 写在 `@layer` 块内部时，Tailwind 不会输出变量定义（已实测），不要那样写。

## UnoCSS

```ts
// uno.config.ts
import { defineConfig, presetWind4 } from "unocss";

export default defineConfig({
  presets: [presetWind4({ preflights: { reset: false } })],
  outputToCssLayers: {
    cssLayerName: (layer) => `halo-plugins.<pluginId>.${layer}`,
  },
});
```

要点：

- **必须开启 `outputToCssLayers`，并把所有层名映射到 `halo-plugins.<pluginId>.*`。** 默认产物未分层，实测插件的 `.hidden` 会直接盖掉宿主的 `hidden lg:flex`。
- **关闭 reset（`preflights: { reset: false }`）。** 开启 preflights 会把 `--font-sans`、`--default-font-family`、`--spacing` 写进 `halo-plugins.<pluginId>.theme`，高于宿主 `theme`，实测宿主字体被改。
- **UnoCSS 的主题变量名与宿主 Tailwind v4 不一致。** UnoCSS 用 `--text-sm-fontSize`、`--text-sm-lineHeight`，宿主是 `--text-sm`、`--text-sm--line-height`。宿主没有 UnoCSS 的变量名，依赖主题的 utilities 会静默失效：实测 `text-3xl` 保持 16px，而不是 30px。

  解决办法有两条。

  **A. 用官方 preset（省事）**

  ```ts
  import { defineConfig, presetWind4 } from "unocss";
  import presetHaloDesignTokens from "@halo-dev/design-tokens/unocss";

  export default defineConfig({
    outputToCssLayers: {
      cssLayerName: (layer) =>
        layer === "default" ? "halo-plugins" : `halo-plugins.${layer}`,
    },
    presets: [
      presetWind4({
        dark: { dark: '[data-theme="dark"]' },
        preflights: { reset: false },
      }),
      presetHaloDesignTokens({ preset: "wind4" }),
    ],
  });
  ```

  preset 自带 preflight，会把 UnoCSS 需要的变量（`--text-sm-fontSize` 等）定义出来，`text-3xl` 实测 30px 正常生效。代价是它同时把 `--spacing`、`--radius-*`、`--font-*` 这些宿主同名变量写进 `halo-plugins.<pluginId>.theme`，宿主自定义这些变量时会被插件覆盖：实测宿主 `--spacing: 0.5rem` 时，宿主 `p-4` 从 32px 变成 16px。

  **B. 手写映射（零覆盖）**

  只定义 UnoCSS 专用名并指向宿主变量，不碰宿主同名变量：

  ```css
  @layer halo-plugins.<pluginId>.theme {
    :root, :host {
      --text-3xl-fontSize: var(--text-3xl, 1.875rem);
      --text-3xl-lineHeight: var(--text-3xl--line-height, calc(2.25 / 1.875));
    }
  }
  ```

  实测宿主自定义 `--spacing` 时不受影响，代价是要自己维护用到的变量清单。

## 插件自己写的 CSS

```css
@layer halo-plugins.<pluginId> {
  .my-plugin-card {
    /* … */
  }
}
```

Vue SFC 的 `<style scoped>` 规则默认未分层，同样要包层（scoped 属性选择器不影响层序）。在 `<style>` 里用 `@apply` 时，需要先写 `@reference "tailwindcss";`。

## `@import` 的坑

`@import` 必须出现在样式表最前面（`@charset` 与 `@layer` 语句之后）。写在层块内部的 `@import` 会被浏览器整份忽略。产物里如果还有 `@import`，要提到最前面并写成 `@import url("…") layer(halo-plugins.<pluginId>);`。

## 构建后自检

对产物（例如 `dist/style.css`）确认：

- 所有 `@layer` 名字都以 `halo-plugins` 开头。
- 层外没有规则块（`@property`、`@keyframes`、`@font-face` 除外）。
- 没有 `:root`、`html`、`body`、`*` 选择器。
- 没有定义 `--ui-*`、`--spacing`、`--font-*`、`--default-*`、`--color-*`、`--text-*`、`--radius-*`、`--shadow-*`。
- `@property`、`@keyframes`、`@font-face` 的名称都带插件前缀，没有 `--tw-*`、`--un-*` 这类与宿主共用的全局名称。
- `@import`（如果有）在最前面并且带 `layer()`。

```bash
rg -n '@layer' dist/style.css
rg -n ':root|^html|^body|^\*' dist/style.css
rg -n '@property|@keyframes|@font-face' dist/style.css
```

## 实测数据

环境：Halo 2.28 真实构建产物 CSS + Chromium，1280px 视口，插件样式分别放在宿主样式之前与之后。

|                         插件配置                          | 宿主 `hidden lg:flex` | 插件 `p-7` |           宿主 body 字体           |
|-------------------------------------------------------|---------------------|----------|--------------------------------|
| 无插件（基线）                                               | `flex`              | `0px`    | `ui-sans-serif, system-ui…`    |
| Tailwind `@reference` + utilities 层（推荐）               | `flex`              | `28px`   | 不变                             |
| Tailwind `@import "tailwindcss"`（默认，插件在前）             | `flex`              | `28px`   | 不变                             |
| Tailwind `@import "tailwindcss"`（默认，插件在后）             | `flex`              | `28px`   | 被改成 `-apple-system…`           |
| Tailwind `@import "tailwindcss" layer(halo-plugins…)` | `flex`              | `28px`   | 被改成 `-apple-system…`           |
| UnoCSS 默认（未分层）                                        | `none`              | `28px`   | 不变                             |
| UnoCSS `outputToCssLayers` → `halo-plugins.<id>.*`    | `flex`              | `28px`   | 不变                             |
| UnoCSS 同上 + 开启 preflights                             | `flex`              | `28px`   | 宿主 `--default-font-family` 被覆盖 |

窄视口（390px）下宿主行为与基线一致，插件不改变宿主的隐藏逻辑：

|                  插件配置                   | 宿主 `hidden` | 宿主 `hidden lg:flex` | 宿主 `hidden sm:block!` | 插件 `p-7` |
|-----------------------------------------|-------------|---------------------|-----------------------|----------|
| 无插件（基线）                                 | `none`      | `none`              | `none`                | `0px`    |
| Tailwind `@reference` + utilities 层（推荐） | `none`      | `none`              | `none`                | `28px`   |
| UnoCSS 默认（未分层）                          | `none`      | `none`              | `none`                | `28px`   |

## 存量插件

未适配（样式未分层）的插件仍会覆盖宿主的普通规则，这是已知并接受的行为，升级时按本文档改一次即可。宿主带 `!` 的响应式写法（如 `hidden sm:block!`）不受未分层插件影响。
