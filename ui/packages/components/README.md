# @halo-dev/components

Shared Vue 3 components, icons, directives, and helpers for Halo Console, User Center, and Halo UI plugins.

## Installation

```bash
pnpm add @halo-dev/components vue vue-router
```

- `vue` (`^3.5.x`) and `vue-router` (`~5.6.1`) are peer dependencies owned by the host application.
- `@vueuse/core` is a direct dependency, so standalone ESM consumers install it automatically. Inside Halo, the IIFE build (`dist/index.iife.js`) externalizes it to the host-provided `VueUse` global through Vite `output.globals` and Halo's library externals.
- When building a Halo plugin with `@halo-dev/ui-plugin-bundler-kit`, `@halo-dev/components` is externalized and provided by the host. Do not bundle a second copy.

## Quick start

```ts
import { setComponentsLocale, vTooltip } from "@halo-dev/components";
import { createApp } from "vue";
import "@halo-dev/components/dist/style.css";

const app = createApp(App);

app.directive("tooltip", vTooltip);
setComponentsLocale("zh-CN");

app.mount("#app");
```

Only the package root (`@halo-dev/components`) and `./dist/style.css` are exported. The root entry provides the ESM build (`dist/index.es.js`) with TypeScript declarations; `dist/index.iife.js` is also published for script-tag/global use (`HaloComponents`).

## Styles and design tokens

Import the prebuilt stylesheet once at your application entry:

```ts
import "@halo-dev/components/dist/style.css";
```

The stylesheet is compiled with Tailwind CSS v4, includes Tailwind's base/preflight layer and all component styles, and consumes Halo's `--ui-*` design tokens. Halo Console and User Center include those tokens and apply `data-theme` at runtime. Standalone applications must provide them: install `@halo-dev/design-tokens` and import `@halo-dev/design-tokens/tokens.css`, set `data-theme="light"` or `data-theme="dark"` on an ancestor, or define the required `--ui-*` variables yourself.

## Locales

Built-in component text ships in `en`, `zh-CN`, `zh-TW`, and `es` (default `en`). Set the locale once during application bootstrap:

```ts
import {
  getComponentsLocale,
  resolveComponentsLocale,
  setComponentsLocale,
} from "@halo-dev/components";

setComponentsLocale("zh-CN");
getComponentsLocale(); // "zh-CN"
resolveComponentsLocale("zh-HK"); // "zh-TW"
```

- `setComponentsLocale` accepts a supported locale or a common locale tag. `zh*` resolves to `zh-CN`, except `zh-Hant`, `zh-TW`, `zh-HK`, and `zh-MO` which resolve to `zh-TW`; `es*` resolves to `es`; unknown values fall back to `en`.
- `translate(key, params?)` and `useComponentsI18n()` (`{ locale, t }`) are also exported.
- Date pickers accept a separate `locale` prop for calendar formatting. It does not change the component UI locale.

## Directives

### `vTooltip`

Register the directive globally, or locally with `directives: { tooltip: vTooltip }`:

```ts
import { vTooltip } from "@halo-dev/components";

app.directive("tooltip", vTooltip);
```

```vue
<VButton v-tooltip="'Refresh'">Refresh</VButton>
<button v-tooltip="{ content: 'Details', placement: 'bottom', delay: 200 }">
  Details
</button>
```

The directive accepts a `string` or `number` as shorthand content, a `TooltipOptions` object, or `false`/`null`/`undefined` to remove the tooltip. `label` on `VButton`, `title` (or a truncated label) on `VTag`, and similar built-in components bind the directive internally, so global registration is only needed for your own elements.

### `vClosePopper`

`vClosePopper` closes enclosing `VDropdown` instances when the element is clicked. Register it as `app.directive("close-popper", vClosePopper)` if you use it directly.

## Components and types

### Components

