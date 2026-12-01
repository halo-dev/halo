# 设计 Token

Halo UI 的设计变量由 `@halo-dev/design-tokens` 提供，Console、User Center、编辑器以及插件共享同一套语义 token。组件不直接使用颜色字面量，界面风格通过覆盖 CSS 变量即可调整。

## 分层

设计变量按职责分为三层，组件只消费第二层和第三层：

| 层级 | 示例 | 使用方 |
| --- | --- | --- |
| 基础变量 | `--ui-color-primary`、`--ui-radius`、`--ui-font-sans` | 主题定义 |
| 语义能力 | `bg-surface`、`text-foreground`、`border-border`、`bg-primary` | 组件与页面 |
| 组件状态 | `--v-card-border-color`、`--status-dot-color` | 组件内部 |

组件状态变量只能引用语义 token，主题不应覆盖组件内部变量。

## 颜色

公共前缀固定为 `--ui-*`，颜色统一使用 `--ui-color-*`。

### 表面与文字

| Tailwind | CSS 变量 | 用途 |
| --- | --- | --- |
| `bg-background` | `--ui-color-background` | 页面背景 |
| `bg-surface` | `--ui-color-surface` | 卡片、弹层、输入框表面 |
| `bg-surface-subtle` | `--ui-color-surface-subtle` | 次级表面、表头、悬停 |
| `bg-surface-muted` | `--ui-color-surface-muted` | 选中态、分段控件轨道 |
| `bg-overlay` | `--ui-color-overlay` | 模态遮罩 |
| `bg-inverse` | `--ui-color-inverse` | 反色表面 |
| `text-foreground` | `--ui-color-foreground` | 正文 |
| `text-foreground-secondary` | `--ui-color-foreground-secondary` | 次级文字 |
| `text-foreground-muted` | `--ui-color-foreground-muted` | 辅助文字 |
| `text-foreground-subtle` | `--ui-color-foreground-subtle` | 占位符、弱提示 |
| `text-foreground-inverse` | `--ui-color-foreground-inverse` | 反色表面上的文字 |

### 边界与焦点

| Tailwind | CSS 变量 | 用途 |
| --- | --- | --- |
| `border-border` | `--ui-color-border` | 装饰性分隔线 |
| `border-border-strong` | `--ui-color-border-strong` | 更强的装饰边界 |
| `border-input` | `--ui-color-input` | 输入框、按钮等可交互边界 |
| `ring-ring` | `--ui-color-ring` | 键盘焦点环 |

`border` 只负责视觉分隔，不承担组件识别。可交互控件的边界使用 `border-input`，与通用分隔线保持轻微区分；键盘焦点由 `ring-ring` 提供清晰反馈。

### 状态色

状态色包含 `primary`、`secondary`、`danger`、`success`、`warning`、`info`，每个状态色都具备以下能力：

| 后缀 | 用途 |
| --- | --- |
| 无后缀 | 实心填充 |
| `-foreground` | 实心填充上的文字与图标 |
| `-soft` | 浅色背景 |
| `-strong` | 浅色背景上的文字、链接和图标 |
| `-hover` / `-active` | 悬停与按下 |

示例：`bg-primary` 搭配 `text-primary-foreground`；`bg-primary-soft` 搭配 `text-primary-strong`。不要在白底上直接使用低对比度的 `text-primary`。

`--ui-color-primary-foreground` 等前景色在支持 `contrast-color()` 的浏览器中会根据填充色自动取黑或白；同时保留静态回退值，运行时只改状态色也能保持可读性。

### 旧调色板

`gray`、`green`、`red`、`orange`、`yellow`、`sky`、`blue`、`teal` 已映射到语义 token，历史页面中的这些工具类会跟随主题变化。新代码优先使用语义名称，不要继续扩散旧调色板。

## 圆角、字体与阴影

| Tailwind | CSS 变量 | 说明 |
| --- | --- | --- |
| `rounded-base` | `--ui-radius` | 基准圆角，控制整套界面密度 |
| `rounded-xs` 到 `rounded-3xl` | `--ui-radius-*` | 由基准圆角等比派生 |
| `font-sans` | `--ui-font-sans` | 无衬线字体 |
| `font-mono` | `--ui-font-mono` | 等宽字体 |
| `shadow-xs` 到 `shadow-2xl` | `--ui-shadow-*` | 阴影层级 |

## Tailwind CSS

在样式入口中先引入 Tailwind，再引入 token：

```css
@import "tailwindcss";
@import "@halo-dev/design-tokens/theme.css";
```

`theme.css` 中的 `@theme inline` 会把 `--ui-*` 映射为 Tailwind 工具类。工具类编译结果是 `var(--ui-*)`，因此运行时修改变量不需要重新构建。

## UnoCSS

插件使用 UnoCSS 时引入预设：

```ts
import { defineConfig, presetUno } from "unocss";
import presetHaloDesignTokens from "@halo-dev/design-tokens/unocss";

export default defineConfig({
  presets: [presetUno(), presetHaloDesignTokens()],
});
```

宿主已经注入变量，预设只负责生成与 Tailwind 同名的工具类，不重复声明变量。

## 运行时主题

主题只覆盖语义变量，并且把覆盖写在同时声明了 `data-theme` 的作用域上：

```css
:root {
  --ui-color-primary: #7c5cff;
  --ui-radius: 8px;
}

[data-theme="dark"] {
  --ui-color-primary: #a78bfa;
}
```

```ts
document.documentElement.dataset.theme = "dark";
```

Halo 2.28 默认只启用浅色模式。`data-theme="dark"` 已具备完整调色板，用于开发和后续版本接入；切换器不属于本版本验收范围。

嵌套主题作用域同样有效，例如 Storybook 调参台只在预览容器上设置 `data-theme`，不会影响宿主页面。

## 组件约定

- 组件样式只使用语义 token 或组件状态变量，不新增颜色字面量。
- 实心按钮、标签等填充组件必须显式配对 `*-foreground`。
- 浅色背景上的彩色文字使用 `*-strong`，不要使用低对比度的 `*-500` 级颜色。
- 可交互边界使用 `border-input`，焦点状态使用 `ring-ring`。
- 圆角统一使用 `rounded-base` / `rounded-*`，不要写死像素值。
- 组件内部变量以 `--v-*` 命名，只处理组件状态，不作为主题 API。
- 旧页面中的 `bg-white` 应迁移为 `bg-surface`；开关滑块、图片遮罩等刻意保持白色的控件除外。

## 调参台

在 `ui/packages/components` 下运行：

```bash
pnpm storybook
```

打开 `Design Tokens/Theme Playground`，可以实时调整明暗模式、状态色、中性色和圆角，并导出对应的 CSS 变量覆盖。

## 验证

```bash
pnpm -C ui --filter @halo-dev/design-tokens build
pnpm -C ui --filter @halo-dev/components build
pnpm -C ui typecheck
pnpm -C ui test:unit
```

涉及界面改动时，还需要在真实浏览器中检查浅色、暗色变量切换以及主色和圆角变化。
