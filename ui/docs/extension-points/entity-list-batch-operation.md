# Entity 数据列表批量操作扩展点

## 原由

Console 的部分数据列表支持勾选多项后执行批量操作。此扩展点用于让插件在列表底部或工具栏的批量操作区域中追加自定义操作按钮。

批量操作与单条数据操作使用同一套 `operation` 命名：单条数据对应 `OperationItem` / `xxx:list-item:operation:create`，批量数据对应 `BatchOperationItem` / `xxx:list:batch-operation:create`。

## 支持列表

- 文章：`"post:list:batch-operation:create"?: (context: BatchOperationContext<ListedPost>) => BatchOperationItem<ListedPost>[] | Promise<BatchOperationItem<ListedPost>[]>`
- 单页面：`"single-page:list:batch-operation:create"?: (context: BatchOperationContext<ListedSinglePage>) => BatchOperationItem<ListedSinglePage>[] | Promise<BatchOperationItem<ListedSinglePage>[]>`
- 评论：`"comment:list:batch-operation:create"?: (context: BatchOperationContext<ListedComment>) => BatchOperationItem<ListedComment>[] | Promise<BatchOperationItem<ListedComment>[]>`
- 附件：`"attachment:list:batch-operation:create"?: (context: BatchOperationContext<Attachment>) => BatchOperationItem<Attachment>[] | Promise<BatchOperationItem<Attachment>[]>`
- 用户：`"user:list:batch-operation:create"?: (context: BatchOperationContext<ListedUser>) => BatchOperationItem<ListedUser>[] | Promise<BatchOperationItem<ListedUser>[]>`
- 插件：`"plugin:list:batch-operation:create"?: (context: BatchOperationContext<Plugin>) => BatchOperationItem<Plugin>[] | Promise<BatchOperationItem<Plugin>[]>`
- 主题：`"theme:list:batch-operation:create"?: (context: BatchOperationContext<Theme>) => BatchOperationItem<Theme>[] | Promise<BatchOperationItem<Theme>[]>`
- 标签：`"tag:list:batch-operation:create"?: (context: BatchOperationContext<Tag>) => BatchOperationItem<Tag>[] | Promise<BatchOperationItem<Tag>[]>`

> 回收站列表暂不支持批量操作扩展点。

## 类型定义

```ts
export interface BatchOperationContext<T> {
  items: readonly T[];
  refresh: () => void | Promise<unknown>;
  clearSelection: () => void;
}

export interface BatchOperationItem<T> {
  priority: number;
  component: Raw<Component>;
  props?: Record<string, unknown>;
  label?: string;
  hidden?: boolean;
  permissions?: string[];
  action?: (context: BatchOperationContext<T>) => void | Promise<void>;
}
```

`priority` 越小越靠前。`items` 只包含当前页中被勾选的实体。

## 示例

> 此示例是在文章列表中添加一个「导出所选文章」的批量操作。

```ts
import type { ListedPost } from "@halo-dev/api-client";
import { VButton } from "@halo-dev/components";
import { definePlugin } from "@halo-dev/ui-shared";
import { markRaw } from "vue";

export default definePlugin({
  extensionPoints: {
    "post:list:batch-operation:create": () => [
      {
        priority: 10,
        component: markRaw(VButton),
        label: "导出所选文章",
        props: {
          variant: "ghost",
        },
        permissions: ["system:posts:manage"],
        action: async ({ items, refresh, clearSelection }) => {
          await exportPosts(items);
          clearSelection();
          await refresh();
        },
      },
    ],
  },
});
```

## 说明

- 扩展点 provider 会在选中项的名称集合变化时重新执行，因此返回值应基于当前 `items` 计算。实体内容刷新但选中名称未变化时不会重复执行，操作回调应使用触发时传入的 `context`。
- `context.refresh()` 用于操作完成后刷新当前列表；`context.clearSelection()` 用于清空选择。
- `permissions` 仅用于控制按钮是否展示，插件对应的后端接口仍需自行鉴权。
- `component` 必须使用 `markRaw` 包装，避免 Vue 将组件对象转换为响应式对象。推荐使用 `@halo-dev/components` 中的 `VButton`。
- provider 应保持轻量；不要在 provider 中发起不必要的网络请求，耗时任务应放到 `action` 中执行。
- 批量操作仅针对当前页已勾选的数据，不包含未加载的其他分页数据。