| Group             | Exports                                                                                                                                             |
| ----------------- | --------------------------------------------------------------------------------------------------------------------------------------------------- |
| Accordion         | `VAccordion`, `VAccordionItem`                                                                                                                      |
| Action bar        | `VActionBar`                                                                                                                                        |
| Alert             | `VAlert`                                                                                                                                            |
| Avatar            | `VAvatar`, `VAvatarGroup`                                                                                                                           |
| Badge             | `VBadge`                                                                                                                                            |
| Button            | `VButton`                                                                                                                                           |
| Card              | `VCard`                                                                                                                                             |
| Date and time     | `VDatePickerPanel`, `VDateTimePickerPanel`, `VDateRangePickerPanel`, `VDateTimeRangePickerPanel`, `VDatePickerDropdown`, `VDateRangePickerDropdown` |
| Description       | `VDescription`, `VDescriptionItem`                                                                                                                  |
| Dialog            | `VDialog`, `Dialog` (imperative API)                                                                                                                |
| Drawer            | `VDrawer`                                                                                                                                           |
| Dropdown          | `VDropdown`, `VDropdownDivider`, `VDropdownItem`, `vClosePopper`                                                                                    |
| Empty             | `VEmpty`                                                                                                                                            |
| Entity            | `VEntity`, `VEntityContainer`, `VEntityField`                                                                                                       |
| Filter            | `VFilterBar`, `VFilterBarItem`, `VFilterDropdown`, `VFilterDateRangeDropdown`, `useFilterBarEntry`                                                  |
| Header            | `VPageHeader`                                                                                                                                       |
| List toolbar      | `VListToolbar`                                                                                                                                      |
| Loading           | `VLoading`                                                                                                                                          |
| Menu              | `VMenu`, `VMenuItem`, `VMenuLabel`                                                                                                                  |
| Modal             | `VModal`                                                                                                                                            |
| Page shell        | `VPageShell`                                                                                                                                        |
| Pagination        | `VPagination`                                                                                                                                       |
| Popover           | `VPopover`                                                                                                                                          |
| Scroll area       | `VScrollArea`                                                                                                                                       |
| Segmented control | `VSegmentedControl`                                                                                                                                 |
| Skeleton          | `VSkeleton`, `VSkeletonText`                                                                                                                        |
| Space             | `VSpace`                                                                                                                                            |
| Status            | `VStatusDot`                                                                                                                                        |
| Switch            | `VSwitch`                                                                                                                                           |
| Table             | `VTable`, `createTableColumnHelper`                                                                                                                 |
| Tabs              | `VTabs`, `VTabItem`, `VTabbar`                                                                                                                      |
| Tag               | `VTag`                                                                                                                                              |
| Toast             | `Toast` (imperative API)                                                                                                                            |
| Tooltip           | `VTooltipComponent`, `vTooltip`                                                                                                                     |
| Icons             | 79 `Icon*` components from `src/icons/icons.ts`, such as `IconAddCircle`, `IconCalendar`, `IconClose`, and `IconSearch`                             |

Additional exported helpers: `getContrastRatio`, `setComponentsLocale`, `getComponentsLocale`, `resolveComponentsLocale`, `translate`, `useComponentsI18n`, `useFilterBarEntry`, `createTableColumnHelper`, and the drawer helpers `findNearestSnapIndex`, `isHorizontalPlacement`, `normalizeSnapPoints`, `resolveDrawerSize`, `resolveSnapPointSize`, `resolveSnapRelease`, and `shouldDismissOnDrag`.

Additional exported values: `AvatarGroupContextInjectionKey`, `SpaceSpacingSize`.

### Types

