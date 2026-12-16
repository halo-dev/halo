<script lang="ts" setup>
import type { Component } from "vue";
import {
  computed,
  getCurrentInstance,
  inject,
  onBeforeUnmount,
  onMounted,
  useAttrs,
} from "vue";
import { tabsContextKey, type TabsRegistration } from "./context";
import type { TabbarItem } from "./types";

defineOptions({ inheritAttrs: false });

const props = withDefaults(
  defineProps<{
    id?: string | number;
    label?: string;
    icon?: Component;
    disabled?: boolean;
    badge?: string | number;
    ariaLabel?: string;
    persistent?: boolean;
  }>(),
  {
    id: undefined,
    label: undefined,
    icon: undefined,
    disabled: false,
    badge: undefined,
    ariaLabel: undefined,
    persistent: false,
  }
);

const attrs = useAttrs();
const tabsContext = inject(tabsContextKey, undefined);
const instance = getCurrentInstance();

if (!tabsContext && (import.meta as { env?: { DEV?: boolean } }).env?.DEV) {
  console.warn("[VTabItem] must be used inside <VTabs>.");
}

function toCamelCase(key: string) {
  return key.replace(/-(\w)/g, (_, character: string) =>
    character.toUpperCase()
  );
}

function toKebabCase(key: string) {
  return key.replace(/([A-Z])/g, "-$1").toLowerCase();
}

function readTabValue(key: string): unknown {
  const candidates = [key, toCamelCase(key), toKebabCase(key)];

  for (const candidate of candidates) {
    if (Object.prototype.hasOwnProperty.call(props, candidate)) {
      return (props as unknown as Record<string, unknown>)[candidate];
    }
  }

  for (const candidate of candidates) {
    const value = attrs[candidate];
    if (
      value !== undefined ||
      Object.prototype.hasOwnProperty.call(attrs, candidate)
    ) {
      return value;
    }
  }

  return undefined;
}

const idKey = computed(() => tabsContext?.idKey.value ?? "id");
const labelKey = computed(() => tabsContext?.labelKey.value ?? "label");

const resolvedId = computed<string | number | undefined>(() => {
  const value = readTabValue(idKey.value);
  return typeof value === "string" || typeof value === "number"
    ? value
    : undefined;
});

const resolvedLabel = computed<string | undefined>(() => {
  const value = readTabValue(labelKey.value);
  return typeof value === "string" ? value : undefined;
});

const registeredItem = computed<TabbarItem>(() => ({
  id: resolvedId.value,
  label: resolvedLabel.value,
  icon: props.icon,
  disabled: props.disabled === true,
  badge: props.badge,
  ariaLabel: props.ariaLabel,
}));

const token = Symbol("tab-item");
const registration: TabsRegistration = {
  token,
  item: registeredItem,
  getAnchor: () => {
    const element = instance?.vnode.el;
    return element &&
      typeof (element as Node).compareDocumentPosition === "function"
      ? (element as Node)
      : undefined;
  },
};

onMounted(() => {
  tabsContext?.register(registration);
});

onBeforeUnmount(() => {
  tabsContext?.unregister(token);
});

const activeId = computed(() => tabsContext?.activeId.value);

const isActive = computed(() => {
  return (
    !props.disabled &&
    resolvedId.value !== undefined &&
    activeId.value === resolvedId.value
  );
});

const tabsId = computed(() => tabsContext?.tabsId);

const tabId = computed(() => {
  return tabsId.value && resolvedId.value !== undefined
    ? `${tabsId.value}-tab-${resolvedId.value}`
    : undefined;
});

const panelId = computed(() => {
  return tabsId.value && resolvedId.value !== undefined
    ? `${tabsId.value}-panel-${resolvedId.value}`
    : undefined;
});

function getPanelAttrs() {
  const consumedKeys = new Set<string>();

  for (const key of [idKey.value, labelKey.value]) {
    consumedKeys.add(key);
    consumedKeys.add(toCamelCase(key));
    consumedKeys.add(toKebabCase(key));
  }

  return Object.fromEntries(
    Object.entries(attrs).filter(([key]) => !consumedKeys.has(key))
  );
}
</script>
<template>
  <div
    v-if="isActive || persistent"
    v-show="isActive"
    v-bind="getPanelAttrs()"
    :id="panelId"
    :aria-labelledby="tabId"
    class="tabs-item-wrapper focus-visible:ring-ring rounded-xs focus-visible:ring-2 focus-visible:outline-hidden focus-visible:ring-inset"
    role="tabpanel"
    tabindex="0"
  >
    <slot />
  </div>
</template>
