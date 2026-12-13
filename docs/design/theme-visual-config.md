# Halo 主题可视化配置设计

- 状态：设计稿 / Draft
- 日期：2026-12-13
- 交互原型：[theme-visual-config-prototype.html](./theme-visual-config-prototype.html)
- 相关 OpenSpec：`openspec/changes/support-theme-visual-configuration/`

## 摘要

Halo 目前的主题配置是“表单组”模型：主题在 `settings.yaml` 中声明若干 `Setting` 表单，Console 按 group 渲染 FormKit schema，值保存在主题的 ConfigMap 中。这个模型足够灵活，但缺少页面和模块上下文，管理员很难知道一个字段对应哪个页面、哪个模块，尤其是首页这种由多个模块拼装的落地页。

本设计建议在 Core 中增加一层标准的**页面可视化配置**：

- 主题用 `visual.yaml` 声明页面模板、模块、区块、字段、变体和预设；
- 用户按“页面 → 模块 → 字段”编辑，预览始终加载真实主题；
- 字段继续使用 FormKit schema，不引入第二套表单语言；
- 文档使用带版本和稳定 ID 的 JSON，首页存入独立的可视化 ConfigMap，可视化单页复用 SinglePage Snapshot；
- 第一阶段只做首页和主题侧渲染，预览明确表示“已保存版本”；Core 的 section renderer、可视化单页、实时预览桥接分阶段加入。

一句话概括：**主题负责“有哪些页面和模块、长什么样”，Core 负责“怎么编辑、怎么保存、怎么预览、怎么兼容”。**

## 1. 现状与问题

### 1.1 当前链路

```text
theme/settings.yaml
  -> Setting 扩展（forms[].formSchema）
  -> Console ThemeLayout 生成 tab
  -> ThemeSetting.vue 渲染 FormKit
  -> ThemeEndpoint 读写主题 ConfigMap
  -> ThemeFinder 把 config 暴露给主题模板
```

关键代码位置：

- `ui/console-src/modules/interface/themes/ThemeSetting.vue`：按 group 取 FormKit schema，提交后把整个 group 写回主题 JSON 配置。
- `ui/console-src/modules/interface/themes/layouts/ThemeLayout.vue`：tab 直接来自 `Setting.spec.forms`，没有页面层级。
- `application/src/main/java/run/halo/app/theme/endpoint/ThemeEndpoint.java`：`fetchThemeJsonConfig` / `updateThemeJsonConfig` 只做 JSON 读写，没有 schema 校验和 revision 检查。
- `application/src/main/java/run/halo/app/theme/finders/impl/ThemeFinderImpl.java`：把 ConfigMap 中的每个 key 解析为 JSON，挂到 `ThemeVo.config`。
- `ui/console-src/modules/interface/themes/components/preview/ThemePreviewModal.vue`：预览 iframe 使用 `/?preview-theme=<theme>`，保存后整页刷新。

### 1.2 具体痛点

|    问题    |                   表现                   |       影响        |
|----------|----------------------------------------|-----------------|
| 字段没有页面归属 | `hero_title`、`home_news_count` 只能靠命名猜测 | 用户不知道改完会影响哪里    |
| 没有模块顺序   | 首页模块顺序通常写死在模板里                         | 用户不能调整首页结构      |
| 没有模块级表单  | 所有字段平铺在一个或多个 group                     | 首页字段多时非常长，认知负担高 |
| 预览与编辑脱节  | 预览是整页 iframe，保存后才知道效果                  | 试错成本高，尤其是文案和图片  |
| 主题各自实现   | `theme-publica` 自己实现 manifest、编辑器、预览协议 | 每个主题重复造轮子，体验不一致 |
| 缺少并发保护   | 现有 JSON 配置接口没有 revision 语义             | 两个管理员同时保存可能互相覆盖 |
| 主题升级风险   | 字段删除或改名后旧值仍留在 ConfigMap                | 没有标准方式提示或保留未知数据 |

### 1.3 为什么现在适合做

- Halo 已经有成熟的 FormKit schema、`@halo-dev/components` 和主题预览机制，可以直接复用。
- `SinglePage` 的 Snapshot 已经支持 `rawType`、`rawPatch`、`contentPatch`，天然适合存放“JSON 文档 + 渲染后 HTML”。
- `theme-publica` 已经验证了页面列表、模块选择、嵌套 block、预设和真实主题预览的交互，可以作为需求样本。
- 主题安装/重载已经有 `ThemeReconciler` 统一同步 `Setting`、`ConfigMap` 等资源，增加一个主题级 schema 资源有现成落点。

## 2. 目标与非目标

### 2.1 目标

1. 主题开发者用一份标准 manifest 声明可视化页面和模块，不需要自己实现编辑器。
2. 管理员按页面编辑模块，能看见模块顺序、显隐、变体和嵌套内容。
3. 表单字段继续复用 FormKit，主题开发者不需要学习第二套 DSL。
4. 预览始终是真实主题，不是 Core 模拟出来的近似页面。
5. 文档有版本、稳定 ID、服务端校验和 revision 冲突检测。
6. 不破坏现有 `settings.yaml` 主题；没有 `visual.yaml` 的主题行为完全不变。
7. 为后续的 Core section renderer、可视化 SinglePage、实时预览和插件 block 留出扩展点。

### 2.2 非目标

- 不在第一阶段实现外部模板语言兼容层。
- 不把 `settings.yaml` 替换掉；全局设置仍走现有模型。
- 不做自由拖拽、绝对定位、任意栅格编辑。
- 不做正文内联编辑（inline rich text editing）。
- 第一阶段不支持把文章、分类、标签当作可视化页面。
- 不在第一阶段做多人实时协作。
- 不允许主题通过 manifest 注入任意脚本或执行任意表达式。

## 3. 参考方案对比

### 3.1 主流页面模块化建站产品

这类产品的核心模型是：

- 模板 JSON 描述页面由哪些 section 组成；
- section 内的 schema 描述字段、blocks、limit、presets；
- section 由服务端模板引擎渲染，编辑器通过局部渲染 API 刷新；
- 编辑器按页面组织，支持 section 选择、排序、显隐、block 嵌套、实时预览；
- 第三方模块允许插件或外部应用扩展页面能力。

值得借鉴的是**页面上下文、section/block 模型、schema 与渲染分离、预设和局部预览**。不建议照搬的是其私有模板语法和模板文件布局，因为 Halo 的主题渲染是 Thymeleaf，且 Halo 的扩展模型、权限和存储方式不同。

### 3.2 Halo 当前模型

优点：

- FormKit schema 表达力强，主题作者已经熟悉；
- ConfigMap 存储简单，主题模板读取方便；
- `preview-theme` 机制已经能加载未激活主题；
- 不需要新增内容模型就能覆盖大量主题设置。

缺点：

- 只有 group，没有 page/section；
- 没有文档版本、实例 ID、顺序和嵌套结构；
- 没有服务端 schema 校验；
- 没有并发写入保护；
- 预览只能整页刷新。

### 3.3 theme-publica 的尝试

`theme-publica` 用 `visual-theme.yaml` 声明模板、section、block、字段和 preset，首页文档存 ConfigMap，可视化 SinglePage 用 JSON rawType + 渲染后 HTML 存 Snapshot，并用 `postMessage` 做实时预览。

它证明了这套交互可行，但也暴露了主题自实现的成本：

- manifest 解析、校验、默认值合并、文档迁移都在主题里；
- 编辑器、预览协议、渲染器与主题强绑定；
- 每个主题都要重复实现页面列表、模块列表、block 编辑和保存冲突处理；
- 主题升级时缺少 Core 级别的兼容约束。

### 3.4 方案对比

