<script lang="ts" setup>
import type { Template } from "@halo-dev/api-client";
import {
  IconComputer,
  IconEye,
  IconLink,
  IconPhone,
  IconRefreshLine,
  IconTablet,
  VButton,
} from "@halo-dev/components";
import { computed, nextTick, onBeforeUnmount, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import type { VisualDocument } from "../types";

const props = defineProps<{
  themeName: string;
  template: Template;
  document: VisualDocument;
  selectedSectionId?: string;
  dirty: boolean;
}>();

const emit = defineEmits<{
  (event: "select-section", sectionId: string): void;
}>();

const { t } = useI18n();

type PreviewMode = "select" | "interact";
type Device = "desktop" | "tablet" | "phone";

const frame = ref<HTMLIFrameElement>();
const overlay = ref<HTMLDivElement>();
const mode = ref<PreviewMode>("select");
const device = ref<Device>("desktop");
const hasMarkers = ref(false);
const navigatedAway = ref(false);
const loading = ref(true);

let highlightedElement: HTMLElement | undefined;
let hoveredElement: HTMLElement | undefined;
let touchStart:
  | { x: number; y: number; lastX: number; lastY: number; moved: boolean }
  | undefined;
let suppressClickUntil = 0;

function templateRoute() {
  return props.template.route || "/";
}

const previewUrl = computed(() => {
  const url = new URL(templateRoute(), window.location.origin);
  url.searchParams.set("preview-theme", props.themeName);
  return url.toString();
});

const frameClass = computed(() => {
  if (device.value === "tablet") {
    return "w-[min(820px,100%)]";
  }
  if (device.value === "phone") {
    return "w-[min(390px,100%)]";
  }
  return "w-full";
});

const deviceButtons = computed(() => [
  {
    value: "desktop" as const,
    label: t("core.common.devices.desktop"),
    icon: IconComputer,
  },
  {
    value: "tablet" as const,
    label: t("core.common.devices.tablet"),
    icon: IconTablet,
  },
  {
    value: "phone" as const,
    label: t("core.common.devices.phone"),
    icon: IconPhone,
  },
]);

function ensurePreviewStyle(doc: Document) {
  if (doc.getElementById("halo-visual-preview-style")) {
    return;
  }
  const style = doc.createElement("style");
  style.id = "halo-visual-preview-style";
  const accent =
    getComputedStyle(window.document.documentElement)
      .getPropertyValue("--ui-color-primary")
      .trim() || "currentColor";
  style.textContent = `
    .halo-visual-hovered {
      outline: 2px dashed ${accent} !important;
      outline-offset: -2px !important;
    }
    .halo-visual-selected {
      outline: 3px solid ${accent} !important;
      outline-offset: -3px !important;
    }
  `;
  doc.head.appendChild(style);
}

function clearHover() {
  hoveredElement?.classList.remove("halo-visual-hovered");
  hoveredElement = undefined;
}

function highlightSelection(doc: Document, scroll = false) {
  highlightedElement?.classList.remove("halo-visual-selected");
  highlightedElement = undefined;
  if (!props.selectedSectionId) {
    return;
  }
  const selector = `[data-halo-section-id="${CSS.escape(
    props.selectedSectionId
  )}"]`;
  const element = doc.querySelector<HTMLElement>(selector);
  if (!element) {
    return;
  }
  element.classList.add("halo-visual-selected");
  highlightedElement = element;
  if (scroll) {
    element.scrollIntoView({ block: "nearest" });
  }
}

function sectionAtPoint(doc: Document, x: number, y: number) {
  return (
    doc
      .elementFromPoint(x, y)
      ?.closest<HTMLElement>("[data-halo-section-id]") || undefined
  );
}

function pointInFrame(event: Pick<MouseEvent, "clientX" | "clientY">) {
  const rect = overlay.value?.getBoundingClientRect();
  if (!rect) {
    return;
  }
  return {
    x: event.clientX - rect.left,
    y: event.clientY - rect.top,
  };
}

function scrollableElementAtPoint(
  doc: Document,
  x: number,
  y: number,
  deltaX: number,
  deltaY: number
) {
  let element = doc.elementFromPoint(x, y);
  while (element) {
    const style = doc.defaultView?.getComputedStyle(element);
    const scrollsY =
      /(auto|scroll|overlay)/.test(style?.overflowY || "") &&
      element.scrollHeight > element.clientHeight;
    const scrollsX =
      /(auto|scroll|overlay)/.test(style?.overflowX || "") &&
      element.scrollWidth > element.clientWidth;
    if ((deltaY !== 0 && scrollsY) || (deltaX !== 0 && scrollsX)) {
      return element;
    }
    element = element.parentElement;
  }
  return doc.scrollingElement;
}

function scrollPreviewAtPoint(
  doc: Document,
  x: number,
  y: number,
  deltaX: number,
  deltaY: number
) {
  const target = scrollableElementAtPoint(doc, x, y, deltaX, deltaY);
  if (!target) {
    return;
  }
  target.scrollBy({ left: deltaX, top: deltaY, behavior: "auto" });
}

function handleOverlayClick(event: MouseEvent) {
  event.preventDefault();
  event.stopPropagation();
  if (Date.now() < suppressClickUntil) {
    return;
  }
  const doc = frame.value?.contentDocument;
  const point = pointInFrame(event);
  if (!doc || !point) {
    return;
  }
  const section = sectionAtPoint(doc, point.x, point.y);
  if (section?.dataset.haloSectionId) {
    emit("select-section", section.dataset.haloSectionId);
  }
  clearHover();
}

function handleOverlayMouseMove(event: MouseEvent) {
  const doc = frame.value?.contentDocument;
  const point = pointInFrame(event);
  if (!doc || !point || !hasMarkers.value) {
    clearHover();
    return;
  }
  const section = sectionAtPoint(doc, point.x, point.y);
  if (section === hoveredElement) {
    return;
  }
  clearHover();
  if (section && section.dataset.haloSectionId !== props.selectedSectionId) {
    section.classList.add("halo-visual-hovered");
    hoveredElement = section;
  }
}

function handleOverlayWheel(event: WheelEvent) {
  const doc = frame.value?.contentDocument;
  const point = pointInFrame(event);
  if (!doc || !point) {
    return;
  }
  const factor =
    event.deltaMode === WheelEvent.DOM_DELTA_LINE
      ? 16
      : event.deltaMode === WheelEvent.DOM_DELTA_PAGE
        ? frame.value?.clientHeight || window.innerHeight
        : 1;
  scrollPreviewAtPoint(
    doc,
    point.x,
    point.y,
    event.deltaX * factor,
    event.deltaY * factor
  );
  clearHover();
  event.preventDefault();
  event.stopPropagation();
}

function handleOverlayTouchStart(event: TouchEvent) {
  if (event.touches.length !== 1) {
    touchStart = undefined;
    return;
  }
  const touch = event.touches[0];
  touchStart = {
    x: touch.clientX,
    y: touch.clientY,
    lastX: touch.clientX,
    lastY: touch.clientY,
    moved: false,
  };
}

function handleOverlayTouchMove(event: TouchEvent) {
  if (!touchStart || event.touches.length !== 1) {
    return;
  }
  const touch = event.touches[0];
  if (
    !touchStart.moved &&
    Math.hypot(touch.clientX - touchStart.x, touch.clientY - touchStart.y) < 4
  ) {
    return;
  }
  const deltaX = touch.clientX - touchStart.lastX;
  const deltaY = touch.clientY - touchStart.lastY;
  touchStart.moved = true;
  touchStart.lastX = touch.clientX;
  touchStart.lastY = touch.clientY;
  suppressClickUntil = Date.now() + 500;

  const doc = frame.value?.contentDocument;
  const rect = overlay.value?.getBoundingClientRect();
  if (doc && rect) {
    scrollPreviewAtPoint(
      doc,
      touchStart.x - rect.left,
      touchStart.y - rect.top,
      -deltaX,
      -deltaY
    );
    clearHover();
  }
  event.preventDefault();
  event.stopPropagation();
}

function handleOverlayTouchEnd(event: TouchEvent) {
  if (touchStart?.moved) {
    suppressClickUntil = Date.now() + 500;
    event.preventDefault();
  }
  touchStart = undefined;
}

function handleOverlayTouchCancel() {
  touchStart = undefined;
}

function handleLoad() {
  loading.value = false;
  clearHover();
  const doc = frame.value?.contentDocument;
  if (!doc) {
    // A cross-origin navigation makes `contentDocument` inaccessible. Treat it
    // as leaving the preview so the user can get back to the current page.
    hasMarkers.value = false;
    navigatedAway.value = true;
    return;
  }
  ensurePreviewStyle(doc);
  hasMarkers.value = !!doc.querySelector("[data-halo-section-id]");
  const currentUrl = frame.value?.contentWindow?.location;
  if (currentUrl) {
    const expectedUrl = new URL(previewUrl.value);
    const current = new URL(currentUrl.href);
    navigatedAway.value =
      current.pathname !== expectedUrl.pathname ||
      current.searchParams.get("preview-theme") !== props.themeName;
  } else {
    navigatedAway.value = false;
  }
  highlightSelection(doc);
}

function setMode(nextMode: PreviewMode) {
  mode.value = nextMode;
  touchStart = undefined;
  suppressClickUntil = 0;
  clearHover();
}

function reload() {
  loading.value = true;
  navigatedAway.value = false;
  const target = frame.value;
  if (!target?.contentWindow) {
    return;
  }
  try {
    target.contentWindow.location.replace(previewUrl.value);
  } catch {
    target.src = previewUrl.value;
  }
}

function openPreview() {
  window.open(previewUrl.value, "_blank", "noopener,noreferrer");
}

defineExpose({
  reload,
});

watch(
  () => props.selectedSectionId,
  async () => {
    await nextTick();
    const doc = frame.value?.contentDocument;
    if (doc) {
      highlightSelection(doc, true);
    }
  }
);

watch(
  () => props.document.sections.length,
  () => {
    const doc = frame.value?.contentDocument;
    if (doc) {
      hasMarkers.value = !!doc.querySelector("[data-halo-section-id]");
    }
  }
);

onBeforeUnmount(() => {
  clearHover();
  highlightedElement?.classList.remove("halo-visual-selected");
});
</script>

<template>
  <div class="bg-surface-subtle flex h-full min-h-0 flex-col">
    <div
      class="border-border bg-surface flex flex-wrap items-center justify-between gap-2 border-b px-3 py-2"
    >
      <div class="flex flex-wrap items-center gap-2">
        <span class="text-foreground-muted flex items-center gap-1.5 text-xs">
          <IconEye class="size-3.5" />
          {{ $t("core.theme.visual.preview.saved_version") }}
        </span>
        <span
          v-if="dirty"
          class="bg-warning-soft text-warning-strong rounded-full px-2 py-0.5 text-xs"
        >
          {{ $t("core.theme.visual.preview.dirty") }}
        </span>
      </div>
      <div class="flex items-center gap-2">
        <div
          class="border-border flex overflow-hidden rounded-sm border"
          role="group"
          :aria-label="$t('core.theme.visual.preview.mode_label')"
        >
          <button
            class="px-2 py-1 text-xs transition-colors"
            :class="
              mode === 'select'
                ? 'bg-surface-selected text-foreground'
                : 'text-foreground-muted hover:bg-surface-hover-subtle'
            "
            type="button"
            :aria-pressed="mode === 'select'"
            @click="setMode('select')"
          >
            {{ $t("core.theme.visual.preview.select_mode") }}
          </button>
          <button
            class="border-border border-l px-2 py-1 text-xs transition-colors"
            :class="
              mode === 'interact'
                ? 'bg-surface-selected text-foreground'
                : 'text-foreground-muted hover:bg-surface-hover-subtle'
            "
            type="button"
            :aria-pressed="mode === 'interact'"
            @click="setMode('interact')"
          >
            {{ $t("core.theme.visual.preview.interact_mode") }}
          </button>
        </div>
        <div
          class="border-border flex overflow-hidden rounded-sm border"
          role="group"
          :aria-label="$t('core.common.devices.label')"
        >
          <VButton
            v-for="item in deviceButtons"
            :key="item.value"
            :aria-label="item.label"
            :class="{ '!bg-surface-selected': device === item.value }"
            shape="circle"
            size="sm"
            variant="ghost"
            @click="device = item.value"
          >
            <template #icon>
              <component :is="item.icon" />
            </template>
          </VButton>
        </div>
        <VButton
          :aria-label="$t('core.common.buttons.refresh')"
          shape="circle"
          size="sm"
          variant="ghost"
          @click="reload"
        >
          <template #icon>
            <IconRefreshLine />
          </template>
        </VButton>
        <VButton
          :aria-label="$t('core.theme.visual.preview.open')"
          shape="circle"
          size="sm"
          variant="ghost"
          @click="openPreview"
        >
          <template #icon>
            <IconLink />
          </template>
        </VButton>
      </div>
    </div>

    <div
      v-if="navigatedAway"
      class="border-border bg-warning-soft text-warning-strong flex items-center justify-between gap-3 border-b px-3 py-2 text-xs"
    >
      <span>{{ $t("core.theme.visual.preview.navigated_away") }}</span>
      <VButton size="sm" @click="reload">
        {{ $t("core.theme.visual.preview.back") }}
      </VButton>
    </div>
    <div
      v-else-if="!hasMarkers && !loading"
      class="border-border bg-warning-soft text-warning-strong flex items-center gap-2 border-b px-3 py-2 text-xs"
    >
      <IconEye class="size-3.5 flex-none" />
      {{ $t("core.theme.visual.preview.no_markers") }}
    </div>

    <div class="flex min-h-0 flex-1 justify-center overflow-auto p-3">
      <div
        class="bg-surface border-border relative h-full min-h-[24rem] overflow-hidden rounded-sm border shadow-sm transition-[width] duration-300"
        :class="frameClass"
      >
        <div
          v-if="loading"
          class="bg-surface/80 absolute inset-0 z-10 flex items-center justify-center"
        >
          <span class="text-foreground-muted text-xs">
            {{ $t("core.theme.visual.preview.loading") }}
          </span>
        </div>
        <iframe
          ref="frame"
          class="h-full w-full border-none"
          :src="previewUrl"
          :tabindex="mode === 'select' ? -1 : 0"
          :title="$t('core.theme.visual.preview.title')"
          @load="handleLoad"
        ></iframe>
        <div
          v-if="mode === 'select' && !loading"
          ref="overlay"
          class="absolute inset-0 z-[1] cursor-pointer touch-none"
          data-testid="visual-preview-overlay"
          role="presentation"
          @click="handleOverlayClick"
          @mouseleave="clearHover"
          @mousemove="handleOverlayMouseMove"
          @touchcancel="handleOverlayTouchCancel"
          @touchend="handleOverlayTouchEnd"
          @touchmove="handleOverlayTouchMove"
          @touchstart="handleOverlayTouchStart"
          @wheel="handleOverlayWheel"
        ></div>
      </div>
    </div>
  </div>
</template>