- Shared: `SemanticColor`
- Accordion: `VAccordionType`, `VAccordionVariant`, `VAccordionChevronPosition`, `VAccordionHeaderTag`, `VAccordionHeadingOrder`, `VAccordionClassValue`, `VAccordionClassNames`, `VAccordionContext`, `VAccordionChevron`
- Alert: `AlertType`, `AlertColor`, `AlertVariant`
- Avatar: `AvatarSize`, `AvatarProps`, `AvatarGroupProps`
- Badge: `BadgeColor`, `BadgeSize`, `BadgeVariant`
- Button: `ButtonType`, `ButtonColor`, `ButtonSize`, `ButtonShape`, `ButtonVariant`
- Date and time: `DateRangeValue`, `DatePickerWeekStart`, `DatePickerPreset`, `DatePickerDropdownMode`, `DateRangePickerDropdownMode`
- Description: `DescriptionSize`, `DescriptionLayout`, `DescriptionAlign`, `DescriptionContext`
- Dialog: `DialogType`, `DialogSize`, `DialogProps`, `DialogApi`, `DialogApiProps`, `DialogEntry`, `DialogInstance`
- Drawer: `DrawerProps`, `DrawerPlacement`, `DrawerSnapPoint`, `DrawerSnapEntry`, `DragDismissOptions`, `SnapReleaseOptions`, `SnapReleaseResult`
- Dropdown: `VDropdownPlacement`
- Empty: `EmptySize`
- Filter: `FilterDropdownValue`, `FilterDropdownVariant`, `FilterDropdownOption`, `FilterDropdownOptionSlotProps`, `FilterDropdownGroup`, `FilterDropdownItem`, `FilterBarMode`, `FilterBarSpacing`, `FilterBarEntry`, `FilterBarPanelContext`, `FilterBarPanelRenderer`
- List toolbar: `ListToolbarAction`
- Popover: `VPopoverPlacement`
- Scroll area: `VScrollAreaType`, `VScrollAreaOrientation`, `VScrollAreaClassValue`
- Segmented control: `SegmentedControlValue`, `SegmentedControlOrientation`, `SegmentedControlSize`, `SegmentedControlItemAlign`, `SegmentedControlOption`
- Skeleton: `SkeletonShape`, `SkeletonAnimation`, `SkeletonSize`
- Space: `SpaceSpacing`, `SpaceDirection`, `SpaceAlign`, `SpaceJustify`, `SpaceGap`, `SpaceSpacingValue`
- Status: `StatusDotState`
- Table: `TableColumn`, `TableCellSlotProps`, `TableHeaderSlotProps`, `TableExpandedSlotProps`, `TableVirtualizeOptions`, `TableHeaderMenuLabels`, `TableUi`, `TableColumnMeta`, `VTableFeatures`, plus `ColumnPinningState`, `ColumnSizingState`, `ColumnVisibilityState`, `ExpandedState`, `RowSelectionState`, and `SortingState` re-exported from `@tanstack/vue-table`
- Tabs: `TabsVariant`, `TabsType` (deprecated), `TabsDirection`, `TabsSize`, `TabsItemAlign`, `TabbarItem`
- Tag: `TagTheme`, `TagColor`, `TagSize`, `TagVariant`
- Toast: `ToastProps`, `ToastType`, `ToastStatus`, `ToastActionOptions`, `ToastApi`, `ToastApiProps`, `ToastEntry`, `ToastInstance`, `ToastPromiseOptions`, `ToastPromiseState`
- Tooltip: `TooltipOptions`, `TooltipContent`, `TooltipTheme`, `TooltipPlacement`, `TooltipTrigger`, `TooltipDelayOptions`
- Locales: `ComponentsLocale`

## Controlled and uncontrolled state

Pass the controlled prop (usually with `v-model`) when the parent owns the state. Some components have no internal state and require `v-model` for changes to persist; others keep internal state when the controlled prop is omitted. Update events are still emitted in both cases.