|  维度   |   页面模块化建站产品    |     Halo 当前     |          theme-publica          |           本设计建议            |
|-------|----------------|-----------------|---------------------------------|----------------------------|
| 页面模型  | 模板 JSON        | 无               | theme-local template            | `ThemeVisual.templates`    |
| 模块声明  | section schema | 无               | `visual-theme.yaml`             | `visual.yaml` section      |
| 字段语言  | section schema | FormKit         | 自定义 YAML + FormKit 风格           | FormKit schema 子集          |
| 文档存储  | 模板 JSON        | ConfigMap group | ConfigMap + SinglePage Snapshot | 独立可视化 ConfigMap + Snapshot |
| 渲染    | 服务端 section 渲染 | 主题整页 Thymeleaf  | 主题 JS + 预渲染 HTML                | v1 主题渲染；v2 Core renderer   |
| 预览    | 实时 section 预览  | iframe 整页刷新     | postMessage 实时                  | v1 保存后刷新；v2 bridge         |
| 扩展    | 第三方模块          | 插件/主题自定义        | 主题自定义                           | 后续插件 section               |
| 标准化程度 | 平台级            | 仅表单             | 主题级                             | Core 级                     |

## 4. 设计原则

1. **主题拥有设计，Core 拥有契约。**
   模块长什么样由主题模板决定；模块如何声明、如何编辑、如何保存由 Core 定义。

2. **页面优先，而不是字段优先。**
   用户先选页面，再选模块，最后才看到字段。字段是模块的属性，不是孤立的配置项。

3. **FormKit 是唯一表单语言。**
   可视化字段继续使用 FormKit schema，避免主题作者维护两套字段定义。

4. **真实主题预览。**
   不用 Core 模拟页面。预览必须加载真实主题，才能暴露 CSS、模板和数据绑定问题。

5. **数据不静默丢失。**
   主题升级后不认识的 section、block、setting 要保留；编辑器明确提示“不可用”，而不是删除。

6. **渐进增强。**
   v1 可以先保存后刷新预览；section renderer、实时预览、插件 block 逐步加入，不阻塞标准落地。

## 5. 总体架构

```text
┌──────────────────────────────────────────────────────────────┐
│ Theme package                                                │
│  theme.yaml                                                  │
│  settings.yaml          （继续保留，全局设置）                 │
│  visual.yaml            （新增，页面/模块声明）                │
│  templates/index.html   （真实主题模板）                       │
│  sections/hero.html     （v1.1 可由 Core 渲染的 section）       │
└──────────────────────────────────────────────────────────────┘
              │ install / reload
              ▼
┌──────────────────────────────────────────────────────────────┐
│ Core                                                         │
│  ThemeVisual extension      manifest + validation             │
│  VisualDocumentService      document + revision + conflict    │
│  ThemeVisualFinder          document -> theme templates       │
│  ThemeVisualRenderService   （v1.1）section -> HTML            │
│  Preview                    preview-theme + optional bridge    │
└──────────────────────────────────────────────────────────────┘
              │
              ▼
┌──────────────────────────────────────────────────────────────┐
│ Console                                                      │
│  Page list  →  Section list  →  FormKit inspector             │
│                    │                                         │
│                    └── Real-theme preview iframe              │
└──────────────────────────────────────────────────────────────┘
              │
              ▼
┌──────────────────────────────────────────────────────────────┐
│ Storage                                                      │
│  Homepage: dedicated visual ConfigMap, key index              │
│  Visual SinglePage: resolved head-content JSON + HTML         │
└──────────────────────────────────────────────────────────────┘
```

四层职责：

|    层     |                负责                |    不负责     |
|----------|----------------------------------|------------|
| Manifest | 有哪些模板、section、block、字段、变体、预设     | 用户数据       |
| Document | 当前页面选择了哪些 section、顺序、设置、嵌套 block | 主题模板实现     |
| Editor   | 页面/模块导航、表单、校验、撤销、保存              | 最终 HTML 样式 |
| Preview  | 加载真实主题、展示保存后的结果                  | 替代主题渲染     |

## 6. 主题标准：`visual.yaml`

### 6.1 资源形态

建议把 `visual.yaml` 定义为一个标准的 Halo 扩展：

```yaml
apiVersion: theme.halo.run/v1alpha1
kind: ThemeVisual
metadata:
  name: theme-publica
spec:
  schemaVersion: 1
  # ...
```

约束：

- `metadata.name` 必须等于主题的 `metadata.name`；
- 一个主题最多一个 `ThemeVisual`；
- 主题安装/重载时由 `ThemeReconciler` 同步，删除主题时一并清理；
- Console 通过主题权限读取，不要求用户理解底层扩展 API。

选择扩展而不是普通文件的理由：

- 与 `settings.yaml` 的资源模型一致；
- 自动获得 label、版本、删除和升级同步；
- Console 和第三方插件可以通过统一 API 查询；
- 不需要在 `ThemeUtils.loadThemeResources` 中为普通 YAML 增加例外。

### 6.2 Manifest 结构

```yaml
spec:
  schemaVersion: 1
  sections: []       # 可复用的模块定义
  templates: []      # 页面模板，绑定 Halo 模板名和存储位置
```

#### `sections[]`

|        字段        | 必填 |               说明                |
|------------------|----|---------------------------------|
| `type`           | 是  | 全局唯一，文档中引用它                     |
| `label`          | 是  | 模块选择器和列表中的名称                    |
| `description`    | 否  | 选择器中的说明                         |
| `template`       | 否  | 主题内 section 模板路径，v1.1 由 Core 渲染 |
| `limit`          | 否  | 同一页面最多出现次数                      |
| `defaultVariant` | 否  | 新实例的默认变体                        |
| `variants`       | 否  | 变体列表，`value` + `label`          |
| `fields`         | 否  | FormKit schema 节点列表             |
| `blocks`         | 否  | 可重复子项定义                         |

#### `templates[]`

|            字段            | 必填 |                     说明                      |
|--------------------------|----|---------------------------------------------|
| `name`                   | 是  | 对应 Halo 模板名，如 `index`、`single-page`         |
| `label`                  | 是  | 页面列表中的名称                                    |
| `route`                  | 否  | 单例页面的公开路径，如 `/`                             |
| `storage`                | 是  | `theme-visual`（独立 ConfigMap）或 `single-page` |
| `sections`               | 否  | 允许使用的 section type 列表；省略表示全部                |
| `allowSectionVisibility` | 否  | 是否允许用户隐藏模块，默认 `true`                        |
| `defaultSections`        | 否  | 首次创建文档时的初始模块                                |
| `presets`                | 否  | 页面级预设                                       |

`storage` 的结构：

```yaml
# 首页等主题级页面：写入独立可视化 ConfigMap
storage:
  type: theme-visual
  key: index

# 可视化 SinglePage：写入 SinglePage Snapshot
storage:
  type: single-page
```

`theme-visual` 的 `key` 必须非空、在同一主题内唯一，并符合 ConfigMap key 约束；`single-page` 不使用 `key`。不要再用共享主题设置 ConfigMap 的旧写法。

#### `presets[]`

```yaml
presets:
  - id: complete
    label: 完整门户
    description: 展示全部信息、内容与服务模块
    sections:
      - type: hero
        settings:
          title: 信息清晰可达
      - type: posts
      - type: about
      - type: cta
```

预设是**替换当前页面模块集合**的操作，不是追加。应用前需要展示将新增/替换/移除的模块，并允许撤销。

### 6.3 字段：FormKit schema 子集

`fields` 直接使用 FormKit 节点：

```yaml
fields:
  - $formkit: text
    name: title
    label: 标题
    value: 信息清晰可达
    validation: required
    group: 内容
  - $formkit: textarea
    name: description
    label: 简介
    value: 集中呈现组织动态、内容资源与服务入口。
    group: 内容
  - $formkit: attachment
    name: image
    label: 背景图
    group: 媒体
  - $formkit: select
    name: imagePosition
    label: 图片位置
    value: right
    options:
      - label: 左侧
        value: left
      - label: 右侧
        value: right
    group: 布局
```

Core 额外识别两个约定：

- `group`：编辑器中的字段分组标题，不属于 FormKit 本身；
- `variants`：该字段只在指定 section 变体下显示，例如 `variants: [cover]`。

