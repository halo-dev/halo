# Surface 交互状态复盘

> 范围：`@halo-dev/design-tokens` 的 surface 状态族，以及 Console、User Center、编辑器中的落地。
> 时间：2026-12。对应改动为当前工作区的未提交变更。
>
> 2.28 发布前最终调整：本文记录的 6 档静态状态色已收敛为 `surface-hover` / `surface-selected` / `surface-pressed` 三个 alpha 派生层（`--ui-color-mix` 的 8% / 10% / 12%）。下文保留为当时的决策记录，最终规范以 README 为准。

## 1. 结论

方向是对的，也基本符合行业通行做法。命名和迁移已经收口，色值默认仍复用静态 ramp；是否进一步拉开色阶是另一个独立决策，不影响现在的 API。

三句话概括：

- **该做的拆分做了**：hover、selected、pressed、静态填充已经从 `surface-subtle` / `surface-muted` / `border` 里拆出来，组件不再用结构 token 表达交互状态。
- **该收的口收了**：`hover:bg-surface-muted`、`active:bg-surface-hover` 这类机械替换残留已清零；选中态 hover 被覆盖、键盘高亮与选中态竞争、open 态缺失等具体问题已修。
- **还没到「独立色阶」**：11 个 surface 名字目前只对应 6 个实际颜色，`surface-selected` 是唯一新增的视觉层级。现阶段它是「语义入口 + 默认复用旧值」，不是一套已经调开的 ramp。

因为 2.28 尚未正式发布，这一轮已经直接采用最终命名：`surface-active` → `surface-pressed`，`surface-chip` → `surface-fill`，不再保留过渡 alias；色阶细调、按层派生可以留到后续版本。

## 2. 这次改了什么

### 2.1 Token 层

新增 7 个 surface 状态 token，light / dark 成对提供，并同步到 Tailwind、UnoCSS、README 与 `check-sync.mjs`：

| Token | Light L | Dark L | 用途 |
| --- | --- | --- | --- |
| `surface-hover-subtle` | 0.9846 | 0.2449 | 抬升/带边框表面上的 hover |
| `surface-hover` | 0.967 | 0.2781 | 标准 hover |
| `surface-hover-strong` | 0.9276 | 0.3309 | 静止填充已是 `surface-muted` 的控件 hover |
| `surface-selected` | 0.9473 | 0.3045 | 持久选中/当前态 |
| `surface-pressed` | 0.9276 | 0.3309 | 中性表面按压态 |
| `surface-pressed-strong` | 0.8717 | 0.411 | hover 已加深一档的控件按压态 |
| `surface-fill` | 0.8717 | 0.411 | 非交互中性填充：计数 badge、Switch 轨道、指示点 |

同时修正了文档规则：

- `surface-pressed` 只表示 pressed，不表示 selected；
- open/expanded 的触发按钮用 `surface-selected`，accordion 这类展开容器可以保留 `surface-subtle`，避免整个面板变重；
- 选中控件在 hover 时保持 selected 填充；
- 明确当前状态色与静态 ramp 同值是「保留视觉的别名策略」，主题可以单独调状态 token。

### 2.2 组件层

按问题类型分组：

- **Button**：neutral outline/ghost 的 hover 改 `surface-hover`、按压改 `surface-pressed`；neutral soft 的 hover 改 `surface-hover-strong`、按压改 `surface-pressed-strong`；基础 hover 兜底也改为 `surface-hover`。
- **Filter / Menu / Tabbar / Dropdown**：ghost filter 触发器 open 用 `surface-selected`、hover 用 `surface-hover`、按压用 `surface-pressed`；MenuItem、Tabbar、DropdownItem 的 hover/highlighted/selected 全部换成状态 token。
- **列表选中**：TagSelect、CategoryListItem、Category 搜索结果、SnapshotListItem、PluginExtensionPointSettings 的持久选中改 `surface-selected`，并把 hover 限制在未选中项上，避免 hover 覆盖选中。
- **编辑器**：ToolbarItem、BubbleButton、BlockActionButton 的 selected/hover/active 统一；ColorToolbarItem 把下拉的 `shown` 传给 ToolbarItem；TableInsertToolboxItem、EditorDragHandle 打开时补 selected；CodeBlockSelect 的 current / keyboard-highlight / hover 改成互斥条件。
- **结构 token 迁移**：MenuItem、Tabbar、AccordionItem、Card、Tag、Pagination、ArrayInput、TableMenuButton、UppyUpload、details.css、figure.css 中手写的 `surface-muted` / `surface-subtle` / `border` 交互填充全部迁移。
- **日期范围**：范围中段 `primary/20`，选中 hover `primary/30`，键盘高亮限制为 `:not([data-selected])` 的 `primary/10`，起止日改用 important 的实色，避免多状态同时命中时颜色被覆盖。
- **其他**：Switch 轨道改 `surface-fill`；Tabbar 计数 badge 改 `surface-fill`；Tabbar pills 选中态补 `font-medium`，不再只靠背景色；IndexIndicator 的 hover tint 从 `/40` 收到 `/30`；移除 PageHeader 中无人消费的 `--page-header-hover`。

