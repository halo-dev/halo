<script setup lang="ts">
import {
  VDropdown,
  VSegmentedControl,
  type SegmentedControlOption,
} from "@halo-dev/components";
import { computed, markRaw, shallowRef } from "vue";
import MdiArrowDown from "~icons/mdi/arrow-down";
import MdiArrowExpandHorizontal from "~icons/mdi/arrow-expand-horizontal";
import MdiArrowLeft from "~icons/mdi/arrow-left";
import MdiArrowRight from "~icons/mdi/arrow-right";
import MdiArrowUp from "~icons/mdi/arrow-up";
import MdiContentCopy from "~icons/mdi/content-copy";
import MdiContentDuplicate from "~icons/mdi/content-duplicate";
import MdiEraser from "~icons/mdi/eraser";
import MdiFormatAlignCenter from "~icons/mdi/format-align-center";
import MdiFormatAlignLeft from "~icons/mdi/format-align-left";
import MdiFormatAlignRight from "~icons/mdi/format-align-right";
import MdiFormatColorFill from "~icons/mdi/format-color-fill";
import MdiFormatHeaderPound from "~icons/mdi/format-header-pound";
import MdiFormatVerticalAlignBottom from "~icons/mdi/format-vertical-align-bottom";
import MdiFormatVerticalAlignCenter from "~icons/mdi/format-vertical-align-center";
import MdiFormatVerticalAlignTop from "~icons/mdi/format-vertical-align-top";
import MdiTableColumn from "~icons/mdi/table-column";
import MdiTableColumnPlusAfter from "~icons/mdi/table-column-plus-after";
import MdiTableColumnPlusBefore from "~icons/mdi/table-column-plus-before";
import MdiTableMergeCells from "~icons/mdi/table-merge-cells";
import MdiTableRow from "~icons/mdi/table-row";
import MdiTableRowPlusAfter from "~icons/mdi/table-row-plus-after";
import MdiTableRowPlusBefore from "~icons/mdi/table-row-plus-before";
import MdiTableSplitCell from "~icons/mdi/table-split-cell";
import MingcuteDelete2Line from "@/components/icon/MingcuteDelete2Line.vue";
import { i18n } from "@/locales";
import type { Editor } from "@/tiptap";
import TableMenuButton from "./TableMenuButton.vue";
import { useTableCommands } from "./useTableCommands";

const props = defineProps<{
  editor: Editor;
}>();

const {
  layoutMode,
  horizontalAlign,
  verticalAlign,
  backgroundColor,
  rowHeight,
  isHeaderRow,
  isHeaderColumn,
  hasCellFormatting,
  can,
} = useTableCommands(props.editor);
type MenuKey = "width" | "row" | "column" | "format";
const openMenu = shallowRef<MenuKey | null>(null);
const widthModeLabel = computed(() =>
  i18n.global.t(
    layoutMode.value === "auto"
      ? "editor.menus.table.fit_to_width"
      : "editor.menus.table.fixed_layout"
  )
);
const headerRowLabel = computed(() =>
  i18n.global.t(
    isHeaderRow.value
      ? "editor.menus.table.unset_header_row"
      : "editor.menus.table.set_header_row"
  )
);
const headerColumnLabel = computed(() =>
  i18n.global.t(
    isHeaderColumn.value
      ? "editor.menus.table.unset_header_column"
      : "editor.menus.table.set_header_column"
  )
);
const widthMenuShown = menuVisibility("width");
const rowMenuShown = menuVisibility("row");
const columnMenuShown = menuVisibility("column");
const formatMenuShown = menuVisibility("format");
const tableMenuPopperClass = "table-menu-popper";

const backgroundColors = [
  { label: "transparent", value: null },
  { label: "gray", value: "#f3f4f6" }, // design-token-allow
  { label: "red", value: "#fee2e2" }, // design-token-allow
  { label: "orange", value: "#ffedd5" }, // design-token-allow
  { label: "yellow", value: "#fef9c3" }, // design-token-allow
  { label: "green", value: "#dcfce7" }, // design-token-allow
  { label: "blue", value: "#dbeafe" }, // design-token-allow
  { label: "purple", value: "#f3e8ff" }, // design-token-allow
] as const;