Core 在把节点交给 FormKit 渲染前，应剥离这些 Core 专用元数据，避免 FormKit 收到未知属性。

字段契约必须使用真实 FormKit 节点，而不是原型里的简化格式：

|       原型写法       |          标准写法          |
|------------------|------------------------|
| `type: text`     | `$formkit: text`       |
| `default: 标题`    | `value: 标题`            |
| `required: true` | `validation: required` |

`options` 使用 `{ label, value }` 数组；`select`、`radio` 的文档值必须命中某个 `value`。`attachment`、`url` 等输入的值按 12.2 的类型化规则校验，不能统一转成字符串后只检查非空。

v1 允许的 `$formkit` 输入至少包括：`text`、`textarea`、`number`、`select`、`radio`、`checkbox`、`switch`、`email`、`url`、`attachment`、`color`。实际实现前需要用一个真实 FormKit 渲染 spike 验证这些节点在 `FormKitSchema` 中的行为、`validation` 规则和 `attachment` 组件可用性；spike 不通过就缩减允许列表，而不是假设 schema 一定兼容。

不建议在 v1 支持任意 `$el` 节点、远程脚本、表达式函数或自定义组件。需要自定义输入时，先通过 Halo 的 Console UI 扩展机制提供受控组件，再在 manifest 中引用。

### 6.4 Blocks

Block 用于表达“模块内的可重复项”，例如轮播图、数据项、团队成员、FAQ：

```yaml
blocks:
  - type: slide
    label: 轮播幻灯片
    limit: 5
    defaultItems:
      - image: /themes/theme-publica/assets/images/home-hero.jpg
        title: 信息清晰可达
        description: 集中呈现组织动态、内容资源与服务入口。
    fields:
      - $formkit: attachment
        name: image
        label: 背景图
      - $formkit: text
        name: title
        label: 标题
        validation: required
      - $formkit: textarea
        name: description
        label: 简介
```

规则：

- block 的 `type` 在同一个 section 内唯一；
- block 实例有独立稳定 ID；
- `limit` 由编辑器和保存接口共同校验；
- 添加 block 时优先使用 `defaultItems`，没有则按字段默认值创建；
- `defaultItems` 是 settings 映射数组，不包含 `id`；应用时由编辑器生成新 ID；
- block 字段使用与 section 相同的 FormKit 契约和类型化校验，包括必填、options、URL/attachment；
- 文档中出现未知 block `type` 时保留原数据，编辑器按类型精确匹配 manifest；匹配不到时显示独立的不可用区块面板，不能套用 section 的某个默认 block 定义。

### 6.5 完整示例

```yaml
apiVersion: theme.halo.run/v1alpha1
kind: ThemeVisual
metadata:
  name: theme-publica
spec:
  schemaVersion: 1

  sections:
    - type: hero
      label: 首屏横幅
      description: 品牌主视觉、核心标题和行动按钮
      template: sections/hero
      limit: 1
      defaultVariant: split
      variants:
        - value: split
          label: 左文右图
        - value: centered
          label: 居中
      fields:
        - $formkit: text
          name: eyebrow
          label: 眉题
          value: 开放连接 · 持续更新
          group: 内容
        - $formkit: text
          name: title
          label: 标题
          value: 信息清晰可达
          validation: required
          group: 内容
        - $formkit: textarea
          name: description
          label: 简介
          value: 集中呈现组织动态、内容资源与服务入口，帮助访问者更快找到所需信息。
          group: 内容
        - $formkit: attachment
          name: image
          label: 背景图
          group: 媒体
        - $formkit: select
          name: imagePosition
          label: 图片位置
          value: right
          options:
            - label: 左侧
              value: left
            - label: 右侧
              value: right
          group: 布局
      blocks:
        - type: slide
          label: 轮播幻灯片
          limit: 5
          fields:
            - $formkit: attachment
              name: image
              label: 背景图
            - $formkit: text
              name: title
              label: 标题
              validation: required

    - type: posts
      label: 最新内容
      description: 从指定分类读取最新文章
      template: sections/posts
      limit: 3
      fields:
        - $formkit: text
          name: title
          label: 标题
          value: 最新内容
          group: 内容
        - $formkit: select
          name: category
          label: 内容分类
          group: 数据
          options: []
        - $formkit: number
          name: count
          label: 显示数量
          value: 3
          group: 数据

  templates:
    - name: index
      label: 首页
      route: /
      storage:
        type: theme-visual
        key: index
      allowSectionVisibility: true
      sections: [hero, posts]
      defaultSections:
        - type: hero
          variant: split
          settings:
            title: 信息清晰可达
        - type: posts
          settings:
            title: 最新内容
            count: 3
      presets:
        - id: complete
          label: 完整门户
          description: 首屏、内容、介绍和行动入口
          sections:
            - type: hero
              variant: split
              settings:
                title: 信息清晰可达
            - type: posts
              settings:
                title: 最新内容
                count: 3
```

> 说明：示例中的 `select.options: []` 表示分类选项可以由 Core 在解析时注入 Halo 分类数据；v1 也可以先要求主题显式声明固定选项，动态数据源作为后续扩展。

## 7. 文档模型

### 7.1 JSON 结构

```json
{
  "schemaVersion": 1,
  "template": "index",
  "sections": [
    {
      "id": "01J8Z6Q3Y8Y8Y8Y8Y8Y8Y8Y8Y8",
      "type": "hero",
      "variant": "split",
      "hidden": false,
      "settings": {
        "eyebrow": "开放连接 · 持续更新",
        "title": "信息清晰可达",
        "description": "集中呈现组织动态、内容资源与服务入口。",
        "imagePosition": "right"
      },
      "blocks": [
        {
          "id": "01J8Z6Q4A1A1A1A1A1A1A1A1A1",
          "type": "slide",
          "settings": {
            "title": "本周更新",
            "image": "/upload/hero-1.jpg"
          }
        }
      ]
    },
    {
      "id": "01J8Z6Q5B2B2B2B2B2B2B2B2B2",
      "type": "posts",
      "variant": "default",
      "hidden": false,
      "settings": {
        "title": "最新内容",
        "count": 3
      },
      "blocks": []
    }
  ]
}
```

### 7.2 规则

- `schemaVersion`：文档格式版本，不是主题版本；
- `template`：对应 manifest 的 `templates[].name`；
- `sections`：有序数组，顺序就是渲染顺序；
- `id`：稳定 ID，建议 UUID/ULID，不能由数组下标推导；服务端只要求非空、唯一且长度受限，不强制某一种 ID 算法；
- `type`：section 类型；
- `variant`：可选；存在时必须在该 section 的 variants 中。缺省时按 `defaultVariant` → 第一个 variant → 无变体 的顺序解析；
- `hidden`：可选，默认 `false`；
- `settings`：字段值，键来自 section `fields`；
- `blocks`：有序数组，类型必须来自该 section 的 `blocks`；
- `label` 不进入文档，显示名称由 manifest 推导，避免用户改标签后与主题文案冲突。

文档顶层允许出现未知属性，并在保存时原样保留；已知属性由 Core 解释。`defaultSections` 和 preset 中的 section 是模板，不允许携带 `id`，应用时由编辑器生成新 ID。

`settings` 在渲染和校验前会与 manifest 字段默认值合并，得到“有效值”。已知 section/block 的有效值始终包含 manifest 中声明的全部字段：有默认值的取默认值，没有默认值的为 `null`。主题可以直接使用点号访问字段，不需要先判断键是否存在。主题 Finder 返回的是有效值；编辑器同时保留原始文档值，以便用户清空一个带默认值的字段时不会立即被默认值覆盖。

`limit` 按文档中的实例数计算，隐藏的 section/block 仍然占位；如果希望隐藏后释放配额，需要在删除时明确提示。未知 section/block 不计入已知类型的 limit，但保存时必须保留。

### 7.3 未知数据与版本