### 2.3 文档与测试

- `ui/docs/design-tokens/README.md` 补齐 7 个 token 的用途与交互规则。
- `check-sync` 增加明暗 ramp 顺序校验与交互态回退守卫，防止 `hover:bg-surface-muted` 这类写法再次出现。
- `panels.spec.ts` 更新日期范围断言，覆盖 selected hover、highlighted-not-selected、起止日 important。
- 组件测试 44 个文件 / 587 条全部通过；编辑器测试 25 个文件 / 241 条全部通过。
- components、editor、app 三侧 typecheck 通过；components/editor build 通过；`check-sync`、`git diff --check`、`vp fmt --check`、ESLint 通过。

## 3. 行业对照

### 3.1 各家的状态模型

| 体系 | 状态模型 | 命名方式 | 对我们的启发 |
| --- | --- | --- | --- |
| Material 3 | state layer：hover 8%、focus 12%、pressed 12%、dragged 16%，叠加在任意 surface 上 | `state-layer` + opacity | 状态色应该能叠在任意层上；绝对色需要按层补充 |
| MUI | `palette.action.hover / selected / disabled / focus / activated` | role + state | `active` 在 MUI 里表示 selected，和我们的 pressed 语义冲突 |
| IBM Carbon | `layer-01/02/03` 各自有 `layer-hover-01`、`layer-active-01`、`layer-selected-01` | layer + state + level | 按层生成状态色，比一套全局 ramp 更稳 |
| Fluent 2 | `colorNeutralBackground1Hover / Pressed / Selected` | role + state | 状态后缀放最后，读起来比 `hover-subtle` 更自然 |
| Shopify Polaris | `bg-surface`、`bg-surface-hover`、`bg-surface-selected`、`bg-surface-active`；静态填充用 `bg-fill-*` | role + state；fill 单独一族 | 我们最接近 Polaris；`surface-fill` 已对齐它的 fill 族 |
| Ant Design | `controlItemBgHover`、`controlItemBgActive`、`controlItemBgActiveHover` | 组件语义 + 状态 | selected 也需要自己的 hover 状态；我们选择「selected hover 保持 selected」是更简单的替代 |
| GitHub Primer | `control-bgColor-hover / active / selected`，大量使用透明 alpha | control + state | 透明状态层在多层背景上更省 token |

### 3.2 我们处在什么位置

**符合行业标准的部分：**

- 把「静态层级」和「交互状态」分开，是 M3、Carbon、Fluent、Polaris 的共同做法；我们不再用 `border` 当 active、不再用 `surface-muted` 当 hover，这一步是对的。
- hover / selected / pressed 三态齐全，open 复用 selected，focus 走 `ring-ring`，状态矩阵基本完整。
- selected 在 hover 时保持 selected，避免了「选中项一悬停就变浅」的常见 bug；这次也在列表和下拉里补了互斥条件。
- 选中态开始补非颜色线索：Tabbar pills 加字重，MenuItem 有 `font-medium`，列表项有 primary 左边条，Toolbar 有 `aria-pressed`。

**不符合或还不够的部分：**

