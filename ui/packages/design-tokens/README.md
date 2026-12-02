# @halo-dev/design-tokens

Halo UI 的运行时设计变量与主题接入。完整规范见 [设计 Token](../../docs/design-tokens/README.md)。

## Tailwind CSS

宿主同时引入变量、映射和基础层：

```css
@import "tailwindcss";
@import "@halo-dev/design-tokens/tokens.css";
@import "@halo-dev/design-tokens/tailwind.css";
@import "@halo-dev/design-tokens/base.css";
```

插件只需要引入映射，变量由 Halo 宿主在运行时注入：

```css
@import "tailwindcss";
@import "@halo-dev/design-tokens/tailwind.css";
```

导入后可以使用 `bg-surface`、`text-foreground`、`border-border`、`bg-primary`、`rounded-base` 等工具类。

`tailwind.css` 提供 `dark:` 变体，作用域为 `[data-theme="dark"]` 及其子树：

```html
<html data-theme="dark">
  ...
</html>
```

## UnoCSS

```ts
import presetHaloDesignTokens from "@halo-dev/design-tokens/unocss";
import { defineConfig, presetWind3 } from "unocss";

export default defineConfig({
  presets: [presetWind3(), presetHaloDesignTokens()],
});
```

`@halo-dev/design-tokens/unocss` 只负责生成工具类，不重复注入 Halo 宿主已有的变量。预设当前适配 `presetWind3`；`presetWind4` 调整了主题键名，需要单独的映射。

## 运行时主题

```ts
document.documentElement.style.setProperty(
  "--ui-color-primary",
  "oklch(0.55 0.15 285)"
);
document.documentElement.style.setProperty(
  "--ui-color-primary-foreground",
  "oklch(0.99 0 0)"
);
document.documentElement.style.setProperty("--ui-radius", "8px");
document.documentElement.dataset.theme = "dark";
```

基础色盘以 OKLCH 编写；覆盖时也可以继续使用 hex、rgb 或其他 CSS 颜色，变量不限制格式。覆盖状态色时请同时设置对应的 `-foreground`，否则实心按钮和标签可能沿用不匹配的默认前景色。

工具类会在使用处用 `color-mix(in oklab, ...)` 重新计算派生色，因此覆盖可以写在任意容器上。手写 CSS 直接读取 `--ui-color-primary-soft` 时仍受根作用域预计算值限制。不要覆盖组件内部变量（如 `--v-card-*`），主题只修改语义 token。

## 导出

```json
{
  "./tokens.css": "./src/tokens.css",
  "./tailwind.css": "./src/tailwind.css",
  "./base.css": "./src/base.css",
  "./unocss": {
    "types": "./src/unocss.d.mts",
    "import": "./src/unocss.mjs"
  }
}
```

`src/tokens.css` 是唯一的变量来源，`src/tailwind.css` 和 `src/unocss.mjs` 是两套编译器映射。两者的颜色、尺寸和字号键值由 `src/check-sync.mjs` 在 build 时校验，避免出现漂移。
