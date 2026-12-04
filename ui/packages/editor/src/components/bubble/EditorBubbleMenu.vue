<script lang="ts" setup>
import { BubbleMenu } from "@tiptap/vue-3/menus";
import { onBeforeUnmount, onMounted, shallowRef, type PropType } from "vue";
import { isNodeRangeMouseSelectionActive } from "@/extensions/range-selection";
import { PluginKey, VueEditor } from "@/tiptap";
import type { BubbleItemType, NodeBubbleMenuType } from "@/types";
import BubbleItem from "./BubbleItem.vue";
import { shouldShowBubbleMenu } from "./should-show";

const props = defineProps({
  editor: {
    type: Object as PropType<VueEditor>,
    required: true,
  },
});

const isPointerSelectionActive = shallowRef(false);
let pointerSelectionReleaseTimer: number | undefined;

const updatePointerSelectionState = () => {
  const isActive = isNodeRangeMouseSelectionActive(props.editor.state);

  if (isActive) {
    if (pointerSelectionReleaseTimer !== undefined) {
      window.clearTimeout(pointerSelectionReleaseTimer);
      pointerSelectionReleaseTimer = undefined;
    }
    isPointerSelectionActive.value = true;
    return;
  }

  if (
    !isPointerSelectionActive.value ||
    pointerSelectionReleaseTimer !== undefined
  ) {
    return;
  }

  // Clicking inside an existing text selection collapses it after mouseup.
  // Keep the menu hidden through that native click to avoid a one-frame flash.
  pointerSelectionReleaseTimer = window.setTimeout(() => {
    pointerSelectionReleaseTimer = undefined;
    isPointerSelectionActive.value = false;
  });
};

onMounted(() => {
  updatePointerSelectionState();
  props.editor.on("transaction", updatePointerSelectionState);
});

onBeforeUnmount(() => {
  if (pointerSelectionReleaseTimer !== undefined) {
    window.clearTimeout(pointerSelectionReleaseTimer);
  }
  props.editor.off("transaction", updatePointerSelectionState);
});

const getBubbleMenuFromExtensions = (): NodeBubbleMenuType[] => {
  const extensionManager = props.editor?.extensionManager;
  const extendsBubbleMap: Map<string | PluginKey, NodeBubbleMenuType[]> =
    new Map();
  const bubbleMenus: NodeBubbleMenuType[] = [];
  for (const extension of extensionManager.extensions) {
    const { getBubbleMenu } = extension.options;

    if (!getBubbleMenu) {
      continue;
    }

    const nodeBubbleMenu = getBubbleMenu({
      editor: props.editor,
    }) as NodeBubbleMenuType;

    if (nodeBubbleMenu.extendsKey) {
      if (!extendsBubbleMap.has(nodeBubbleMenu.extendsKey)) {
        extendsBubbleMap.set(nodeBubbleMenu.extendsKey, []);
      }
      extendsBubbleMap.get(nodeBubbleMenu.extendsKey)?.push(nodeBubbleMenu);
      continue;
    }

    bubbleMenus.push(nodeBubbleMenu);
  }

  return bubbleMenus.map<NodeBubbleMenuType>((bubbleMenu) => {
    if (!bubbleMenu.pluginKey) {
      bubbleMenu.items = sortBubbleMenuItems(bubbleMenu.items);
      return bubbleMenu;
    }

    if (!extendsBubbleMap.has(bubbleMenu.pluginKey)) {
      bubbleMenu.items = sortBubbleMenuItems(bubbleMenu.items);
      return bubbleMenu;
    }

    const extendsBubbleMenus = extendsBubbleMap.get(bubbleMenu.pluginKey) ?? [];
    return mergeBubbleMenu(bubbleMenu, extendsBubbleMenus);
  });
};

