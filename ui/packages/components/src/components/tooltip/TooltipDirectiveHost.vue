<script lang="ts" setup>
import {
  TooltipArrow,
  TooltipContent,
  TooltipPortal,
  TooltipProvider,
  TooltipRoot,
  TooltipTrigger,
} from "reka-ui";
import { computed, nextTick, onBeforeUnmount, ref, watch } from "vue";
import type { TooltipDirectiveEntry } from "./types";
import { resolveTheme, splitPlacement, toNumber } from "./utils";

defineOptions({ name: "VTooltipDirectiveHost", inheritAttrs: false });

const props = defineProps<{
  entry: TooltipDirectiveEntry;
}>();

const emit = defineEmits<{
  (event: "update:shown", value: boolean): void;
}>();

const theme = computed(() => resolveTheme(props.entry.options.theme));
const placement = computed(() =>
  splitPlacement(
    props.entry.options.placement ??
      (theme.value === "dropdown" ? "bottom" : "top")
  )
);
const distance = computed(() => toNumber(props.entry.options.distance, 5));
const skidding = computed(() => toNumber(props.entry.options.skidding, 0));
const contentClasses = computed(() => [
  "v-popper__popper",
  `v-popper--theme-${theme.value}`,
  props.entry.options.popperClass,
]);
const portalTo = computed(() => {
  const container = props.entry.options.container;

  if (container === false) {
    return props.entry.reference.parentElement ?? "body";
  }

  return container ?? "body";
});
const collisionBoundary = computed(
  () => props.entry.options.boundary ?? undefined
);
const descriptionId = computed(
  () => props.entry.options.ariaId ?? `v-tooltip-directive-${props.entry.id}`
);
const disableHoverableContent = computed(() => theme.value !== "dropdown");
const shouldRenderArrow = computed(() => props.entry.options.arrow !== false);
const positionStrategy = computed(() => props.entry.options.strategy);

const resolvedContent = ref<string | number>("");
const loading = ref(false);
let fetchId = 0;

watch(
  () =>
    [
      props.entry.shown,
      props.entry.options.content,
      props.entry.options.loadingContent,
    ] as const,
  async ([shown, content]) => {
    if (!shown) {
      return;
    }

    if (typeof content === "function") {
      const id = ++fetchId;
      loading.value = true;

      try {
        const result = await content();

        if (id === fetchId) {
          resolvedContent.value = result ?? "";
        }
      } catch {
        if (id === fetchId) {
          resolvedContent.value = "";
        }
      } finally {
        if (id === fetchId) {
          loading.value = false;
        }
      }

      return;
    }

    loading.value = false;
    resolvedContent.value = content || "";
  },
  { immediate: true }
);

const renderedContent = computed(() => {
  if (loading.value) {
    return props.entry.options.loadingContent ?? "...";
  }

  return resolvedContent.value;
});

let originalDescribedBy: string | null | undefined;

function restoreDescribedBy() {
  if (originalDescribedBy === undefined) {
    return;
  }

  if (originalDescribedBy === null) {
    props.entry.reference.removeAttribute("aria-describedby");
  } else {
    props.entry.reference.setAttribute("aria-describedby", originalDescribedBy);
  }
}

watch(
  () => props.entry.shown,
  async (shown) => {
    if (shown) {
      if (originalDescribedBy === undefined) {
        originalDescribedBy =
          props.entry.reference.getAttribute("aria-describedby");
      }

      await nextTick();
      props.entry.reference.setAttribute(
        "aria-describedby",
        descriptionId.value
      );
      return;
    }

    restoreDescribedBy();
  },
  { immediate: true }
);

onBeforeUnmount(() => {
  fetchId++;
  restoreDescribedBy();
});

function onOpenChange(value: boolean) {
  emit("update:shown", value);
}
</script>

<template>
  <TooltipProvider
    :delay-duration="0"
    :skip-delay-duration="0"
    :disable-hoverable-content="disableHoverableContent"
  >
    <TooltipRoot
      :open="entry.shown"
      :disabled="entry.options.disabled"
      @update:open="onOpenChange"
    >
      <TooltipTrigger
        :reference="entry.reference"
        as="span"
        class="v-tooltip-directive-trigger"
        tabindex="-1"
        aria-hidden="true"
      />
      <TooltipPortal v-if="entry.shown" :to="portalTo">
        <TooltipContent
          :side="placement.side"
          :align="placement.align"
          :side-offset="distance"
          :align-offset="skidding"
          :collision-boundary="collisionBoundary"
          :position-strategy="positionStrategy"
          :class="contentClasses"
        >
          <div :id="descriptionId" class="v-popper__inner">
            <div
              v-if="entry.options.html"
              v-html="String(renderedContent)"
            ></div>
            <template v-else>{{ renderedContent }}</template>
          </div>
          <TooltipArrow
            v-if="shouldRenderArrow"
            class="v-popper__arrow-container v-tooltip-arrow"
          />
        </TooltipContent>
      </TooltipPortal>
    </TooltipRoot>
  </TooltipProvider>
</template>
