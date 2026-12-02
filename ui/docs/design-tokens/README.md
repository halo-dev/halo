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
| `bg-surface-elevated` | `--ui-color-surface-elevated` | Modal、Dialog、Drawer、Popover 等浮层表面 |
| `bg-overlay` | `--ui-color-overlay` | 模态遮罩 |
| `bg-scrim` / `bg-scrim-strong` | `--ui-color-scrim` / `--ui-color-scrim-strong` | 图片、视频上的暗色遮罩 |
| `bg-inverse` | `--ui-color-inverse` | 反色表面 |
| `text-foreground` | `--ui-color-foreground` | 正文 |
| `text-foreground-secondary` | `--ui-color-foreground-secondary` | 次级文字 |
| `text-foreground-muted` | `--ui-color-foreground-muted` | 辅助文字 |
| `text-foreground-subtle` | `--ui-color-foreground-subtle` | 图标、装饰和禁用态，不用于正文或占位符 |
| `text-foreground-inverse` | `--ui-color-foreground-inverse` | 反色表面上的文字 |

占位符使用 `text-foreground-muted`，不要用 `text-foreground-subtle` 承担需要阅读的文字。

### 中性色

中性色由 `--ui-neutral-hue` 和 `--ui-neutral-chroma` 统一派生。默认是一套冷中性色（色相 `264`，彩度倍率 `1`），background、surface、foreground、border、input、inverse 和语义 `neutral` 都从这两个变量计算，因此覆盖它们就能整体调整界面的冷暖倾向：

```css
[data-theme="dark"] {
  --ui-neutral-hue: 250;
  --ui-neutral-chroma: 0.8;
}
```

纯白、纯黑、`surface` / `surface-elevated` 的白色表面、遮罩和代码块颜色不参与中性色派生。当前 2.28 只提供这一套默认值；`slate`、`gray`、`zinc`、`stone` 等多套预设留到主题切换功能一起实现。

### 边界与焦点

| Tailwind | CSS 变量 | 用途 |
| --- | --- | --- |
| `border-border` | `--ui-color-border` | 装饰性分隔线 |
| `border-border-strong` | `--ui-color-border-strong` | 更强的装饰边界 |
| `border-input` | `--ui-color-input` | 输入框、按钮等可交互边界 |
| `ring-ring` | `--ui-color-ring` | 键盘焦点环 |

`border` 只负责视觉分隔，不承担组件识别。可交互控件的边界使用 `border-input`，与通用分隔线保持轻微区分；键盘焦点由 `ring-ring` 提供清晰反馈。`--ui-color-ring` 直接跟随 `--ui-color-primary`，所以更换主色后所有焦点环会一起变化；需要更高对比度的主题可以单独覆盖它。

### 状态色

状态色包含 `primary`、`neutral`、`danger`、`success`、`warning`、`info`，每个状态色都具备以下能力：

| 后缀 | 用途 |
| --- | --- |
| 无后缀 | 实心填充 |
| `-foreground` | 实心填充上的文字与图标 |
| `-soft` | 半透明浅色背景，可以叠在任意表面上 |
| `-strong` | 浅色背景上的文字、链接和图标 |
| `-hover` / `-active` | 悬停与按下 |

示例：`bg-primary` 搭配 `text-primary-foreground`；`bg-primary-soft` 搭配 `text-primary-strong`。浅色主题的 `primary` 使用 Halo 绿 `oklch(0.7603 0.1288 167.1)`（约 `#4ccba0`）配白色前景，深色主题使用亮薄荷绿配深色前景。浅色品牌配对是设计指定值，白色前景的对比度低于 AA；需要 AA 的主题应覆盖为更深的 `primary`。

`secondary` 不再作为第二品牌色。`VButton` 的 `secondary` 是旧版深色主操作，现在映射到 `primary`；`VTag` 的 `secondary` 仍映射到 `neutral`。两者都只作为 2.28 的兼容别名保留，计划在 2.31 移除；新代码使用 `primary` 或 `neutral`。

