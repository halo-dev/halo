# 项目结构

此目录为 Halo 前端项目的根目录，包含 Console 和 User Center 两部分。

## 名词解释

- Console：管理控制台，主要包含内容管理、系统管理、插件、主题等面向管理员的功能。
- User Center：用户中心，主要面向单个用户。

## 目录结构

```bash
├── console-src                         # Console 部分的源码
│   ├── composables
│   ├── layouts
│   ├── modules
│   ├── router
│   ├── stores
│   ├── styles
│   ├── views
│   ├── App.vue
│   └── main.ts
├── packages                            # 公共库，会在 Halo 发布版本的时候发布到 npmjs.com
│   ├── api-client                      # 根据 OpenAPI 生成的 API 客户端
│   ├── components                      # 基础组件库
│   ├── design-tokens                   # 设计变量与 Tailwind / UnoCSS 接入
│   └── shared                          # 共享库，主要提供给插件使用
├── src                                 # Console 和 User Center 共享的源码
│   ├── assets
│   ├── components
│   ├── constants
│   ├── formkit
│   ├── locales
│   ├── setup
│   ├── stores
│   ├── types
│   ├── utils
│   └── vite
├── uc-src                              # User Center 部分的源码
│   ├── router
│   ├── App.vue
│   └── main.ts
├── env.d.ts
├── console.html
├── package.json
├── pnpm-lock.yaml
├── pnpm-workspace.yaml
├── postcss.config.js
├── prettier.config.js
├── tsconfig.app.json
├── tsconfig.json
├── tsconfig.node.json
├── tsconfig.vitest.json
├── uc.html
└── vite.config.ts                      # Console 和 User Center 共用的 Vite 配置
```

TailwindCSS 4 的变量清单位于 `packages/design-tokens/src/tokens.json`，主题值位于 `application/src/main/resources/extensions/uitheme-*.yaml`，构建时生成 `packages/design-tokens/src/themes/generated.css`；Tailwind 映射位于 `src/tailwind.css`，各样式入口按宿主或插件场景通过 `@import` 引入。命名、分层和插件接入方式见 [设计 Token](../design-tokens/README.md)。

可以注意到 Console 和 User Center 仅仅只是使用源码目录和多页面入口进行区分，本质上还是同一个项目。

## 开发与诊断构建

UI 不再启动独立的 Vite Dev Server，Console 和 User Center 统一由后端单端口提供。日常开发直接重新构建 UI：

```bash
./gradlew :application:bootRun -PuiDev --args="--spring.profiles.active=dev"
```

`-PuiDev` 会执行 `vp build --mode development`，将产物输出到 `ui/build/dist-dev/ui` 并复制到后端资源目录。该构建：

- 使用 Vue、Vue Router 和 Pinia 的 development runtime；
- 生成 source map 且不压缩，便于排查运行时警告；
- 不提供 HMR，修改源码后需要重新构建或重启。

需要单独构建诊断产物时：

```bash
pnpm -C ui build:dev
```

生产构建仍使用 `pnpm -C ui build`，产物为 `build/dist/ui`。开发 profile 不再配置 UI 代理。

## 构建产物

构建时，Console 和 User Center 会通过多页面模式生成到同一个产物目录：

```bash
build/dist/ui
├── console.html
├── uc.html
└── ui-assets/
```

随后后端构建过程会将这些文件复制到应用资源目录，生产环境中的访问方式为：

- `/console/**` 返回 `ui/console.html`
- `/uc/**` 返回 `ui/uc.html`
- `/ui-assets/**` 提供前端静态资源
