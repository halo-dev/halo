# @halo-dev/design-tokens

Halo UI 的运行时设计变量与主题接入。完整规范见 [设计 Token](../../docs/design-tokens/README.md)。

## Tailwind CSS

```css
@import "tailwindcss";
@import "@halo-dev/design-tokens/theme.css";
```

导入后可以使用 `bg-surface`、`text-foreground`、`border-border`、`bg-primary`、`rounded-base` 等工具类。Halo 宿主已经全局注入变量，插件只需要在自己的构建入口引入这份映射。

`theme.css` 同时提供 `dark:` 变体，作用域为 `[data-theme="dark"]` 及其子树：

```html
<html data-theme="dark">
  ...
</html>
```

## UnoCSS

```ts
import presetHaloDesignTokens from "@halo-dev/design-tokens/unocss";
import { defineConfig, presetUno } from "unocss";

export default defineConfig({
  presets: [presetUno(), presetHaloDesignTokens()],
});
```

`@halo-dev/design-tokens/unocss` 只负责生成工具类，不重复注入 Halo 宿主已有的变量。

## 运行时主题

```ts
document.documentElement.style.setProperty("--ui-color-primary", "#7c5cff");
document.documentElement.style.setProperty("--ui-radius", "8px");
document.documentElement.dataset.theme = "dark";
```

主题变量需要写在同时声明了 `data-theme` 的元素上，这样嵌套主题才能重新计算派生前景色和状态色。不要覆盖组件内部变量（如 `--v-card-*`），主题只修改语义 token。

## 导出

```json
{
  "./theme.css": "./src/theme.css",
  "./unocss": {
    "types": "./src/unocss.d.mts",
    "import": "./src/unocss.mjs"
  }
}
```

`src/theme.css` 是唯一的变量来源，Tailwind 映射和 UnoCSS 预设都从同一套 `--ui-*` 变量派生。