`--ui-color-primary-foreground` 等前景色使用显式值，不依赖 `contrast-color()`。这样同一主题在不同浏览器中的表现一致，也可以为主题保留精调后的前景色。

主题覆盖状态色时必须成对提供前景色。调参台会在修改底色时自动计算一个前景，默认 Halo 预设固定使用白色前景；自动计算只用于临时调色。导出的 CSS 会同时包含 `-foreground`。

### 色彩格式

基础色盘在 `tokens.css` 中以 OKLCH 编写，例如浅色主题的 `primary` 是 `oklch(0.7603 0.1288 167.1)`。OKLCH 的 L/C/H 更适合做主题微调，也让明暗模式可以保持相同的色相和彩度。

主题覆盖仍可使用 hex、rgb 或其他 CSS 颜色，变量本身不限制格式。派生色统一使用 `color-mix(in oklab, ...)`，不要改成 `oklch` 混合；OKLab 的直角坐标插值更稳定。overlay 和 scrim 使用 OKLCH 加透明度；阴影仍使用 sRGB 合成值，因为它们不是色盘的一部分。

### 旧调色板

`gray`、`green`、`red`、`orange`、`yellow`、`sky`、`blue`、`teal` 已映射到语义 token，历史页面中的这些工具类会跟随主题变化。它们只作为 2.28 的兼容层保留，新代码必须使用语义名称，后续版本会移除。

兼容层保留了相邻色阶的差异（例如 `gray-600` 与 `gray-700`、`red-500` 与 `red-600`），因此历史页面里的 hover 状态不会退化成无变化。

## 圆角、字体与阴影

| Tailwind | CSS 变量 | 说明 |
| --- | --- | --- |
| `rounded-base` | `--ui-radius` | 基准圆角，控制整套界面密度 |
| `rounded-xs` 到 `rounded-3xl` | `--ui-radius-*` | 由基准圆角等比派生 |
| `font-sans` | `--ui-font-sans` | 无衬线字体 |
| `font-mono` | `--ui-font-mono` | 等宽字体 |
| `shadow-xs` 到 `shadow-2xl` | `--ui-shadow-*` | 阴影层级 |
| `shadow-up` | `--ui-shadow-up` | 底部吸附栏等向上投射的阴影 |

## 尺寸与间距

控件尺寸采用与 Nuxt UI 一致的五档阶梯，默认使用 `md`。按钮、输入框、选择器在同一档位下保持相同高度，避免并排时出现 2–4px 的错位。

| 档位 | 控件高度 | 水平内边距 | 内容间距 | 字号 / 行高 | 图标 |
| --- | --- | --- | --- | --- | --- |
| `xs` | `24px` | `8px` | `4px` | `12px / 16px` | `16px` |
| `sm` | `28px` | `10px` | `6px` | `12px / 16px` | `16px` |
| `md` | `32px` | `10px` | `6px` | `14px / 20px` | `20px` |
| `lg` | `36px` | `12px` | `8px` | `14px / 20px` | `20px` |
| `xl` | `40px` | `12px` | `8px` | `16px / 24px` | `24px` |

对应变量：

| 变量组 | 示例 |
| --- | --- |
| 高度 | `--ui-control-height-xs` 到 `--ui-control-height-xl` |
| 水平内边距 | `--ui-control-padding-x-xs` 到 `--ui-control-padding-x-xl` |
| 内容间距 | `--ui-control-gap-xs` 到 `--ui-control-gap-xl` |
| 字号 | `--ui-control-font-size-xs` 到 `--ui-control-font-size-xl` |
| 行高 | `--ui-control-line-height-xs` 到 `--ui-control-line-height-xl` |
| 图标 | `--ui-control-icon-size-xs` 到 `--ui-control-icon-size-xl` |

标签使用更紧凑的独立阶梯，默认 `md`：

| 档位 | 标签高度 | 水平内边距 | 字号 / 行高 |
| --- | --- | --- | --- |
| `xs` | `16px` | `4px` | `8px / 12px` |
| `sm` | `20px` | `6px` | `10px / 12px` |
| `md` | `24px` | `8px` | `12px / 16px` |
| `lg` | `28px` | `8px` | `14px / 20px` |
| `xl` | `32px` | `10px` | `16px / 24px` |