|           情况           |                                                 行为                                                  |
|------------------------|-----------------------------------------------------------------------------------------------------|
| 未知 section type        | 保留；列表显示“不可用模块”；属性面板只显示类型、原始 JSON、导出/删除，不渲染任何已知 section 字段；前台和预览不渲染；允许删除                             |
| 未知 block type          | 保留；按 `block.type` 精确匹配 manifest 的 block 定义，匹配不到时显示独立的“不可用区块”属性面板，不回退到 section 唯一的 block 定义，也不展示已知字段 |
| 未知 setting key         | 保留；不在表单中展示                                                                                          |
| 已知 section/block 缺少新字段 | 使用 manifest 默认值补齐后再校验；默认值不写回原始文档，直到用户保存                                                             |
| 已知字段值为 `null` 或类型错误    | 按字段类型校验失败；不要用 `String(value).trim()` 统一处理                                                           |
| 文档版本高于 Core            | 阻止保存；提供导出/重置                                                                                        |
| 文档版本低于 Core            | 执行显式迁移；没有迁移则阻止保存                                                                                    |

这个策略的目标是：**主题升级不能让用户的页面数据在无提示的情况下消失。**

未知 section/block 的原始数据必须参与保存往返，即使编辑器无法编辑它。删除未知 section 必须由用户显式确认；主题升级本身不能触发删除。

## 8. 存储与并发

### 8.1 首页

首页文档存放在主题专属的可视化 ConfigMap，而不是复用 `settings.yaml` 的 ConfigMap：

```yaml
apiVersion: v1
kind: ConfigMap
metadata:
  name: theme-visual-<theme-name>
  labels:
    theme.halo.run/theme-name: <theme-name>
    app.kubernetes.io/managed-by: halo
data:
  # key 来自 templates[].storage.key
  index: '{"schemaVersion":1,"template":"index","sections":[...]}'
```

`templates[].storage.type = theme-visual` 时，`key` 必填，默认等于 template name；不要使用前缀式 key 与设置 group 混用。`storage.type = single-page` 时不使用这个 ConfigMap。

必须独立的理由：

- `ThemeSetting.vue` 和 `ThemePreviewModal.vue` 保存设置时会把整份主题配置 PUT 回去；
- `SettingConfigServiceImpl` 使用 `persisted.setData(data)` 整份替换 ConfigMap 数据；
- `ThemeServiceImpl.resetSettingConfig` 会用 `settings.yaml` 的默认值覆盖整个 ConfigMap；
- 主题没有 `settings.yaml` 时，`ThemeReconciler` 不会创建主题设置 ConfigMap；
- `ThemeFinderImpl` 会把主题 ConfigMap 的每个 key 都当作 JSON 解析，一份损坏的可视化文档会影响该主题所有页面的 `config`。

因此可视化文档不能和主题设置共享 ConfigMap，也不能依赖 `visual.` 保留前缀来避免覆盖。

生命周期与命名规则：

- 只有主题声明了 `visual.yaml` 且至少一个 template 使用 `theme-visual` 存储时，Core 才确保该 ConfigMap 存在；
- 名称使用 `theme-visual-<theme-name>`，创建前校验 DNS 名称长度和字符集；如果同名资源已存在但没有 Halo 管理标签，安装/重载失败，不接管用户资源；
- 一个主题一个 ConfigMap，多个模板使用多个 key；ConfigMap 受 1 MiB 总量限制，服务端还应对单文档设置更小的上限并在超限时返回可定位错误；
- 主题卸载时不删除该 ConfigMap，保留文档以便重装、降级或恢复；随主题删除的是 `ThemeVisual` 扩展本身；
- 保存时只读写这个独立 ConfigMap，执行“读取完整 data → 替换目标 key → 带版本更新”，不要调用现有 `updateThemeJsonConfig`。

revision 使用该 ConfigMap 的 `metadata.version`，在 JSON 中序列化为字符串。保存请求携带 `expectedRevision`；不匹配返回 `409 Conflict`，Console 提示刷新后重试。即使使用独立 ConfigMap，同一主题的多个页面仍共享一个 ConfigMap 版本，因此不同页面的并发保存也可能冲突；v1 只有首页，可以接受，后续多页面再评估按 key 拆分 ConfigMap 或使用内容哈希。

### 8.2 可视化 SinglePage

复用现有 `SinglePage` + `Snapshot`，但读写必须经过解析后的 `head-content`：

|           数据           |                              位置                              |
|------------------------|--------------------------------------------------------------|
| 页面元数据（标题、slug、发布状态、模板） | `SinglePage.spec`                                            |
| 可视化文档                  | `head-content` 解析后的 `raw`                                    |
| 原始类型                   | head snapshot 的 `rawType = application/vnd.halo.visual+json` |
| 渲染后的 HTML              | `head-content` 解析后的 `content`                                |
| 草稿/发布                  | 现有 `headSnapshot` / `releaseSnapshot`                        |
| revision               | `headSnapshot` 名称 + 该 Snapshot 的 `metadata.version`          |

`Snapshot.spec.rawPatch` 和 `contentPatch` 只有 base snapshot 存的是全文；其他 snapshot 存的是相对 base snapshot 的 JSON Patch。禁止把 `rawPatch` 直接当作 JSON 文档读取或写入。读取使用 `SinglePageService.getHeadContent()` 返回的 `ContentWrapper.raw` / `content`；写入时把完整文档和完整 HTML 交给现有内容服务，由它计算并保存 patch。

保存接口的 `expectedRevision` 至少包含 head snapshot 名称和版本。服务端必须先显式比对当前 head snapshot 和版本，再调用现有 draft/update 流程；不要依赖 `ContentRequest.version` 的现有行为，因为它在版本不一致时会创建新的 head snapshot，而不是返回 409。只有显式检查通过后才允许写入，并返回新的 revision。

标记方式建议：

- label：`theme.halo.run/visual-page=true`
- annotation：`theme.halo.run/visual-template=single-page`
- 可选 annotation：`theme.halo.run/preferred-editor=theme-visual`

这样普通 SinglePage 仍使用原有富文本编辑器；只有带标记的页面进入可视化页面列表。

### 8.3 为什么不在第一阶段新建 `VisualPage` CRD

新 CRD 看起来更“干净”，但会重复 SinglePage 已经具备的能力：草稿/发布、权限、评论、SEO、路由、回收站、版本历史。第一阶段复用 SinglePage 可以显著降低风险。

如果后续发现可视化页面需要完全不同的生命周期（例如不需要 Snapshot、需要独立权限或独立路由），再引入新模型；文档格式和编辑器可以保持不变。

## 9. Console 编辑器

### 9.1 信息架构

```text
主题详情
  └── 页面设计
        ├── 左侧：页面列表
        │     ├── 首页
        │     └── 可视化单页...
        ├── 左侧：当前页面的模块列表
        │     ├── 首屏
        │     ├── 最新内容
        │     └── 行动入口
        ├── 中间：真实主题预览
        │     ├── 设备切换
        │     ├── 模块选中框
        │     └── 上移/下移/删除
        └── 右侧：模块属性
              ├── 变体
              ├── 显示/隐藏
              ├── FormKit 字段
              ├── Blocks
              └── 重置模块
```

### 9.2 文档状态模型与关键流程

每个已加载页面维护独立的编辑状态：

|           状态            |             说明             |
|-------------------------|----------------------------|
| `document`              | 当前页面的完整文档，包含未知数据           |
| `savedRevision`         | 上次成功保存返回的 revision         |
| `dirty`                 | 与上次保存版本是否存在差异              |
| `history` / `redoStack` | 仅属于当前页面的撤销/重做栈             |
| `selectedSectionId`     | 当前选中的 section，切页时恢复该页自己的选择 |
| `validationErrors`      | 当前页面的字段级和服务端错误             |
| `previewState`          | 已保存版本、刷新中、不可用、交互模式等        |

切换页面只切换当前上下文，不能把 A 页面的历史或校验错误带到 B 页面。页面列表用脏点标记有未保存修改的页面；离开编辑器时，只要任意页面为脏就统一确认，但保存和校验默认只作用于当前页面。