type HorizontalAlign = "left" | "center" | "right";
type VerticalAlign = "top" | "middle" | "bottom";
type RowHeightValue = "auto" | number;

const rowHeightOptions = [null, 40, 60, 80, 120] as const;

function rowHeightLabel(height: (typeof rowHeightOptions)[number]) {
  return height === null
    ? i18n.global.t("editor.menus.table.row_height_auto")
    : `${height}px`;
}

const horizontalAlignOptions = computed<
  SegmentedControlOption<HorizontalAlign>[]
>(() => [
  {
    value: "left",
    icon: markRaw(MdiFormatAlignLeft),
    ariaLabel: i18n.global.t("editor.menus.table.align_left"),
  },
  {
    value: "center",
    icon: markRaw(MdiFormatAlignCenter),
    ariaLabel: i18n.global.t("editor.menus.table.align_center"),
  },
  {
    value: "right",
    icon: markRaw(MdiFormatAlignRight),
    ariaLabel: i18n.global.t("editor.menus.table.align_right"),
  },
]);

const verticalAlignOptions = computed<SegmentedControlOption<VerticalAlign>[]>(
  () => [
    {
      value: "top",
      icon: markRaw(MdiFormatVerticalAlignTop),
      ariaLabel: i18n.global.t("editor.menus.table.vertical_top"),
    },
    {
      value: "middle",
      icon: markRaw(MdiFormatVerticalAlignCenter),
      ariaLabel: i18n.global.t("editor.menus.table.vertical_middle"),
    },
    {
      value: "bottom",
      icon: markRaw(MdiFormatVerticalAlignBottom),
      ariaLabel: i18n.global.t("editor.menus.table.vertical_bottom"),
    },
  ]
);

const rowHeightControlOptions = computed<
  SegmentedControlOption<RowHeightValue>[]
>(() =>
  rowHeightOptions.map((height): SegmentedControlOption<RowHeightValue> => ({
    value: height === null ? "auto" : height,
    label: rowHeightLabel(height),
  }))
);

function command(action: () => boolean) {
  action();
  openMenu.value = null;
  props.editor.commands.focus();
}

function setCellAlign(alignment: HorizontalAlign) {
  props.editor.chain().focus().setCellAttribute("align", alignment).run();
  openMenu.value = null;
}

const horizontalAlignValue = computed<HorizontalAlign>({
  get: () => horizontalAlign.value ?? "left",
  set: setCellAlign,
});

const verticalAlignValue = computed<VerticalAlign>({
  get: () => verticalAlign.value ?? "top",
  set: (value) => {
    command(() => props.editor.commands.setTableCellVerticalAlign(value));
  },
});

const rowHeightValue = computed<RowHeightValue>({
  get: () => rowHeight.value ?? "auto",
  set: (value) => {
    command(() =>
      props.editor.commands.setTableRowHeight(value === "auto" ? null : value)
    );
  },
});

function menuVisibility(menu: MenuKey) {
  return computed({
    get: () => openMenu.value === menu,
    set: (shown: boolean) => {
      if (shown) {
        openMenu.value = menu;
      } else if (openMenu.value === menu) {
        openMenu.value = null;
      }
    },
  });
}

function colorLabel(color: (typeof backgroundColors)[number]) {
  return i18n.global.t(`editor.menus.table.color_${color.label}`);
}
</script>