| Component                                         | Controlled                                                                                 | Uncontrolled / omitted behavior                                                                                                                                                                         |
| ------------------------------------------------- | ------------------------------------------------------------------------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `VAccordion`                                      | `modelValue` (`v-model`)                                                                   | `defaultValue`; emits `update:modelValue`                                                                                                                                                               |
| `VTable`                                          | `sorting`, `rowSelection`, `expanded`, `columnVisibility`, `columnSizing`, `columnPinning` | Each omitted prop uses internal state; emits the corresponding `update:*` event                                                                                                                         |
| `VSwitch`                                         | `modelValue` (`v-model`)                                                                   | No internal state; defaults to `false`. Emits `update:modelValue` and `change`, so bind `v-model` for changes to persist                                                                                |
| `VTabs`, `VTabbar`                                | `activeId` (`v-model:active-id`)                                                           | No internal state. Missing or invalid `activeId` computes a fallback to the first enabled item and emits `update:activeId`; bind `v-model:active-id` for selection to persist                           |
| `VPagination`                                     | `page`, `size` (`v-model:page`, `v-model:size`)                                            | No internal state; defaults to `page=1`, `size=10`. Emits `update:page`, `update:size`, and `change`, and clamps invalid or out-of-range values by emitting corrected values                            |
| `VSegmentedControl`                               | `modelValue` (`v-model`, required)                                                         | No internal state; emits `update:modelValue` and `change`                                                                                                                                               |
| `VTag`                                            | `checked` (`v-model:checked`, when `checkable`)                                            | `defaultChecked`; emits `update:checked` and `change`                                                                                                                                                   |
| `VFilterDropdown`                                 | `modelValue` (`v-model`)                                                                   | No internal selection state. Emits `update:modelValue` and `select`; panel open state is internal                                                                                                       |
| `VFilterDateRangeDropdown`                        | `modelValue` (`v-model`)                                                                   | No internal selection state. Emits `update:modelValue`; panel open state is internal and `clear()` is exposed                                                                                           |
| `VPopover`                                        | `open` (`v-model:open`)                                                                    | Internal open state; emits `update:open`. Exposes `show()` and `hide()`                                                                                                                                 |
| `VDropdown`                                       | `shown` (`v-model:shown`)                                                                  | Internal open state; emits `update:shown`. Exposes `show()` and `hide()`; use `triggers: []` for programmatic-only control                                                                              |
| `VTooltipComponent`                               | `shown` (`v-model:shown`)                                                                  | Internal open state; emits `update:shown`. Exposes `show()` and `hide()`                                                                                                                                |
| `VModal`                                          | `visible` (`v-model:visible`)                                                              | When omitted, opens on mount and manages its own state; emits `update:visible` and `close`                                                                                                              |
| `VDrawer`                                         | `visible` (`v-model:visible`), `snapPoint` (`v-model:snap-point`)                          | `defaultVisible` (`false`) and `defaultSnapPoint` (largest snap point by default)                                                                                                                       |
| `VDialog`                                         | `visible` (`v-model:visible`, default `false`)                                             | No uncontrolled open prop; use the imperative `Dialog(...)` API for manager-owned dialogs                                                                                                               |
| `VDatePickerDropdown`, `VDateRangePickerDropdown` | `modelValue` (`v-model`), optional `open` (`v-model:open`)                                 | If `open` is omitted, open state is internal and `update:open` is emitted. Selection is controlled through `modelValue` (only an intermediate draft is internal) and emits `update:modelValue`/`select` |

Overlay state prop names differ intentionally: `VPopover` and date pickers use `open`, while `VDropdown` and `VTooltipComponent` use `shown`. Bind the matching `v-model:*` argument to keep parent state authoritative.

## Deprecated props (until 2.31)

The following aliases are kept for compatibility until 2.31 and emit a one-time console warning (deduplicated per component and usage). Migrate to the replacement before 2.31:

| Component          | Deprecated                             | Replacement                         |
| ------------------ | -------------------------------------- | ----------------------------------- |
| `VButton`          | `type`                                 | `color`                             |
| `VButton`          | `circle`                               | `shape="circle"`                    |
| `VButton`          | `ghost`                                | `variant="ghost"`                   |
| `VButton`          | `color="secondary"`, `color="default"` | `color="neutral"`                   |
| `VAlert`           | `type`                                 | `color`                             |
| `VAlert`           | `color="error"`, `color="default"`     | `color="danger"`, `color="neutral"` |
| `VTag`             | `theme`                                | `color`                             |
| `VTag`             | `styles`                               | Native `style` attribute or `color` |
| `VTag`             | `color="secondary"`, `color="default"` | `color="neutral"`                   |
| `VTabs`, `VTabbar` | `type` (and `TabsType`)                | `variant` (and `TabsVariant`)       |

## floating-vue compatibility

Halo 2.28 replaces floating-vue with Reka UI internally. `floating-vue` is not a dependency and does not need to be installed or registered.