v1 不提供“保存全部”。如果后续要加，必须作为独立按钮，明确列出每个页面的保存结果和 409 冲突，不能复用当前页面的保存语义。

#### 加载

```text
选择主题
  -> 读取 ThemeVisual
  -> 读取页面列表；每个页面分别加载文档和 revision
  -> 按页面校验文档并初始化独立状态
  -> 渲染真实主题 iframe
  -> 当前页面选中第一个模块
```

#### 保存

```text
点击保存
  -> 只校验当前页面（必填、类型、URL、options、数量）
  -> 提交当前 document + expectedRevision
  -> 服务端校验
  -> revision 不匹配：409，提示刷新
  -> 成功：只更新当前页面的 revision、清除该页脏状态、刷新预览
```

#### 添加模块

```text
点击“添加模块”
  -> 选择器按 manifest 分组
  -> 检查 limit
  -> 按 defaultVariant / fields 默认值创建实例
  -> 插入到当前选中模块之后
  -> 选中新模块并聚焦第一个字段
```

#### 应用预设

```text
选择预设
  -> 展示 diff：新增 / 替换 / 移除
  -> 确认后替换当前文档 sections
  -> 可撤销
  -> 保存后才生效到前台
```

### 9.3 交互细节

- 预览内模块可点击选中，选中态有描边和模块工具条；
- 模块列表与预览选中状态双向同步；
- 支持 `Alt+ArrowUp` / `Alt+ArrowDown` 键盘排序；
- 支持指针拖拽排序，拖拽时显示插入位置；
- 隐藏模块仍保留在列表中，但预览不渲染；
- 删除模块需要确认，并进入撤销历史；
- 未知 section/block 使用独立的不可用属性面板，只显示类型、原始 JSON、导出和删除；
- 未保存离开时拦截，提供“继续编辑 / 放弃修改”；
- 保存失败时保留脏状态，不能误清空；
- 校验失败时聚焦第一个错误字段；
- `Ctrl/Cmd+Z`、`Shift+Ctrl/Cmd+Z`、`Ctrl/Cmd+S` 只在焦点不位于 `input`、`textarea`、`select`、`contenteditable` 时生效，不能劫持输入框自身的撤销和保存行为；
- 窄屏使用“预览 / 页面 / 属性”三个 tab 或底部属性 sheet，顶部始终保留当前页面名、脏状态和保存按钮；不能只靠隐藏拖拽手柄降级，排序必须同时提供上移/下移按钮或长按菜单。

### 9.4 可访问性

- 所有图标按钮有 `aria-label` 和 `title`；
- 模块工具条的首尾按钮按位置禁用；
- 开关有可访问名称；
- 保存、添加、删除等结果通过 `aria-live` 播报；
- 弹层打开后焦点进入弹层，关闭后回到触发按钮；
- 键盘可以完成模块选择、排序、显隐和保存。

## 10. 预览

### 10.1 第一阶段：已保存版本预览

复用现有机制：

```text
iframe src = /?preview-theme=<theme>
保存成功 -> iframe.contentWindow.location.reload()
```

优点：

- 不需要主题实现任何预览协议；
- 预览就是真实主题；
- 与现有权限、预览禁用开关完全一致。

缺点：

- 未保存的修改不可见；
- 每次预览有整页加载成本。

v1 必须在预览区域明确显示“预览为已保存版本”，并在有脏数据时显示“有未保存更改，保存后更新预览”。不能把输入即更新描述成实时预览。保存成功后刷新 iframe；保存失败或 409 时保留旧预览，不制造“已生效”的错觉。

#### 选择模式与交互模式

预览有两种模式，必须显式切换：

- **选择模式**（默认）：用于选中 section，不允许主题页面接收导航和表单交互；
- **交互模式**：允许链接、按钮、表单和主题脚本正常交互，但不再保证点击能选中 section。

选择模式不能只拦截 `href="#"`。推荐在 iframe 上方覆盖一层透明交互层，由父页面接管点击和触摸：

1. 透明层捕获 `click`、`pointerdown`、`touchstart`；
2. 将坐标换算到 iframe 视口，调用 iframe 文档的 `elementFromPoint`；
3. 从命中元素向上查找最近的 `[data-halo-section-id]`；
4. 选中对应 section，并阻止事件继续进入主题 DOM；
5. 透明层转发滚轮和触摸滚动到 iframe，保证长页面仍可浏览。

这样链接、表单提交、按钮和主题绑定的点击事件都不会在选择模式下触发。交互模式移除透明层；如果用户导航到其他页面，编辑器应显示“预览已离开当前页面”并提供返回当前预览的入口。

#### 主题侧标记契约

为了让预览能把 DOM 映射回文档，主题渲染 section 时必须输出：

```html
<section
  data-halo-section-id="01J8Z6Q3Y8Y8Y8Y8Y8Y8Y8Y8Y8"
  data-halo-section-type="hero"
>
  ...
</section>
```

- `data-halo-section-id` 必须是文档中的 section `id`；
- `data-halo-section-type` 必须是 section `type`；
- 可选 `data-halo-block-id` 用于后续 block 级选择；
- 隐藏 section 不渲染，因此不会出现在预览中；
- 主题没有输出标记时，预览内选择不可用，但左侧模块列表仍可编辑；编辑器应提示该主题未提供预览定位标记，而不是静默失败。

#### 安全边界

v1 的 `preview-theme` iframe 与 Console 同源，且不启用 `sandbox`。主题脚本可以访问 Console 的 DOM、storage 和同源接口。这不是新增的信任边界，但必须明确：

- 只在“管理员安装的主题是可信任代码”的前提下接受 v1；
- 预览路由仍必须执行现有权限和 `preview-theme` 开关检查；
- 不能把用户可编辑的文档内容当作 HTML 或脚本注入预览；
- 长期方案是把预览放到独立 origin，或使用不带 `allow-same-origin` 的 sandbox + 版本化 `postMessage` 协议；在完成隔离前，不宣称预览是安全沙箱。

### 10.2 第二阶段：Core section renderer

主题在 manifest 中为 section 声明模板路径：

```yaml
- type: hero
  template: sections/hero
```

Core 根据当前文档渲染 section 片段，返回 HTML。这样：

- 首页可以由 Core 渲染整个可视化区域；
- 可视化 SinglePage 可以生成渲染后的 content，并通过 Snapshot patch 机制保存；
- 预览可以局部替换 section，不需要主题写 JavaScript；
- 主题仍然拥有 section 的 HTML/CSS 设计。

建议的渲染上下文：

```text
section     当前 section（type、variant、settings、blocks）
page        当前页面（title、slug、route 等）
site        站点信息
theme       主题信息
config      主题全局配置
```

安全约束：

- `template` 必须是主题根目录内的相对路径；
- 拒绝 `..`、绝对路径、URL 和符号链接逃逸；
- 只渲染受控的 Thymeleaf fragment；
- 用户输入默认转义；主题显式使用 `th:utext` 时由主题承担 XSS 风险；
- 缓存 key 至少包含主题版本和文档 revision。

Core renderer 输出的 section 根元素也必须包含 10.1 中的 `data-halo-section-id` / `data-halo-section-type`，否则局部预览无法定位。

### 10.3 第三阶段：`postMessage` 实时预览

如果主题选择接入实时预览，可以使用版本化协议：

```ts
type EditorToPreview = {
  source: "halo-visual-editor";
  type: "state";
  version: 1;
  sessionId: string;
  generation: number;
  document: VisualDocument;
  selectedId: string;
  mode: "select" | "interact";
};

type PreviewToEditor =
  | { source: "halo-visual-preview"; type: "ready"; version: 1; sessionId: string; generation: number }
  | { source: "halo-visual-preview"; type: "select"; version: 1; sessionId: string; generation: number; sectionId: string }
  | { source: "halo-visual-preview"; type: "snapshot"; version: 1; sessionId: string; generation: number; html: string };
```

约束：