<template>
  <div
    class="table-bubble-menu flex items-center gap-0 whitespace-nowrap"
    role="toolbar"
    :aria-label="i18n.global.t('editor.menus.table.title')"
  >
    <VDropdown
      v-model:shown="widthMenuShown"
      class="table-toolbar-dropdown inline-flex flex-none"
      :triggers="['click']"
      :distance="10"
      placement="bottom-start"
      :popper-class="tableMenuPopperClass"
    >
      <TableMenuButton
        variant="toolbar-label"
        :label="widthModeLabel"
        :icon="MdiArrowExpandHorizontal"
        has-popup
        :expanded="widthMenuShown"
      />
      <template #popper>
        <div
          class="table-menu-panel flex w-[12.5rem] max-w-[calc(100vw-2rem)] flex-col gap-0.5 p-1.5"
          role="group"
          :aria-label="i18n.global.t('editor.menus.table.fit_to_width')"
        >
          <TableMenuButton
            :label="i18n.global.t('editor.menus.table.fit_to_width')"
            :active="layoutMode === 'auto'"
            :icon="MdiArrowExpandHorizontal"
            @activate="command(() => editor.commands.fitTableToWidth())"
          />
          <TableMenuButton
            :label="i18n.global.t('editor.menus.table.fixed_layout')"
            :active="layoutMode === 'fixed'"
            :icon="MdiTableColumn"
            @activate="command(() => editor.commands.setTableLayout('fixed'))"
          />
        </div>
      </template>
    </VDropdown>

    <span
      class="table-toolbar-divider mx-[0.1875rem] h-5 w-px flex-none max-[480px]:mx-[0.0625rem]"
      aria-hidden="true"
    />

    <VDropdown
      v-model:shown="rowMenuShown"
      class="table-toolbar-compact table-toolbar-dropdown inline-flex flex-none"
      :triggers="['click']"
      :distance="10"
      placement="bottom-start"
      :popper-class="tableMenuPopperClass"
    >
      <TableMenuButton
        variant="toolbar-label"
        hide-label-on-mobile
        :label="i18n.global.t('editor.menus.table.row')"
        :icon="MdiTableRow"
        has-popup
        :expanded="rowMenuShown"
      />
      <template #popper>
        <div
          class="table-menu-panel flex w-[19rem] max-w-[calc(100vw-2rem)] flex-col gap-0.5 p-1.5"
          role="group"
          :aria-label="i18n.global.t('editor.menus.table.row')"
        >
          <TableMenuButton
            :label="i18n.global.t('editor.menus.table.add_row_before')"
            :icon="MdiTableRowPlusBefore"
            :disabled="!can.addRowBefore.value"
            @activate="command(() => editor.commands.addRowBefore())"
          />
          <TableMenuButton
            :label="i18n.global.t('editor.menus.table.add_row_after')"
            :icon="MdiTableRowPlusAfter"
            :disabled="!can.addRowAfter.value"
            @activate="command(() => editor.commands.addRowAfter())"
          />
          <TableMenuButton
            :label="i18n.global.t('editor.menus.table.duplicate_row')"
            :icon="MdiContentDuplicate"
            :disabled="!can.duplicateRow.value"
            @activate="command(() => editor.commands.duplicateTableRow())"
          />
          <div class="table-menu-divider mx-1.5 my-1 h-px border-b" />
          <TableMenuButton
            :label="i18n.global.t('editor.menus.table.move_row_up')"
            :icon="MdiArrowUp"
            :disabled="!can.moveRowUp.value"
            @activate="command(() => editor.commands.moveTableRow(-1))"
          />
          <TableMenuButton
            :label="i18n.global.t('editor.menus.table.move_row_down')"
            :icon="MdiArrowDown"
            :disabled="!can.moveRowDown.value"
            @activate="command(() => editor.commands.moveTableRow(1))"
          />
          <TableMenuButton
            :label="i18n.global.t('editor.menus.table.clear_row')"
            :icon="MdiEraser"
            :disabled="!can.clearRow.value"
            @activate="command(() => editor.commands.clearSelectedTableRow())"
          />
          <TableMenuButton
            :label="headerRowLabel"
            :icon="MdiFormatHeaderPound"
            :active="isHeaderRow"
            :disabled="!can.toggleHeaderRow.value"
            @activate="command(() => editor.commands.toggleHeaderRow())"
          />
          <div
            class="table-menu-section flex flex-col gap-2 border-b px-1.5 pt-2 pb-2.5"
          >
            <span
              class="table-menu-section-label text-[0.6875rem] leading-4 font-semibold tracking-[0.02em]"
            >
              {{ i18n.global.t("editor.menus.table.row_height") }}
            </span>
            <VSegmentedControl
              v-model="rowHeightValue"
              block
              size="sm"
              :aria-label="i18n.global.t('editor.menus.table.row_height')"
              :options="rowHeightControlOptions"
            />
          </div>
          <TableMenuButton
            :label="i18n.global.t('editor.menus.table.delete_row')"
            :icon="MingcuteDelete2Line"
            :disabled="!can.deleteRow.value"
            @activate="command(() => editor.commands.deleteRow())"
          />
        </div>
      </template>
    </VDropdown>

    <VDropdown
      v-model:shown="columnMenuShown"
      class="table-toolbar-compact table-toolbar-dropdown inline-flex flex-none"
      :triggers="['click']"
      :distance="10"
      placement="bottom-start"
      :popper-class="tableMenuPopperClass"
    >
      <TableMenuButton
        variant="toolbar-label"
        hide-label-on-mobile
        :label="i18n.global.t('editor.menus.table.column')"
        :icon="MdiTableColumn"
        has-popup
        :expanded="columnMenuShown"
      />
      <template #popper>
        <div
          class="table-menu-panel flex w-[14.5rem] max-w-[calc(100vw-2rem)] flex-col gap-0.5 p-1.5"
          role="group"
          :aria-label="i18n.global.t('editor.menus.table.column')"
        >
          <TableMenuButton
            :label="i18n.global.t('editor.menus.table.add_column_before')"
            :icon="MdiTableColumnPlusBefore"
            :disabled="!can.addColumnBefore.value"
            @activate="command(() => editor.commands.addColumnBefore())"
          />
          <TableMenuButton
            :label="i18n.global.t('editor.menus.table.add_column_after')"
            :icon="MdiTableColumnPlusAfter"
            :disabled="!can.addColumnAfter.value"
            @activate="command(() => editor.commands.addColumnAfter())"
          />
          <TableMenuButton
            :label="i18n.global.t('editor.menus.table.duplicate_column')"
            :icon="MdiContentDuplicate"
            :disabled="!can.duplicateColumn.value"
            @activate="command(() => editor.commands.duplicateTableColumn())"
          />
          <div class="table-menu-divider mx-1.5 my-1 h-px border-b" />
          <TableMenuButton
            :label="i18n.global.t('editor.menus.table.move_column_left')"
            :icon="MdiArrowLeft"
            :disabled="!can.moveColumnLeft.value"
            @activate="command(() => editor.commands.moveTableColumn(-1))"
          />
          <TableMenuButton
            :label="i18n.global.t('editor.menus.table.move_column_right')"
            :icon="MdiArrowRight"
            :disabled="!can.moveColumnRight.value"
            @activate="command(() => editor.commands.moveTableColumn(1))"
          />
          <TableMenuButton
            :label="i18n.global.t('editor.menus.table.clear_column')"
            :icon="MdiEraser"
            :disabled="!can.clearColumn.value"
            @activate="
              command(() => editor.commands.clearSelectedTableColumn())
            "
          />
          <TableMenuButton
            :label="headerColumnLabel"
            :icon="MdiFormatHeaderPound"
            :active="isHeaderColumn"
            :disabled="!can.toggleHeaderColumn.value"
            @activate="command(() => editor.commands.toggleHeaderColumn())"
          />
          <TableMenuButton
            :label="i18n.global.t('editor.menus.table.delete_column')"
            :icon="MingcuteDelete2Line"
            :disabled="!can.deleteColumn.value"
            @activate="command(() => editor.commands.deleteColumn())"
          />
        </div>
      </template>
    </VDropdown>

    <TableMenuButton
      v-if="can.mergeCells.value"
      variant="toolbar-label"
      :label="i18n.global.t('editor.menus.table.merge_cells')"
      :icon="MdiTableMergeCells"
      @activate="command(() => editor.commands.mergeCells())"
    />
    <TableMenuButton
      v-if="can.splitCell.value"
      variant="toolbar-label"
      :label="i18n.global.t('editor.menus.table.split_cell')"
      :icon="MdiTableSplitCell"
      @activate="command(() => editor.commands.splitCell())"
    />

    <VDropdown
      v-model:shown="formatMenuShown"
      class="table-toolbar-compact table-toolbar-dropdown inline-flex flex-none"
      :triggers="['click']"
      :distance="10"
      placement="bottom-start"
      :popper-class="tableMenuPopperClass"
    >
      <TableMenuButton
        variant="toolbar-label"
        hide-label-on-mobile
        :label="i18n.global.t('editor.menus.table.format')"
        :icon="MdiFormatColorFill"
        :active="hasCellFormatting"
        has-popup
        :expanded="formatMenuShown"
      />
      <template #popper>
        <div
          class="table-menu-panel flex w-[16.25rem] max-w-[calc(100vw-2rem)] flex-col gap-0.5 p-1.5"
          role="group"
          :aria-label="i18n.global.t('editor.menus.table.format')"
        >
          <div
            class="table-menu-section flex flex-col gap-2 border-b px-1.5 pt-2 pb-2.5"
          >
            <span
              class="table-menu-section-label text-[0.6875rem] leading-4 font-semibold tracking-[0.02em]"
            >
              {{ i18n.global.t("editor.menus.table.horizontal_align") }}
            </span>
            <VSegmentedControl
              v-model="horizontalAlignValue"
              block
              size="sm"
              :aria-label="i18n.global.t('editor.menus.table.horizontal_align')"
              :options="horizontalAlignOptions"
            />
          </div>
          <div
            class="table-menu-section flex flex-col gap-2 border-b px-1.5 pt-2 pb-2.5"
          >
            <span
              class="table-menu-section-label text-[0.6875rem] leading-4 font-semibold tracking-[0.02em]"
            >
              {{ i18n.global.t("editor.menus.table.vertical_align") }}
            </span>
            <VSegmentedControl
              v-model="verticalAlignValue"
              block
              size="sm"
              :aria-label="i18n.global.t('editor.menus.table.vertical_align')"
              :options="verticalAlignOptions"
            />
          </div>
          <div
            class="table-menu-section flex flex-col gap-2 border-b px-1.5 pt-2 pb-2.5"
          >
            <span
              class="table-menu-section-label text-[0.6875rem] leading-4 font-semibold tracking-[0.02em]"
            >
              {{ i18n.global.t("editor.menus.table.background") }}
            </span>
            <div class="table-color-grid grid grid-cols-8 gap-2">
              <button
                v-for="color in backgroundColors"
                :key="color.label"
                type="button"
                class="table-color-swatch size-6 rounded-md border transition-[box-shadow,translate] duration-[120ms,120ms] hover:-translate-y-px focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 motion-reduce:transition-none"
                :class="{
                  'table-color-swatch-active': backgroundColor === color.value,
                }"
                :style="{ backgroundColor: color.value ?? 'transparent' }"
                :aria-label="colorLabel(color)"
                :aria-pressed="backgroundColor === color.value"
                :title="colorLabel(color)"
                @click="
                  command(() =>
                    editor.commands.setTableCellBackground(color.value)
                  )
                "
              />
            </div>
          </div>
          <TableMenuButton
            :label="i18n.global.t('editor.menus.table.clear_formatting')"
            :icon="MdiEraser"
            :disabled="!hasCellFormatting || !can.clearFormatting.value"
            @activate="
              command(() => editor.commands.clearTableCellFormatting())
            "
          />
        </div>
      </template>
    </VDropdown>

    <span
      class="table-toolbar-divider mx-[0.1875rem] h-5 w-px flex-none max-[480px]:mx-[0.0625rem]"
      aria-hidden="true"
    />

    <TableMenuButton
      variant="toolbar"
      :label="i18n.global.t('editor.menus.table.copy_table')"
      :icon="MdiContentCopy"
      @activate="command(() => editor.commands.copyTable())"
    />
    <TableMenuButton
      variant="toolbar"
      :label="i18n.global.t('editor.menus.table.delete_table')"
      :icon="MingcuteDelete2Line"
      @activate="command(() => editor.commands.deleteTable())"
    />
  </div>
</template>

<style scoped>
.table-toolbar-divider {
  background: var(--ui-color-border);
}

.table-menu-divider,
.table-menu-section {
  border-color: var(--ui-color-border);
}

.table-menu-section-label {
  color: var(--ui-color-foreground-muted);
}

.table-color-swatch {
  border-color: var(--ui-color-border);
}

.table-color-swatch-active {
  box-shadow:
    0 0 0 2px var(--ui-color-surface-elevated),
    0 0 0 4px
      oklch(
        from var(--ui-color-primary)
          clamp(
            var(--ui-strong-lightness-min, 0),
            l,
            var(--ui-strong-lightness-max, 0.58)
          )
          c h
      );
}

.table-color-swatch:first-child {
  background-image: linear-gradient(
    135deg,
    transparent 45%,
    var(--ui-color-danger) 46%,
    var(--ui-color-danger) 54%,
    transparent 55%
  );
}

.table-color-swatch:focus-visible {
  outline-color: var(--ui-color-ring);
}
</style>