- **命名不统一**：`surface-hover-subtle` / `surface-hover-strong` 把强度放在状态后面；Fluent/Carbon/Polaris 都是 role + state 或 layer + state + level。更自然的是 `surface-subtle-hover`、`surface-muted-hover`。
- **`active` 歧义已消除**：MUI 的 `active` 是 selected，CSS 的 `:active` 是 pressed；我们现在直接用 `surface-pressed`，和 M3 的 pressed 语义对齐。
- **`chip` 已改为 `surface-fill`**：Polaris 用 `fill-*`，Ant 用 fill ladder；`surface-fill` 把静态填充和 hover/selected/pressed 状态族彻底分开。
- **`hover-subtle` / `hover-strong` 保留**：它们是「弱 hover / 强 hover」的强度修饰，不是按层命名；如果后续改成 per-layer 矩阵，再考虑 `surface-subtle-hover` / `surface-muted-hover`。
- **不是独立色阶**：`hover-subtle = subtle`、`hover = muted`、`hover-strong = active = border`、`chip = active-strong = input`。作为兼容别名可以接受，但 11 个名字对应 6 个颜色，不能当成最终 ramp。
- **层级模型只做了一半**：M3/Carbon 的状态层可以叠在任意 surface 上；我们的绝对色只在 `surface` 上成立，抬升层靠 `hover-subtle` 补了一档，但没有 Carbon 那种 per-layer 矩阵。
- **主题耦合**：主题如果只覆盖 `--ui-color-surface`，hover/selected/active 不会自动跟随，需要同时覆盖状态 token。行业做法通常是主题提供整套 token，或状态色用 `color-mix` 从 surface 派生；我们目前是前者，但文档需要写清楚。
- **状态矩阵仍有空位**：disabled 的透明度有 0.5 / 0.6 / 60% / 70% 四种；拖拽只有 hover/focus，没有 dragging / drop-target；outline filter 的 open 只有 `border-ring`，没有 selected 填充；MenuSwitcher 的 open 还没有状态。

## 4. 做得好的地方

- **迁移策略稳**：新 token 先复用旧色值，90+ 个文件的改动里绝大多数是「语义替换、视觉零变化」，只有 `surface-selected` 和 Tabbar badge 是有意加深。这让回归面可控。
- **入口统一**：所有状态都从 `--ui-color-surface-*` 走，组件不再直接写 `border` / `muted` 当状态；主题只需要改一处。
- **规则可执行**：README 从「描述颜色」升级成「描述什么时候用哪个 token」，并补了 selected-hover、open、pressed 的边界。
- **测试有兜底**：日期范围这类多状态叠加的地方，测试开始断言互斥条件，不再只断言单个 class。

## 5. 还没处理 / 建议后续

### P1（2.28 内）

1. **已加基础守卫**：`check-sync` 现在禁止 `hover/group-hover/active` 使用 `surface-muted`、`surface-subtle`、`surface-fill`，禁止 `active` 使用 hover 族，并禁止把 `border` 当交互填充。CSS 嵌套块、动态拼接的 class 仍需要 review 兜底。
2. **把默认值策略写进 README**：明确「当前状态 token 默认复用静态 ramp 的值；主题应同时覆盖两者」，避免外部主题只改一个变量导致状态不跟随。
3. **统一 disabled 透明度**：抽一个 `--ui-opacity-disabled`（或 `--ui-color-surface-disabled`），把 0.5 / 0.6 / 60% / 70% 收敛。

### P2（后续版本）

1. **按层命名（可选）**：如果后续引入 Carbon 式 per-layer 矩阵，再把 `surface-hover-subtle/strong` 改成 `surface-subtle-hover` / `surface-muted-hover`；`surface-pressed` / `surface-fill` 已经在 2.28 前完成，不留 alias。
2. **按层或按 color-mix 派生状态色**：参考 Carbon 的 `layer-*` 或 M3 的 state layer，让 hover/selected/active 不依赖绝对色，主题只改 surface 也能跟随。
3. **修 Switch 对比度**：当前 light 未选中轨道/拇指约 1.47:1、选中约 2.03:1；dark 选中约 1.72:1，低于 WCAG 2.2 1.4.11 的 3:1。需要更深的 control border 或独立 `switch-track` token，这是 palette 级调整，不建议在这次语义迁移里顺手改。
4. **补拖拽状态**：dragging、drop-target、拖拽占位；目前只有 hover/focus。
5. **补 open 态**：MenuSwitcher、outline filter trigger；同时把 `EditorHeader` 的 `shown` 从 fallthrough attribute 收进正式组件契约，避免未声明该 prop 的自定义工具栏组件把 `shown` 渲染到 DOM。

### P3（持续）

1. **视觉回归**：class 字符串测试抓不到 specificity 和 CSS 顺序；日期范围这次的竞争就是例子。建议对 Button、Tabbar、Filter、列表选中、日期范围加 Storybook/Playwright 截图对比。
2. **色阶细调**：`active`（0.9276）到 `active-strong/chip`（0.8717）跳变约 0.056 L，dark 约 0.080 L；`selected`（0.9473）与 `active`（0.9276）只差约 0.020 L。下一版可以把 ramp 拉匀，或明确「strong 就是另一层」。
3. **主色对比度**：light primary 上的白字低于 AA 是既有品牌选择，主题需要 AA 时应覆盖 primary/foreground 对；这次没有改。

## 6. 具体修复清单