- 校验 `source`、`type`、`version`、`sessionId`、`generation` 和 origin；
- 旧 generation 的消息直接丢弃；
- 不执行文档中的字符串；
- 主题可以选择只支持 `select`，不支持 `snapshot`；
- Core section renderer 就绪后，优先由 Core 提供标准预览客户端。
- 如果使用 sandbox 或独立 origin，预览内脚本不能访问 Console；选择消息必须通过受校验的 `postMessage` 传递，不能依赖父页面直接读取 iframe DOM。

## 11. 后端与 API 建议

### 11.1 读取 manifest

```http
GET /apis/api.console.halo.run/v1alpha1/themes/{name}/visual
```

返回：

```json
{
  "manifest": { "apiVersion": "...", "kind": "ThemeVisual", "spec": {} },
  "templates": [
    {
      "name": "index",
      "label": "首页",
      "storage": { "type": "theme-visual", "key": "index" }
    }
  ]
}
```

`theme.halo.run/v1alpha1` 只保留 `ThemeVisual` 扩展本身；所有主题作用域的编辑端点都使用 Console API 组，和现有 `ThemeEndpoint` 的 `groupVersion()` 保持一致。

### 11.2 读取首页文档

```http
GET /apis/api.console.halo.run/v1alpha1/themes/{name}/visual/documents/index
```

返回：

```json
{
  "document": { "schemaVersion": 1, "template": "index", "sections": [] },
  "revision": "42"
}
```

### 11.3 保存首页文档

```http
PUT /apis/api.console.halo.run/v1alpha1/themes/{name}/visual/documents/index
Content-Type: application/json

{
  "document": { "schemaVersion": 1, "template": "index", "sections": [] },
  "expectedRevision": "42"
}
```

成功返回新的 `document` 和 `revision`；缺少 `expectedRevision` 返回 `400`；revision 不匹配返回 `409`；校验失败返回 `422` 或现有的 problem detail 格式，并带字段路径（例如 `sections[2].settings.title`）。`revision` 是 opaque 字符串，Console 不能解析或自行递增。

### 11.4 可视化 SinglePage

复用现有接口：

- `GET /apis/content.halo.run/v1alpha1/singlepages/{name}`
- `GET /apis/api.console.halo.run/v1alpha1/singlepages/{name}/head-content`
- `POST /apis/api.console.halo.run/v1alpha1/singlepages`
- `PUT /apis/api.console.halo.run/v1alpha1/singlepages/{name}`
- `PUT /apis/api.console.halo.run/v1alpha1/singlepages/{name}/content`
- `PUT /apis/api.console.halo.run/v1alpha1/singlepages/{name}/publish`
- `GET /apis/content.halo.run/v1alpha1/snapshots/{name}`

Console 通过 adapter 把文档序列化为 JSON raw content，把渲染后的 HTML 作为 content 提交。adapter 负责：

- 读取 `head-content` 并解析出完整 JSON 文档，不能直接读 `rawPatch`；
- 校验 `expectedRevision`（head snapshot 名称 + 版本），不匹配返回 409；
- 只有 revision 匹配时才调用现有 SinglePage 内容更新流程；
- 保存成功后返回新的 `headSnapshot` 和 revision。

如果沿用现有 `ContentRequest.version` 而不做前置检查，版本冲突会被转换成“新建 head snapshot”，这不符合可视化编辑器的显式冲突语义。

### 11.5 Finder

新增 `themeVisual` Finder，供主题模板读取。v1 默认解析当前主题的首页模板 `index`，也可以显式传入模板名：

```text
themeVisual.get()          # 首页文档
themeVisual.get('index')   # 指定模板
themeVisual.template       # 当前解析的模板名
themeVisual.sections       # 首页可见 section 列表

section.id
section.type
section.variant            # 已解析的默认变体
section.settings           # 已与 manifest 默认值合并后的有效值
section.blocks[]
  block.id
  block.type
  block.settings
```

实现位于 `ThemeVisualFinderImpl`，读取当前激活主题的 `ThemeVisual` 和 `theme-visual-<theme-name>` ConfigMap。文档不存在时使用模板的 `defaultSections`；ConfigMap 尚未就绪时同样从默认值开始，不要求主题处理空数据。

约定：

- v1 只解析当前模板（首页为 `index`）；Phase 2 增加按 SinglePage 解析；
- `themeVisual.sections` 只返回未隐藏的 section，按文档顺序排列；编辑器通过文档 API 读取完整列表；
- `variant` 返回解析后的默认变体；
- `settings` 返回有效值，主题不需要自己补默认值；
- 未知 section 和未知 block 不返回，前台和预览不会渲染它们；原始数据仍保留在文档中，由编辑器处理；
- 每个 section 根元素必须输出 `data-halo-section-id` 和 `data-halo-section-type`，否则预览选择不可用；
- v1 由主题模板自行渲染；v1.1 可以额外提供 `themeVisual.html` 或每个 section 的 `html`。

主题模板的最小用法：

```html
<main th:with="visual = ${themeVisual.get()}">
  <th:block th:each="section : ${visual.sections}">
    <th:block
      th:if="${section.type == 'hero'}"
      th:insert="~{sections/hero :: hero(${section})}"
    />
  </th:block>
</main>
```

section 片段必须把标记输出在根元素上：

```html
<section
  th:fragment="hero(section)"
  th:attr="data-halo-section-id=${section.id},data-halo-section-type=${section.type}"
>
  <h1 th:text="${section.settings.title}">Title</h1>
</section>
```

完整可运行示例见 `docs/design/theme-visual-example`，包含三个 section、一个 block、一个 preset 和对应的 Thymeleaf 模板。

### 11.6 权限

|           操作           |                            权限                             |
|------------------------|-----------------------------------------------------------|
| 读取主题可视化 schema         | `system:themes:view` + `themes/visual` get                |
| 读取首页文档                 | `system:themes:view` + `themes/visual/documents` get      |
| 保存首页文档                 | `system:themes:manage` + `themes/visual/documents` update |
| 预览主题                   | 现有主题预览权限 + `preview-theme` 检查                             |
| 读取可视化 SinglePage       | `system:singlepages:view`                                 |
| 创建/保存/发布可视化 SinglePage | `system:singlepages:manage`                               |

需要在 `application/src/main/resources/extensions/role-template-theme.yaml` 中增加：

- manage role：`apiGroups: ["api.console.halo.run"]`、`resources: ["themes/visual", "themes/visual/documents"]`、`verbs: ["*"]`；
- view role：同一组资源，`verbs: ["get", "list"]`。

`ThemeVisual` 扩展本身由 Core 在服务端读取，不要求 Console 直接访问 `themevisuals`。如果后续把 manifest 查询暴露为通用扩展 API，再为 `theme.halo.run` 的 `themevisuals` 增加只读权限。不要因为新增可视化能力而放宽现有主题权限。

## 12. 校验与兼容

### 12.1 Manifest 校验

安装/重载时至少检查：

- `metadata.name` 与主题名一致；
- `schemaVersion` 受支持；
- section `type` 全局唯一；
- template `name` 唯一；
- template `storage.type` 合法；`theme-visual` 的 `storage.key` 非空、唯一且符合 ConfigMap key 约束；`single-page` 不接受 `storage.key`；
- template 引用的 section 都存在；
- `defaultSections` 和 preset 引用的 section 都存在，且属于该 template 的 `sections` 白名单；
- preset `id` 在 template 内唯一；
- `defaultSections` 和 preset 中不允许出现 section/block `id`；
- block `type` 在同一 section 内唯一；
- field `name` 在同一 section/block 内唯一；
- variant `value` 唯一；
- `defaultVariant` 必须存在于 variants 中；
- `limit` 为正整数；
- `defaultSections` 和 preset 的 section 数量不超过对应 `limit`；
- `template` 路径安全；
- FormKit 节点类型在允许列表内；
- FormKit 节点使用真实契约：`$formkit`、`name`、`label`、`value`、`validation`、`options` 等，不接受 `type` / `default` / `required` 这类自定义字段；
- `validation` 只允许 Core 支持的规则子集（至少 `required`、`email`、`url`、`number`、`integer`、`length`、`min`、`max`、`between`），未知规则直接拒绝；
- options 的 label/value 结构合法且 value 唯一；
- 禁止 `$el`、远程脚本、表达式函数和未注册的自定义组件。