标签变量使用 `--ui-tag-height-*`、`--ui-tag-padding-x-*`、`--ui-tag-gap-*`、`--ui-tag-font-size-*`、`--ui-tag-line-height-*` 和 `--ui-tag-icon-size-*`。

页面布局间距继续使用 Tailwind 默认的 4px 阶梯（`1 = 4px`、`2 = 8px`、`3 = 12px`、`4 = 16px`、`6 = 24px`、`8 = 32px`）。组件内部不要再写死 `h-9`、`px-3` 这类与控件尺寸相关的值，统一引用上面的变量。插件里可以直接使用 CSS 变量，也可以在 Tailwind 中写成任意值：

```html
<button
  class="h-control-md px-control-x-md text-control-md"
>
  保存
</button>
```

`tailwind.css` 和 UnoCSS 预设都暴露了同名的尺寸工具类：控件使用 `h-control-{size}`、`px-control-x-{size}`、`text-control-{size}`，标签使用 `h-tag-{size}`、`px-tag-x-{size}`、`text-tag-{size}`。字号工具类同时带上对应的行高，插件不需要再单独写 `leading-*`。

需要整体调整界面密度时，覆盖对应档位的变量即可；如果只改高度，应同时检查字号和行高是否仍然协调。

## Tailwind CSS

在样式入口中先引入 Tailwind，再引入 token：

```css
@import "tailwindcss";
@import "@halo-dev/design-tokens/tokens.css";
@import "@halo-dev/design-tokens/tailwind.css";
@import "@halo-dev/design-tokens/base.css";
```

`tokens.css` 只声明变量，由宿主引入；`tailwind.css` 提供 Tailwind 映射和 `dark:` 变体；`base.css` 提供共享的 base layer 和基础动画。插件只引入 `tailwind.css`，变量由宿主注入；独立运行的环境需要同时引入 `tokens.css` 和 `base.css`。

`@theme inline` 会把状态色按使用处展开为 `color-mix(...)`，因此运行时覆盖 `--ui-color-primary` 后，`bg-primary-soft`、`text-primary-strong` 也会一起变化，不需要重新构建。

## UnoCSS

插件使用 UnoCSS 时引入预设：

```ts
import { defineConfig, presetWind3 } from "unocss";
import presetHaloDesignTokens from "@halo-dev/design-tokens/unocss";

export default defineConfig({
  presets: [presetWind3(), presetHaloDesignTokens()],
});
```

宿主已经注入变量，预设只负责生成与 Tailwind 同名的工具类，不重复声明变量。预设当前适配 `presetWind3`；`presetWind4` 调整了主题键名，需要单独的映射。

## 运行时主题

主题只覆盖语义变量。工具类会在使用处重新计算派生色，因此覆盖可以写在任意容器上：

```css
.theme-violet {
  --ui-color-primary: #7c5cff;
  --ui-radius: 8px;
}
```

```ts
document.documentElement.dataset.theme = "dark";
```

手写 CSS 如果直接读取 `--ui-color-primary-soft` 这类派生变量，仍会受到根作用域预计算值的限制；组件优先使用 Tailwind 工具类，确需手写时直接使用 `color-mix(...)`。

Halo 2.28 默认只启用浅色模式。`data-theme="dark"` 已具备完整调色板，用于开发和后续版本接入；切换器不属于本版本验收范围。

嵌套主题作用域同样有效，例如 Storybook 调参台只在预览容器上设置 `data-theme`，不会影响宿主页面。

## 组件约定

