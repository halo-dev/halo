# Console 组件介绍

目前 Console 的组件包含基础组件（`@halo-dev/components`）和 Console 端的业务组件，这两种组件都可以在插件中使用。

## 业务组件

### AnnotationsForm

此组件用于为自定义模型设置 annotations 数据，同时支持自定义 key / value 和自定义表单，表单定义方式可以参考：<https://docs.halo.run/developer-guide/annotations-form>

使用方式：

```vue
<script setup lang="ts">
const formState = ref({
  metadata: {
    annotations: {}
  }
})

const annotationsFormRef = ref();

async function handleSubmit () {
  await annotationsFormRef.value?.handleSubmit();

  const { customAnnotations, annotations, customFormInvalid, specFormInvalid } =
    annotationsFormRef.value || {};

  // AnnotationsForm 中的表单校验失败时，不提交数据
  if (customFormInvalid || specFormInvalid) {
    return;
  }

  // 合并数据，此对象即可最终设置给模型的 metadata.annotations
  const annotations = {
    ...annotations,
    ...customAnnotations,
  }
}
</script>

<template>
  <AnnotationsForm
    ref="annotationsFormRef"
    :value="formState.metadata.annotations"
    kind="Post"
    group="content.halo.run"
  />
</template>
```

其中，kind 和 group 为必填项，分别表示模型的 kind 和 group。

### VListToolbar

`VListToolbar` 封装了 Console 列表页工具栏的通用布局：左侧全选和搜索，右侧筛选和刷新。宽屏下批量操作显示为按钮，窄屏下自动收进「更多操作」菜单，因此工具栏始终只有一行。

```vue
<script setup lang="ts">
import { VListToolbar, type ListToolbarAction } from "@halo-dev/components";

const batchActions: ListToolbarAction[] = [
  {
    label: "Publish",
    onClick: handlePublishInBatch,
  },
  {
    label: "Delete",
    color: "danger",
    onClick: handleDeleteInBatch,
  },
];
</script>

<template>
  <VListToolbar
    selectable
    :selected-count="selectedNames.length"
    :item-count="items.length"
    :batch-actions="batchActions"
    :refreshing="isFetching"
    @select-all-change="handleSelectAllChange"
    @refresh="refreshList"
    @clear-filters="resetAllFilters"
  >
    <template #search>
      <!-- 替换为当前项目的搜索框 -->
      <input v-model="keyword" type="search" />
    </template>
    <template #filters>
      <VFilterDropdown
        v-model="selectedStatus"
        label="Status"
        show-clear-option
        clear-label="All"
        :options="statusOptions"
      />
    </template>
  </VListToolbar>
</template>
```

`filters` 插槽中的筛选组件会自动包在 `VFilterBar` 中。默认在窄屏下收起为统一的筛选面板，可以通过 `:filter-collapsible="false"` 关闭自动收起，或者通过 `filter-label`、`filter-panel-width` 调整筛选面板。需要完全自定义工具栏时，可以使用 `search`、`batch-actions`、`filters`、`actions` 和 `selection` 插槽自行组合。

### VFilterBar

`VFilterBar` 可以脱离 `VListToolbar` 单独使用，适合非 `VCard` 工具栏或自定义布局：

```vue
<VFilterBar collapsible @clear="resetAllFilters">
  <VFilterDropdown v-model="selectedStatus" label="Status" />
  <VFilterDropdown v-model="selectedSort" label="Sort" />
</VFilterBar>
```

默认的 `toolbar` 模式会在窄屏下隐藏独立筛选下拉框，改为统一的筛选面板。需要始终平铺筛选并允许换行时，使用 `mode="inline"`：

```vue
<VFilterBar mode="inline" @clear="resetAllFilters">
  <VFilterDropdown v-model="selectedStatus" label="Status" />
  <VFilterDateRangeDropdown v-model="createdAt" label="Created at" />
</VFilterBar>
```

`VFilterBar` 的清除按钮、外部筛选状态、间距和清除插槽在两种模式下保持一致。`VFilterDropdown` 和 `VFilterDateRangeDropdown` 会自动注册到统一面板，并统一使用紧凑 trigger 样式，因此它们的 `variant` 只在独立使用时生效。

#### 自定义筛选

业务方自己封装的筛选控件可以使用 `VFilterBarItem` 接入统一的布局、清除按钮和窄屏面板。默认插槽是宽屏下显示的 trigger，`panel` 插槽是窄屏统一面板中打开后的内容：

```vue
<VFilterBar>
  <VFilterBarItem
    label="Category"
    :active="!!category"
    :summary="categoryLabel"
    @clear="category = undefined"
  >
    <CategoryFilter v-model="category" />
    <template #panel="{ close }">
      <CategoryFilterPanel v-model="category" @select="close" />
    </template>
  </VFilterBarItem>
</VFilterBar>
```

`panel` 插槽不是必需的。没有 `panel` 插槽的自定义筛选仍会参与 `hasFilters` 和清除逻辑，但不会出现在窄屏统一面板中；在 `toolbar` 模式下它的 trigger 也会随内联区域一起隐藏。因此 `toolbar` 模式应始终提供 `panel` 插槽，只有 `mode="inline"` 或始终可见的场景可以省略。`panel` 插槽提供的 `close` 用于从当前筛选内容返回筛选列表。

如果自定义筛选组件的 trigger 和面板不在同一个模板层级，或者需要把注册逻辑封装在组件内部，可以直接使用 `useFilterBarEntry`：

```vue
<script setup lang="ts">
import { h } from "vue";
import {
  useFilterBarEntry,
  type FilterBarPanelContext,
} from "@halo-dev/components";

const props = defineProps<{
  modelValue?: string;
}>();

const emit = defineEmits<{
  (event: "update:modelValue", value?: string): void;
}>();

useFilterBarEntry({
  getLabel: () => "Category",
  isActive: () => !!props.modelValue,
  getSummary: () => props.modelValue,
  clear: () => emit("update:modelValue", undefined),
  renderPanel: ({ close }: FilterBarPanelContext) =>
    h(CategoryFilterPanel, {
      modelValue: props.modelValue,
      onSelect: close,
      "onUpdate:modelValue": (value?: string) =>
        emit("update:modelValue", value),
    }),
});
</script>
```

`getSummary` 是可选字段，适合在统一面板的筛选行中显示当前选中值；如果不需要显示摘要，可以省略。