- `VTooltipComponent` keeps the floating-vue-style API for `theme`, `placement`, `distance`, `skidding`, `delay`, `popperClass`, `container`, `boundary`, `disabled`, `shown`, `arrow`, `ariaId`, and `strategy`. Compatibility props `triggers`, `showTriggers`, `hideTriggers`, `popperTriggers`, `autoHide`, `handleResize`, `instantMove`, `eagerMount`, and `disposeTimeout` are accepted but do not change Reka's hover/focus behavior. Reka tooltips are not click-only overlays; use `VPopover` for click-triggered or interactive content.
- `vTooltip` supports floating-vue-style directives including `content`, `html`, `theme`, `placement`, modifiers (`v-tooltip.bottom-start`, etc.), `distance`, `skidding`, `delay`, `triggers`, `showTriggers`, `hideTriggers`, `disabled`, `shown`, `container` (`false` portals to the reference's parent), `boundary`, `strategy`, `popperClass`, `ariaId`, `arrow`, `loadingContent`, and function content. Options such as `popperTriggers`, `autoHide`, `handleResize`, `instantMove`, `eagerMount`, `positioningDisabled`, and `overflowPadding` are accepted in `TooltipOptions` but have no effect.
- `VDropdown` supports `shown`, `triggers` (click is currently the only supported trigger; an empty array keeps the menu programmatic-only), `autoHide`, `placement`, `distance`, `popperClass`, `arrow`, and `unmountOnHide`. `popperTriggers` is accepted for compatibility; `disposeTimeout` is deprecated in favor of `unmountOnHide` and has no effect.
- Compatibility class names (`v-popper__popper`, `v-popper__inner`, `v-popper--theme-*`, and `v-popper--has-tooltip` on directive targets) and the `vClosePopper` directive are preserved for existing styles and templates.
- The floating-vue `VPopper` component and internal popper plugins are not provided. This is an API-level compatibility layer, not a full drop-in replacement.

## Date picker dropdown trigger

`VDatePickerDropdown` and `VDateRangePickerDropdown` render no trigger element themselves. You must provide the `#trigger` slot; it receives `{ open, show, hide }`. Without `#trigger`, there is no trigger to open the dropdown from the UI.

```vue
<script setup lang="ts">
import { VButton, VDatePickerDropdown } from "@halo-dev/components";
import { ref } from "vue";

const date = ref<string>();
</script>

<template>
  <VDatePickerDropdown v-model="date">
    <template #trigger="{ open }">
      <VButton variant="outline" :color="open ? 'primary' : 'neutral'">
        {{ date ?? "Select date" }}
      </VButton>
    </template>
  </VDatePickerDropdown>
</template>
```

`VDatePickerDropdown` uses `mode="date"` (default, `YYYY-MM-DD`) or `mode="datetime"` (`YYYY-MM-DDTHH:mm`). `VDateRangePickerDropdown` uses `mode="date-range"` (default) or `mode="datetime-range"`, with `modelValue` shaped as `{ start?: string; end?: string }`. The panel components (`VDatePickerPanel`, etc.) and `VFilterDateRangeDropdown` render their own UI and do not require `#trigger`.

## SSR and Teleport

- The root entry has no top-level DOM access and can be imported in Node (verified by the ESM smoke test). Components still rely on browser APIs when mounted or invoked: `VDrawer` guards its initial viewport read and measures the viewport in `onMounted`; `vTooltip` creates its directive host on first mount; and `Dialog(...)` / `Toast` attach hosts to `document.body` only when called.
- Avoid rendering open portals during SSR or hydration. Guard client-only overlays with a mounted check or your framework's client-only wrapper, and make sure string portal targets exist when portal content renders.
- Portal targets:
  - `VPopover`, `VDropdown`, and `VDialog` portal through Reka UI to `document.body` by default.
  - `VTooltipComponent` portals to `container` when provided, otherwise `document.body`; `vTooltip` uses `options.container` (`false` targets the reference element's parent).
  - `VDrawer` teleports to `document.body` by default (`mountToBody: true`). Set `mountToBody: false` to render inline.
  - `VModal` renders inline by default (`mountToBody: false`). Set `mountToBody: true` to teleport to `document.body`.
  - `VActionBar` teleports to `teleportTo` (default `"body"`) after it has been opened on the client. `VListToolbar` forwards `actionBarTeleportTo` to it.
- Because overlay content is teleported, scoped styles from a parent component do not reach it. Use global styles or the exposed class hooks: `VPopover` `contentClass`; `VDropdown` `popperClass`; `VTooltipComponent` and `vTooltip` `popperClass`; `VModal` `bodyClass`; `VDrawer` `bodyClass` and `contentClass`.
- The imperative `Dialog(...)` manager and `Toast` create and attach DOM hosts at call time and must only be called in the browser.

## Development

```bash
pnpm -C ui/packages/components build
pnpm -C ui/packages/components test:unit
pnpm -C ui/packages/components typecheck
pnpm -C ui/packages/components storybook
```