/**
 * Merge bubble menu
 *
 * If the item has a key, it will be overwritten if it exists in the extendsBubbleMenus.
 * If the item does not have a key, it will be appended to the end of the items.
 * If the extendsBubbleMenus has a key, but it is not found in the items, it will be appended to the end of the items.
 *
 * For shouldShow: all shouldShow functions from the original and extended bubble menus will be merged.
 * The merged bubble menu will only be shown if all shouldShow functions return true.
 * If a shouldShow is not defined, it defaults to true.
 *
 * @param bubbleMenu - The bubble menu to merge.
 * @param extendsBubbleMenus - The extends bubble menus to merge.
 * @returns The merged bubble menu.
 */
const mergeBubbleMenu = (
  bubbleMenu: NodeBubbleMenuType,
  extendsBubbleMenus: NodeBubbleMenuType[]
): NodeBubbleMenuType => {
  const items = bubbleMenu.items ?? [];
  const extendsItems =
    extendsBubbleMenus
      .map((extendsBubbleMenu) => extendsBubbleMenu.items)
      .filter((item) => item !== undefined)
      .flat() ?? [];

  const keyedItems = new Map<string, BubbleItemType>();
  const nonKeyedItems: BubbleItemType[] = [];

  items.forEach((item) => {
    if (item.key) {
      keyedItems.set(item.key, item);
    } else {
      nonKeyedItems.push(item);
    }
  });

  extendsItems.forEach((item) => {
    if (item.key) {
      keyedItems.set(item.key, item);
    } else {
      nonKeyedItems.push(item);
    }
  });

  const mergedItems = [...Array.from(keyedItems.values()), ...nonKeyedItems];

  const shouldShowFunctions = [
    bubbleMenu.shouldShow,
    ...extendsBubbleMenus.map((menu) => menu.shouldShow),
  ].filter((fn) => fn !== undefined);

  const mergedShouldShow =
    shouldShowFunctions.length > 0
      ? (
          props: Parameters<NonNullable<NodeBubbleMenuType["shouldShow"]>>[0]
        ) => {
          return shouldShowFunctions.every((fn) => (fn ? fn(props) : true));
        }
      : undefined;

  return {
    ...bubbleMenu,
    items: sortBubbleMenuItems(mergedItems),
    shouldShow: mergedShouldShow,
  };
};

const sortBubbleMenuItems = (items: BubbleItemType[] | undefined) => {
  return items?.sort((a, b) => a.priority - b.priority);
};
</script>
<template>
  <bubble-menu
    v-for="(bubbleMenu, index) in getBubbleMenuFromExtensions()"
    :key="index"
    :plugin-key="bubbleMenu?.pluginKey"
    :class="{
      'bubble-menu-pointer-selection-active': isPointerSelectionActive,
    }"
    :should-show="(prop) => shouldShowBubbleMenu(prop, bubbleMenu) ?? false"
    :editor="editor"
    :options="{
      ...(bubbleMenu.options as any),
    }"
    :update-delay="0"
    :get-referenced-virtual-element="bubbleMenu.getReferencedVirtualElement"
  >
    <div
      class="bubble-menu bg-surface flex max-w-[calc(100vw-30px)] [scrollbar-width:none] items-center space-x-1 overflow-x-auto rounded-md border p-1 shadow [overscroll-behavior-inline:contain]"
    >
      <template v-if="bubbleMenu.items">
        <template
          v-for="(item, itemIndex) in bubbleMenu.items"
          :key="itemIndex"
        >
          <template v-if="item.component">
            <component
              :is="item.component"
              v-bind="item.props"
              :editor="editor"
            />
          </template>
          <bubble-item v-else :editor="editor" v-bind="item.props" />
        </template>
      </template>
      <template v-else-if="bubbleMenu.component">
        <component :is="bubbleMenu?.component" :editor="editor" />
      </template>
    </div>
  </bubble-menu>
</template>
<style scoped>
.bubble-menu::-webkit-scrollbar {
  display: none;
}

.bubble-menu-pointer-selection-active {
  visibility: hidden !important;
  pointer-events: none;
}
</style>
