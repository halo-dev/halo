<script lang="ts" setup>
import {
  computed,
  onBeforeUnmount,
  onMounted,
  onUpdated,
  provide,
  shallowReactive,
  shallowRef,
  useTemplateRef,
  useId,
  watch,
} from "vue";
import { warnDeprecatedProp } from "../../utils/deprecated";
import {
  tabsContextKey,
  type TabsContext,
  type TabsRegistration,
} from "./context";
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

const tabsId = useId();
const itemsWrapperRef = useTemplateRef<HTMLElement>("itemsWrapperRef");
const registrations = shallowReactive(new Map<symbol, TabsRegistration>());
const orderedTokens = shallowRef<symbol[]>([]);
let orderObserver: MutationObserver | null = null;

const DOCUMENT_POSITION_DISCONNECTED = 1;
const DOCUMENT_POSITION_PRECEDING = 2;
const DOCUMENT_POSITION_FOLLOWING = 4;

function compareDomOrder(
  first: TabsRegistration,
  second: TabsRegistration
): number {
  const firstAnchor = first.getAnchor();
  const secondAnchor = second.getAnchor();

  if (!firstAnchor || !secondAnchor || firstAnchor === secondAnchor) {
    return 0;
  }

  const position = firstAnchor.compareDocumentPosition(secondAnchor);

  if (position & DOCUMENT_POSITION_DISCONNECTED) {
    return 0;
  }

  if (position & DOCUMENT_POSITION_FOLLOWING) {
    return -1;
  }

  if (position & DOCUMENT_POSITION_PRECEDING) {
    return 1;
  }

  return 0;
}

function syncOrder() {
  const nextTokens = Array.from(registrations.values())
    .sort(compareDomOrder)
    .map((registration) => registration.token);

  if (
    nextTokens.length !== orderedTokens.value.length ||
    nextTokens.some((token, index) => token !== orderedTokens.value[index])
  ) {
    orderedTokens.value = nextTokens;
  }
}

function register(registration: TabsRegistration) {
  registrations.set(registration.token, registration);
  syncOrder();
}

function unregister(token: symbol) {
  if (!registrations.delete(token)) {
    return;
  }

  const nextTokens = orderedTokens.value.filter((item) => item !== token);
  if (nextTokens.length !== orderedTokens.value.length) {
    orderedTokens.value = nextTokens;
  }
}

const tabItems = computed<TabbarItem[]>(() => {
  const items: TabbarItem[] = [];

  for (const token of orderedTokens.value) {
    const registration = registrations.get(token);
    const item = registration?.item.value;

    if (
      !item ||
      item.id === undefined ||
      (item.label === undefined && item.ariaLabel === undefined)
    ) {
      continue;
    }

    items.push(item);
  }

  return items;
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

provide<string>("tabsId", tabsId);
provide<TabsContext>(tabsContextKey, {
  activeId: resolvedActiveId,
  tabsId,
  idKey: computed(() => props.idKey),
  labelKey: computed(() => props.labelKey),
  register,
  unregister,
});

watch(
  resolvedActiveId,
  (id) => {
    if (id !== undefined && id !== props.activeId) {
      emit("update:activeId", id);
    }
  },
  { flush: "post" }
);

onMounted(() => {
  syncOrder();

  if (itemsWrapperRef.value && typeof MutationObserver !== "undefined") {
    orderObserver = new MutationObserver(() => {
      if (registrations.size > 1) {
        syncOrder();
      }
    });
    orderObserver.observe(itemsWrapperRef.value, {
      childList: true,
      subtree: true,
    });
  }
});

onBeforeUnmount(() => {
  orderObserver?.disconnect();
  orderObserver = null;
});

onUpdated(syncOrder);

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
    <div ref="itemsWrapperRef" class="tabs-items-wrapper">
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
