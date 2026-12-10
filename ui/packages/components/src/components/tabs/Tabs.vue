<script lang="ts" setup>
import type { Component, ComputedRef, VNode } from "vue";
import {
  Fragment,
  computed,
  onMounted,
  provide,
  useId,
  useSlots,
  watch,
} from "vue";
import { warnDeprecatedProp } from "../../utils/deprecated";
import { VTabbar } from "./index";
import type {
  TabbarItem,
  TabsDirection,
  TabsItemAlign,
  TabsSize,
  TabsType,
  TabsVariant,
} from "./types";

const props = withDefaults(
  defineProps<{
    activeId?: number | string;
    /** Visual variant of the tabs. */
    variant?: TabsVariant;
    /**
     * @deprecated Use `variant` instead. Kept for compatibility until 2.31.
     */
    type?: TabsType;
    size?: TabsSize;
    direction?: TabsDirection;
    /**
     * Align the content inside each tab. Defaults to `center` for rows and
     * `start` for columns.
     */
    itemAlign?: TabsItemAlign;
    idKey?: string;
    labelKey?: string;
    flush?: boolean;
    /** Center the tab items when they do not fill the tab bar. */
    centered?: boolean;
    /** Stretch the tab items to fill the tab bar with equal widths. */
    stretch?: boolean;
  }>(),
  {
    activeId: undefined,
    variant: undefined,
    type: undefined,
    size: "md",
    direction: "row",
    itemAlign: undefined,
    idKey: "id",
    labelKey: "label",
    flush: false,
    centered: false,
    stretch: false,
  }
);

if (props.type !== undefined) {
  warnDeprecatedProp("VTabs", 'the "type" prop', 'Use "variant" instead.');
}

const emit = defineEmits<{
  (event: "update:activeId", value: number | string): void;
  (event: "change", value: number | string): void;
}>();

const resolvedVariant = computed<TabsVariant>(() => {
  return props.variant ?? props.type ?? "default";
});

const slots = useSlots();

function flattenVNodes(nodes: unknown[]): VNode[] {
  const result: VNode[] = [];

  for (const node of nodes) {
    if (!node || typeof node !== "object") {
      continue;
    }

    const vnode = node as VNode;

    if (vnode.type === Fragment) {
      if (Array.isArray(vnode.children)) {
        result.push(...flattenVNodes(vnode.children));
      }
      continue;
    }

    result.push(vnode);
  }

  return result;
}

const tabItems = computed<TabbarItem[]>(() => {
  return flattenVNodes(slots.default?.() ?? [])
    .map((node) => node.props ?? {})
    .map((slotProps) => ({
      id: slotProps[props.idKey] as string | number | undefined,
      label: slotProps[props.labelKey] as string | undefined,
      icon: slotProps.icon as Component | undefined,
      // A bare `disabled` attribute reaches the raw vnode props as "".
      disabled: slotProps.disabled === true || slotProps.disabled === "",
      badge: slotProps.badge as string | number | undefined,
      ariaLabel: slotProps.ariaLabel as string | undefined,
    }))
    .filter(
      (item) =>
        item.id !== undefined &&
        (item.label !== undefined || item.ariaLabel !== undefined)
    );
});

const resolvedActiveId = computed<string | number | undefined>(() => {
  const items = tabItems.value;

  if (!items.length) {
    return props.activeId;
  }

  if (items.some((item) => item.id === props.activeId && !item.disabled)) {
    return props.activeId;
  }

  return items.find((item) => !item.disabled)?.id;
});

provide<ComputedRef<string | number | undefined>>("activeId", resolvedActiveId);

provide<string>("tabsId", useId());

function syncActiveId() {
  const id = resolvedActiveId.value;

  if (id !== undefined && id !== props.activeId) {
    emit("update:activeId", id);
  }
}

onMounted(syncActiveId);

watch(resolvedActiveId, syncActiveId, { flush: "post" });

const classes = computed(() => {
  return [`tabs-direction-${props.direction}`];
});

const handleChange = (id: string | number) => {
  emit("update:activeId", id);
  emit("change", id);
};
</script>
<template>
  <div :class="classes" class="tabs-wrapper">
    <div class="tabs-bar-wrapper">
      <VTabbar
        :active-id="resolvedActiveId"
        :centered="centered"
        :direction="direction"
        :flush="flush"
        :item-align="itemAlign"
        :items="tabItems"
        :stretch="stretch"
        :variant="resolvedVariant"
        :size="size"
        @change="handleChange"
      />
    </div>
    <div class="tabs-items-wrapper">
      <slot />
    </div>
  </div>
</template>
<style>
@reference "../../styles/tailwind.css";

.tabs-wrapper {
  @apply flex;

  &.tabs-direction-row {
    @apply flex-col;

    .tabs-items-wrapper {
      @apply mt-2;
    }
  }

  &.tabs-direction-column {
    .tabs-items-wrapper {
      @apply ml-2;
    }
  }
}
</style>
