<script setup lang="ts">
import { VPopover } from "@halo-dev/components";
import {
  nextTick,
  onBeforeUnmount,
  shallowRef,
  useTemplateRef,
  watch,
} from "vue";
import type { ToolboxItemComponentProps } from "@/types";
import TableInsertGrid from "./TableInsertGrid.vue";

const props = defineProps<ToolboxItemComponentProps>();
const dropdownShown = shallowRef(false);
const trigger = useTemplateRef<HTMLButtonElement>("trigger");
const grid = useTemplateRef<InstanceType<typeof TableInsertGrid>>("grid");
let focusFrame: number | undefined;
let restoreEditorOnUnmount = false;

function insertTable({ rows, columns }: { rows: number; columns: number }) {
  restoreEditorOnUnmount = false;
  dropdownShown.value = false;
  props.editor
    .chain()
    .focus()
    .insertTable({ rows, cols: columns, withHeaderRow: true })
    .fitTableToWidth()
    .run();
}

function focusGrid() {
  if (focusFrame !== undefined) {
    cancelAnimationFrame(focusFrame);
  }
  focusFrame = requestAnimationFrame(() => {
    focusFrame = undefined;
    grid.value?.focus();
  });
}

watch(dropdownShown, (shown) => {
  if (shown) {
    focusGrid();
  }
});

async function cancel() {
  restoreEditorOnUnmount = true;
  dropdownShown.value = false;
  await nextTick();
  trigger.value?.focus();
}

onBeforeUnmount(() => {
  if (focusFrame !== undefined) {
    cancelAnimationFrame(focusFrame);
  }
  if (restoreEditorOnUnmount) {
    props.editor.commands.focus();
  }
});
</script>

<template>
  <VPopover v-model:open="dropdownShown" :offset="10" placement="right-start">
    <button
      ref="trigger"
      type="button"
      role="menuitem"
      class="group focus-visible:ring-ring flex w-full cursor-pointer items-center gap-3 rounded-sm p-1.5 text-left focus-visible:ring-2 focus-visible:outline-hidden focus-visible:ring-inset"
      :class="
        dropdownShown
          ? 'bg-surface-selected'
          : 'hover:bg-surface-hover focus-visible:bg-surface-hover'
      "
      :aria-label="title"
      :title="title"
      @click.stop
    >
      <span
        class="group-hover:bg-surface bg-surface-muted size-7 flex-none rounded-sm p-1.5"
      >
        <component :is="icon" class="size-full" />
      </span>
      <span class="flex min-w-0 flex-1 flex-col gap-0.5">
        <span
          class="text-foreground-secondary group-hover:text-foreground truncate text-sm group-hover:font-medium"
          :class="{ 'text-foreground font-medium': dropdownShown }"
          >{{ title }}</span
        >
        <span v-if="description" class="text-foreground-muted text-xs">
          {{ description }}
        </span>
      </span>
    </button>

    <template #content>
      <TableInsertGrid ref="grid" @select="insertTable" @cancel="cancel" />
    </template>
  </VPopover>
</template>
