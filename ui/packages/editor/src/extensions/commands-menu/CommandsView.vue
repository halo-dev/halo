<script lang="ts" setup>
import scrollIntoView from "scroll-into-view-if-needed";
import { computed, ref, useId, watch, type PropType } from "vue";
import { i18n } from "@/locales";
import type { CommandMenuItemType } from "@/types";

const props = defineProps({
  items: {
    type: Array as PropType<CommandMenuItemType[]>,
    required: true,
  },

  command: {
    type: Function as PropType<(item: CommandMenuItemType) => void>,
    required: true,
  },
});

const selectedIndex = ref(0);
const menuId = useId();

const displayItems = computed(() =>
  props.items.map((item, index) => ({
    item,
    index,
  }))
);

watch(
  () => props.items,
  () => {
    selectedIndex.value = 0;
  }
);

function onKeyDown({ event }: { event: KeyboardEvent }) {
  if (event.key === "ArrowUp" || (event.key === "k" && event.ctrlKey)) {
    handleKeyUp();
    return true;
  }

  if (event.key === "ArrowDown" || (event.key === "j" && event.ctrlKey)) {
    handleKeyDown();
    return true;
  }

  if (event.key === "Enter") {
    handleKeyEnter();
    return true;
  }

  return false;
}

function handleKeyUp() {
  if (!props.items.length) {
    return;
  }
  selectedIndex.value =
    (selectedIndex.value + props.items.length - 1) % props.items.length;
}

function handleKeyDown() {
  if (!props.items.length) {
    return;
  }
  selectedIndex.value = (selectedIndex.value + 1) % props.items.length;
}

function handleKeyEnter() {
  handleSelectItem(selectedIndex.value);
}

function handleSelectItem(index: number) {
  const item = props.items[index];

  if (item) {
    props.command(item);
  }
}

watch(
  () => selectedIndex.value,
  () => {
    const selected = document.getElementById(
      `${menuId}-command-item-${selectedIndex.value}`
    );

    if (selected) {
      scrollIntoView(selected, { behavior: "smooth", scrollMode: "if-needed" });
    }
  }
);

defineExpose({
  onKeyDown,
});
</script>
<template>
  <div
    role="listbox"
    :aria-label="i18n.global.t('editor.extensions.commands_menu.label')"
    class="bg-surface relative flex max-h-72 w-60 flex-col gap-1 overflow-x-hidden overflow-y-auto rounded-lg border p-1.5 shadow-md"
  >
    <template v-if="displayItems.length">
      <button
        v-for="{ item, index } in displayItems"
        :id="`${menuId}-command-item-${index}`"
        :key="`${item.title}-${index}`"
        type="button"
        role="option"
        :aria-selected="index === selectedIndex"
        :class="{ 'bg-surface-hover': index === selectedIndex }"
        class="group hover:bg-surface-hover focus-visible:ring-ring flex w-full items-center gap-3 rounded-sm p-1.5 transition-colors focus-visible:ring-2 focus-visible:outline-hidden focus-visible:ring-inset"
        @click="handleSelectItem(index)"
      >
        <div
          class="group-hover:bg-surface bg-surface-muted size-6 flex-none rounded-sm p-1"
          :class="{ '!bg-surface': index === selectedIndex }"
        >
          <component :is="item.icon" class="size-full" />
        </div>
        <div
          class="text-foreground-secondary group-hover:text-foreground min-w-0 flex-1 shrink text-left text-sm group-hover:font-medium"
          :class="{ 'text-foreground font-medium': index === selectedIndex }"
        >
          {{ i18n.global.t(item.title) }}
        </div>
      </button>
    </template>
    <div
      v-else
      class="text-foreground-secondary flex items-center justify-center p-1 text-sm"
    >
      <span>
        {{ i18n.global.t("editor.extensions.commands_menu.no_results") }}
      </span>
    </div>
  </div>
</template>