| 问题 | 位置 | 处理 |
| --- | --- | --- |
| neutral outline/ghost hover 仍用 `surface-muted` | `ui/packages/components/src/components/button/Button.vue` | 改 `surface-hover`，active 改 `surface-pressed` |
| neutral soft hover 误用 pressed token | 同上 | hover `surface-hover-strong`，active `surface-pressed-strong` |
| CSS `:hover` 里仍写 `surface-muted` | MenuItem、Tabbar、AccordionItem、Card、ArrayInput、Tag | 全部迁到 `surface-hover*` |
| `[data-highlighted]` 用 muted | DropdownItem | 改 `surface-hover` |
| 手写 `:active` 用 `border` | `ui/packages/editor/src/styles/details.css` | 改 `surface-pressed` |
| 列表 selected 用 muted/subtle，hover 会覆盖 | TagSelect、CategoryListItem、Category SearchResult、SnapshotListItem、PluginExtensionPointSettings | selected 改 `surface-selected`，hover 只加在未选中项 |
| CodeBlock 键盘高亮与 current 竞争 | `CodeBlockSelect.vue` | 三者改成互斥条件 |
| Filter 键盘高亮太浅 | `FilterDropdown.vue` | activeKey 改 `surface-hover` |
| open 态缺失 | ColorToolbarItem、TableInsertToolboxItem、EditorDragHandle | 传 `shown` / 加 selected |
| 日期范围多状态竞争 | `RangeCalendarView.vue` | highlighted 排除 selected；selected hover `/30`；起止日 important 实色 |
| Switch 轨道用结构 token | `Switch.vue` | 改 `surface-fill` |
| 计数 badge 用 muted | `Tabbar.vue` | 改 `surface-fill` |
| 选中 pill 只靠颜色 | `Tabbar.vue` | 补 `font-medium` |
| hover alpha 越界 | IndexIndicator、KeyboardShortcutHelp | `/40` → `/30`；去掉 `/70` |
| 死变量 | `PageHeader.vue` | 移除 `--page-header-hover` |

## 7. 验证记录

### 7.1 静态门禁

```bash
node ui/packages/design-tokens/src/check-sync.mjs
git diff --check
pnpm -C ui/packages/components test:unit   # 44 files / 587 tests passed
pnpm -C ui/packages/editor test:unit       # 25 files / 241 tests passed
pnpm -C ui/packages/components typecheck
pnpm -C ui/packages/editor typecheck
pnpm -C ui typecheck                       # 12/12 successful
pnpm -C ui/packages/components build
pnpm -C ui/packages/editor build
pnpm -C ui exec vp fmt <changed files> --check
pnpm -C ui exec eslint <changed vue/ts files>
```

### 7.2 真实浏览器

- 隔离实例：Halo `2.28.0-SNAPSHOT`，独立 workdir，Console 通过 Tailscale 访问。
- 浏览器：agent-browser Chrome，强制 `hover: hover / pointer: fine`；headless Chrome 默认上报 `hover: none`，不强制会让 Tailwind 的 `hover:` 工具类不生效，不能用来判断 hover 是否有样式。
- 实测 computed `background-color`（light / dark，oklch L）：
  - Filter trigger：hover `0.967 / 0.2781`；open `0.9473 / 0.3045`；pressed `0.9276 / 0.3309`。
  - Editor `ToolbarItem`：hover `0.967 / -`；pressed `0.9276 / -`；selected `0.9473 / -`。
  - `BubbleButton` 选中态：hover 保持 `0.9473`，pressed `0.9276`，取消加粗后回到 hover `0.967`。
  - Table 选中行：`0.9473 / 0.3045`。
- 结论：筛选触发器、编辑器工具栏、Bubble 菜单、表格选中行在 light/dark 下均按预期切换，选中态 hover 不再被覆盖。

未执行：Storybook / Playwright 截图对比。日期范围、Switch、Tabbar pills 这类多状态叠加仍以单测和代码审查为主，建议后续补视觉回归。

## 8. 最终建议

- **这次改动可以合**：它解决的是「组件作者该用哪个 token」的问题，视觉上绝大多数保持原样，回归风险低。
- **2.28 前已经完成命名收口**：最终只保留 `surface-hover` / `surface-selected` / `surface-pressed` / `surface-fill` 四个交互相关名字；`surface-hover-subtle/strong` 与 `surface-pressed-strong` 已在发布前删除，不留 alias。
- **如果只做一件后续**：修 Switch 对比度。状态 token 的基础守卫已经加进 `check-sync`，后者是当前最明确的 WCAG 缺口。