字段 `name` 建议限制为 `[A-Za-z][A-Za-z0-9_-]*`，不允许点号、方括号等路径分隔符，避免错误路径和表单数据合并产生歧义。

### 12.2 文档校验

保存时至少检查：

- `schemaVersion` 受支持；
- `template` 存在；
- section 数量不超过 limit，隐藏的 section 仍计数；
- section/block ID 唯一；
- variant 合法；缺省时按默认变体解析；
- `hidden` 必须是布尔值，`settings` 必须是对象，`blocks` 必须是数组；
- 已知 section/block 的字段先与 manifest 默认值合并，再按“有效值”校验；
- 必填字段按类型判断：字符串非空白、数字/布尔必须存在（`0` 和 `false` 合法）、数组至少一项、对象非 null；
- select/radio 值必须在解析后的 options 内；
- URL 和 attachment 只允许 `http`、`https`、`mailto`、`tel` 或单个 `/` 开头的站内路径；拒绝 `javascript:`、`data:`、`//host` 等协议相对或危险值；
- block 数量不超过对应类型的 limit，隐藏 section 中的 block 仍计数；
- 未知 section/block/setting 保留但不参与强校验。

未知 section 的 `settings` 不做字段级校验；未知 block 也不套用任何已知 block 的字段定义。已知 section 中的未知 block 仍保留，不因为“类型不在 manifest 中”而删除或改成其他 block。

服务端应设置文档大小、section 总数和 block 总数的硬上限，防止单个文档拖垮编辑器和渲染；上限值可以放在 Core 配置中，但必须在错误信息中返回实际限制。

### 12.3 兼容策略

|                  场景                   |                          行为                           |
|---------------------------------------|-------------------------------------------------------|
| 主题没有 `visual.yaml`                    | 完全走现有 settings UI                                     |
| 主题有 `visual.yaml` 但没有 `settings.yaml` | 只显示页面设计入口，不创建空的主题设置 ConfigMap                         |
| 主题有 `visual.yaml` 但也有 `settings.yaml` | 两套入口并存；全局设置仍在原 tab，两套 ConfigMap 互不覆盖                  |
| 主题升级新增 section                        | 编辑器的添加模块选择器出现新模块                                      |
| 主题升级删除 section                        | 旧文档保留；编辑器显示不可用模块和原始数据；前台和预览不渲染                        |
| 主题升级删除 block                          | 旧文档保留；编辑器显示不可用区块，不回退到其他 block 定义                      |
| 主题升级改字段名                              | 旧值保留；新字段用默认值；编辑器提示迁移                                  |
| 主题降级                                  | 旧 Core 忽略 ThemeVisual；独立可视化 ConfigMap 和 Snapshot 数据仍在 |
| 主题卸载                                  | 删除 ThemeVisual 扩展；保留可视化 ConfigMap 和可视化页面内容            |
| 文档版本过高                                | 阻止保存，允许导出                                             |
| 可视化 ConfigMap 并发保存                    | 409，提示刷新                                              |
| v1 预览                                 | 只展示已保存版本；有脏数据时明确提示                                    |

### 12.4 从 theme-publica 迁移

|                  theme-publica                  |                       Halo 标准                       |
|-------------------------------------------------|-----------------------------------------------------|
| `visual-theme.yaml`                             | `visual.yaml` / `ThemeVisual`                       |
| `templates[].name`                              | `templates[].name`                                  |
| `sections[].settings[].fields` 引用 `fieldGroups` | `sections[].fields` 内联 FormKit 节点                   |
| `blocks[].source`                               | `blocks[].type` + 文档中的 block 实例                     |
| `presets`                                       | `templates[].presets`                               |
| `content.home_builder`                          | `theme-visual-<theme-name>` ConfigMap 的 `index` key |
| SinglePage 的 visual annotation / rawType        | 复用同一套 marker 和 JSON rawType                         |
| 主题自带 `postMessage` bridge                       | v1 先用保存后刷新；后续接入标准 bridge                            |

迁移时不需要重写用户数据格式之外的内容；首页文档可以按模板映射转换到独立 ConfigMap，SinglePage 仍保留原有 Snapshot 历史。降级到旧 Core 时，可视化 SinglePage 的前台 HTML 仍可渲染，但编辑器可能回退为普通内容编辑器，这是需要提前告知用户的兼容边界。

## 13. 分阶段落地

### Phase 0：交互原型（已完成）

- 单文件 HTML，无后端依赖；
- 页面列表、模块列表、真实主题风格预览、FormKit 风格字段、blocks、预设、撤销/重做、校验、保存 toast、离开确认；
- 用于确认信息架构和交互密度。

原型是交互参考，不是最终契约。原型中的模拟 schema、模拟主题 HTML、模拟保存等行为如果与本文冲突，以本文为准；实现前应先接入真实契约。

### Phase 1：标准 + 首页 MVP

范围：

- `ThemeVisual` 模型、`visual.yaml` 加载和校验；
- 独立可视化 ConfigMap、首页文档读取/保存、revision、409；
- Console 页面优先编辑器；
- 真实主题 iframe，保存后刷新，选择模式与交互模式分离；
- 主题通过 `themeVisual` Finder 渲染。
- 真实 FormKit schema 渲染 spike，验证 `$formkit`、`validation`、`options`、attachment 和自定义元数据剥离；
- 按文档隔离的 dirty / history / selected section 状态；
- 未知 section/block 的不可用属性面板和保存往返；
- 窄屏“预览 / 页面 / 属性”tab 或属性 sheet。

验收：

- 一个示例主题可以声明 3~5 个 section、1 个 block、1 个 preset；
- 用户可以添加/删除/排序/隐藏 section，编辑字段和 block，保存后前台生效；
- 并发保存返回 409；
- 非法 manifest 安装失败并给出可定位错误；
- 未知 section/block 不被套用已知字段，保存后原始数据仍在；
- 必填、数字、布尔、数组、select/radio、URL 校验按类型工作；
- 预览选择模式不会触发链接、表单提交或按钮导航；交互模式可以正常导航；
- 两个文档 fixture 的撤销、保存和校验互不影响；
- 没有 `visual.yaml` 的主题完全不受影响；
- 桌面、平板、390px 宽度可用。

### Phase 2：Core section renderer + 可视化 SinglePage

范围：

- section 模板路径解析和 Thymeleaf fragment 渲染；
- 首页可视化区域 HTML 渲染；
- 可视化 SinglePage 使用解析后的 head-content JSON + 生成 HTML；
- 主题升级后重新生成 HTML；
- 预览局部刷新。

验收：

- 主题只需要提供 section 模板，不需要自己写预览 JS；
- 可视化 SinglePage 可以草稿、发布、预览；
- 普通 SinglePage 不受影响；
- 非 base snapshot 的 patch 能被正确解析，编辑器不会把 `rawPatch` 当全文；
- 过期 head snapshot/version 返回 409，不会静默创建新 head；
- 主题升级不会丢文档。

### Phase 3：实时预览 + 插件 block

范围：

- 标准 `postMessage` bridge；
- 插件注册 section/block；
- 更细的预览选择和滚动定位；
- 可能的多语言 label 解析。

这一阶段再考虑页面模块化产品的 section 局部渲染 API、第三方模块等更复杂的扩展模型。

## 14. 风险与权衡