- 组件样式只使用语义 token 或组件状态变量，不新增颜色字面量。
- 实心按钮、标签等填充组件必须显式配对 `*-foreground`。
- 浅色背景上的彩色文字使用 `*-strong`，不要使用低对比度的 `*-500` 级颜色。
- 可交互边界使用 `border-input`，键盘焦点使用 `ring-ring` 和 `ring-offset-surface`；`ring-ring` 默认等于 `primary`，主题可以覆盖 `--ui-color-ring` 做高对比度适配。
- 圆角统一使用 `rounded-base` / `rounded-*`，不要写死像素值。
- 控件尺寸统一使用 `xs` / `sm` / `md` / `lg` / `xl` 五档，并引用 `--ui-control-*` 变量；标签引用 `--ui-tag-*` 变量。
- 组件内部变量以 `--v-*` 命名，只处理组件状态，不作为主题 API。
- 旧页面中的 `bg-white` 应迁移为 `bg-surface`；开关滑块等刻意保持白色的控件除外，图片和视频遮罩使用 `bg-scrim`。
- 标签底色来自用户内容，前景色由 `utils/color.ts` 的 WCAG 对比度工具计算（支持 hex 与不透明 `oklch()`），属于颜色字面量的显式例外。
- 用户内容颜色或取色器预设确实需要字面量时，在对应行尾添加 `design-token-allow` 注释；扫描会拒绝 hex、rgb 和 oklch 字面量。取色器和编辑器颜色扩展等用户内容色板文件在脚本中按文件豁免，其他文件必须逐行标注。

## Props 迁移

2.28 开始统一使用 `color` 表达语义颜色，同时保留旧的 props 一个迁移周期。新旧写法同时存在时，新 prop 优先。计划在 2.31 移除旧 props。

| 组件 | 新写法 | 兼容写法 | 说明 |
| --- | --- | --- | --- |
| `VButton` | `color`、`variant` | `type`、`circle`、`ghost` | `color` 取 `primary`、`neutral`、`success`、`warning`、`info`、`danger`；`variant` 取 `solid`、`outline`、`soft`、`ghost` |
| `VTag` | `color`、`customColor`、`variant` | `theme`、`color` 传 CSS 颜色 | `color` 取与 Button 相同的六个语义色；`variant` 取 `solid`、`outline`、`soft` |
| `VAlert` | `color` | `type` | `color` 取与 Button 相同的六个语义色；旧 `default` 映射为 `neutral`，旧 `error` 映射为 `danger` |

新代码不要继续使用兼容 props。旧代码不需要立即改动，升级到 2.31 之前会持续可用。开发模式下使用旧 props 或旧的 `default` / `secondary` / `error` 颜色值会在控制台收到一次警告，生产构建不会输出。

`VButton` 和 `VTag` 的 `variant` 不传时按颜色决定：`neutral` 使用 `outline`，其他颜色使用 `solid`。这样 `<VButton>` 仍然保持描边样式，而 `<VButton color="primary">` 是实心按钮。旧 `type` / `theme` / `color="default"` / `color="secondary"` 的映射如下：

| 旧写法 | 新写法 |
| --- | --- |
| `VButton type="default"` 或 `color="default"` | `color="neutral"`（默认 `outline`） |
| `VButton type="secondary"` 或 `color="secondary"` | `color="primary"` |
| `VButton type="primary"` / `type="danger"` | `color="primary"` / `color="danger"` |
| `VTag theme="default"` 或 `theme="secondary"` | `color="neutral"` / `color="neutral" variant="solid"` |
| `VAlert type="default"` | `color="neutral"` |
| `VAlert type="error"` | `color="danger"` |

## 调参台

在 `ui/packages/components` 下运行：

```bash
pnpm storybook
```

打开 `Design Tokens/Theme Playground`，可以实时调整明暗模式、状态色、状态色前景、中性色和圆角，并导出成对的 CSS 变量覆盖。

## 验证

```bash
pnpm -C ui --filter @halo-dev/design-tokens build
pnpm -C ui --filter @halo-dev/components build
pnpm -C ui typecheck
pnpm -C ui test:unit
```

`@halo-dev/design-tokens` 的 build 会校验 `tailwind.css` 与 UnoCSS 预设的颜色、尺寸和字号键值完全一致。

涉及界面改动时，还需要在真实浏览器中检查浅色、暗色变量切换以及主色和圆角变化。
