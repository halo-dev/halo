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
const mode = ref<PreviewMode>("select");
const device = ref<Device>("desktop");
const hasMarkers = ref(false);
const navigatedAway = ref(false);
const loading = ref(true);

let boundDocument: Document | undefined;
let highlightedElement: HTMLElement | undefined;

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
    .halo-visual-selected {
      outline: 3px solid ${accent} !important;
      outline-offset: -3px !important;
    }
  `;
  doc.head.appendChild(style);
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

function handlePreviewClick(event: MouseEvent) {
  const target = event.target;
  if (!target || (target as Node).nodeType !== 1) {
    return;
  }
  const section = (target as Element).closest<HTMLElement>(
    "[data-halo-section-id]"
  );
  if (section?.dataset.haloSectionId) {
    emit("select-section", section.dataset.haloSectionId);
  }
  event.preventDefault();
  event.stopImmediatePropagation();
}

function handlePreviewSubmit(event: Event) {
  event.preventDefault();
  event.stopImmediatePropagation();
}

function bindSelection(doc: Document) {
  if (mode.value !== "select") {
    return;
  }
  doc.addEventListener("click", handlePreviewClick, true);
  doc.addEventListener("submit", handlePreviewSubmit, true);
}

function unbindSelection() {
  if (!boundDocument) {
    return;
  }
  boundDocument.removeEventListener("click", handlePreviewClick, true);
  boundDocument.removeEventListener("submit", handlePreviewSubmit, true);
  boundDocument = undefined;
}

function handleLoad() {
  loading.value = false;
  unbindSelection();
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
  const currentPath = frame.value?.contentWindow?.location.pathname;
  navigatedAway.value =
    !!currentPath &&
    currentPath !== new URL(templateRoute(), window.location.origin).pathname;
  boundDocument = doc;
  if (mode.value === "select") {
    bindSelection(doc);
  }
  highlightSelection(doc);
}

function setMode(nextMode: PreviewMode) {
  mode.value = nextMode;
  unbindSelection();
  const doc = frame.value?.contentDocument;
  if (!doc) {
    return;
  }
  boundDocument = doc;
  if (nextMode === "select") {
    bindSelection(doc);
  }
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
  unbindSelection();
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
          :title="$t('core.theme.visual.preview.title')"
          @load="handleLoad"
        ></iframe>
      </div>
    </div>
  </div>
</template>