|           风险           |           影响            |                      缓解                       |
|------------------------|-------------------------|-----------------------------------------------|
| 主题自行渲染导致行为不一致          | 不同主题的模块能力差异大            | 先稳定文档契约；Phase 2 提供 Core renderer              |
| 未知数据被误删                | 主题升级后用户配置丢失             | 保留未知 section/block/setting；显式提示               |
| 预览与保存结果不一致             | 用户不信任编辑器                | v1 明确“保存后刷新”；Phase 2 局部预览                     |
| 并发保存覆盖                 | 配置丢失                    | revision + 409                                |
| FormKit schema 滥用      | XSS 或任意组件执行             | 允许列表、禁止 `$el`/脚本、服务端校验                        |
| 全局编辑状态串页               | 撤销或保存影响其他页面             | 每个文档独立 dirty / history / selection；保存只针对当前页   |
| 未知 block 套用错误定义        | 用户看到无关字段、保存报错           | 按 `block.type` 精确匹配；未知类型使用独立不可用面板             |
| 统一字符串校验                | 布尔 `false`、数字 `0` 被误判为空 | 按字段类型做服务端和客户端校验                               |
| 预览同源脚本                 | 主题脚本可访问 Console         | v1 明确信任边界；长期独立 origin 或 sandbox + postMessage |
| 可视化文档和设置共享 ConfigMap   | 主题设置保存或重置覆盖文档           | 独立 `theme-visual-<theme-name>` ConfigMap      |
| 文档过大                   | 编辑和渲染变慢                 | section/block limit；缓存；分页/懒加载后续考虑             |
| 主题升级改变字段语义             | 旧值含义变化                  | manifest 版本、迁移钩子、编辑器提示                        |
| 多语言 label              | 主题无法本地化                 | v1 字面量；后续支持 label key                         |
| 可视化 SinglePage 与普通页面混淆 | 用户误编辑                   | label/annotation 标记，独立入口                      |

## 15. 验收标准

1. 主题作者只写 `visual.yaml` + 主题模板，就能获得页面优先的编辑体验。
2. 管理员能在 3 次点击内从主题详情进入首页编辑，并知道当前编辑的是哪个页面、哪个模块。
3. 模块字段全部来自真实 FormKit schema；不出现 `type` / `default` / `required` 这类第二套字段定义。
4. 首页文档写入独立 ConfigMap；主题设置保存、重置、预览不会覆盖可视化文档。
5. 保存经过服务端类型化校验；必填、数字、布尔、数组、options、URL、超限、重复 ID、过期 revision 都有明确错误。
6. 每个页面有独立的撤销、脏状态、校验和选中状态；保存只影响当前页面。
7. 预览加载真实主题；v1 明确展示“已保存版本”，选择模式不会触发导航，交互模式才允许导航。
8. 主题升级/降级不会静默删除未知 section/block/setting 数据。
9. 现有 `settings.yaml` 主题零迁移成本。
10. 390px 宽度下通过“预览 / 页面 / 属性”tab 仍可完成选择、编辑和保存，页面名和保存按钮始终可见。

## 16. 待定问题

1. **v1 是否只做首页？**
   建议是。首页收益最高、没有 SinglePage 生命周期耦合，适合先验证模型。

2. **`visual.yaml` 用扩展还是普通文件？**
   建议扩展（`ThemeVisual`）。与 Halo 现有主题资源模型一致，升级/删除/权限都更自然。

3. **可视化页面复用 SinglePage 还是新 CRD？**
   建议复用 SinglePage。新 CRD 会重复发布、权限、路由、评论、SEO 等能力；等出现明确的生命周期差异再拆分。

4. **v1 是否接受保存后刷新预览？**
   建议接受，并在 UI 上明确说明“预览为已保存版本”。实时预览依赖 Core renderer 或主题 bridge，放到 Phase 2/3。

5. **section renderer 是否进入 v1？**
   建议不进入。v1 先验证 manifest、文档和编辑体验；Phase 2 再做 Core 渲染，避免一开始就背上 Thymeleaf 动态 fragment 和缓存复杂度。

6. **label 的 i18n 怎么做？**
   v1 先用字面量；后续支持 `labelKey` 或 `label: { zh-CN, en }`，并复用主题 i18n 资源。

7. **动态数据源（分类、标签、菜单）如何声明？**
   v1 可以由主题在字段中声明静态 options，或由 Core 注入少量内置数据源；完整的数据源协议放到后续阶段。

8. **预览隔离做到什么程度？**
   v1 接受现有同源 iframe 的信任模型，但必须在设计中标注风险；长期使用独立 origin 或 sandbox + 版本化 `postMessage`，不能把同源 iframe 当作安全边界。

9. **是否需要“保存全部页面”？**
   v1 不提供。保存语义按当前页面定义；未来如增加，必须单独设计按钮、逐页冲突处理和结果反馈。

## 17. 原型说明

原型文件：`docs/design/theme-visual-config-prototype.html`

原型覆盖：

- 首页/关于我们页面切换；
- 每个页面独立的撤销、脏状态、校验和选中状态；
- 模块列表、显示/隐藏、添加模块；
- 预览选中、描边、上移/下移/删除；
- 文本、多行文本、下拉、开关、图片风格字段；
- 可重复卡片（blocks）的增删改排序；
- 未知 section/block 的独立不可用面板、原始 JSON、导出和删除；
- 预设应用确认；
- 必填/URL 前缀校验；
- 撤销/重做、保存 toast、脏状态；
- “已保存版本”预览，以及选择模式/交互模式切换；
- 未保存离开确认；
- `visual.yaml` schema 查看/复制；
- 桌面/平板/手机预览切换；
- 390px 下的“预览 / 页面 / 属性”tab 布局。

原型边界：

- 使用本地内存状态，没有后端；
- 预览是模拟主题 HTML，不是真实 Thymeleaf 渲染；
- 保存/发布/冲突是模拟行为；
- 真实实现需要接入 `ThemeVisual`、ConfigMap、SinglePage Snapshot 和 `preview-theme`。

原型当前与本文的已知差异（实现前需要修正或明确标注）：

- 字段 schema 仍是 `type` / `default` / `required` 的模拟格式，尚未接入真实 FormKit 节点；真实实现必须使用 `$formkit` / `value` / `validation` / `options`。
- 预览使用模拟主题 HTML，没有真实 Thymeleaf 渲染，也没有 `data-halo-section-id` / `data-halo-section-type` marker 的坐标映射。
- 保存、409 冲突和发布是模拟行为，没有真实 `ThemeVisual`、ConfigMap 和 API 调用。
- 未知模块的导出是前端演示；真实实现需要由后端返回原始 JSON，并保证保存往返不丢数据。

## 18. 参考代码与资料

Halo：

- `ui/console-src/modules/interface/themes/ThemeSetting.vue`
- `ui/console-src/modules/interface/themes/layouts/ThemeLayout.vue`
- `ui/console-src/modules/interface/themes/components/preview/ThemePreviewModal.vue`
- `application/src/main/java/run/halo/app/theme/endpoint/ThemeEndpoint.java`
- `application/src/main/java/run/halo/app/theme/finders/impl/ThemeFinderImpl.java`
- `application/src/main/java/run/halo/app/theme/router/PreviewRouterFunction.java`
- `application/src/main/java/run/halo/app/core/reconciler/ThemeReconciler.java`
- `api/src/main/java/run/halo/app/core/extension/Setting.java`
- `api/src/main/java/run/halo/app/core/extension/content/SinglePage.java`
- `api/src/main/java/run/halo/app/core/extension/content/Snapshot.java`

theme-publica：

- `/home/ryanwang/Workspace/github.com/lxware-dev/theme-publica/visual-theme.yaml`
- `/home/ryanwang/Workspace/github.com/lxware-dev/theme-publica/docs/visual-theme-schema-v0.4.md`
- `/home/ryanwang/Workspace/github.com/lxware-dev/theme-publica/shared/visual-preview-protocol.ts`
- `/home/ryanwang/Workspace/github.com/lxware-dev/theme-publica/ui-plugin/src/features/visual-builder/VisualPreviewPanel.vue`
- `/home/ryanwang/Workspace/github.com/lxware-dev/theme-publica/ui-plugin/src/features/visual-editor/VisualSectionForm.vue`

