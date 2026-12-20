<script lang="ts" setup>
import type { Block, Preset, Section, Theme } from "@halo-dev/api-client";
import {
  Dialog,
  IconErrorWarning,
  IconPages,
  IconRefreshLine,
  IconSave,
  Toast,
  VButton,
  VEmpty,
  VLoading,
} from "@halo-dev/components";
import { useEventListener, useMediaQuery } from "@vueuse/core";
import { isAxiosError } from "axios";
import {
  computed,
  inject,
  nextTick,
  onBeforeUnmount,
  ref,
  watch,
  type Ref,
} from "vue";
import { useI18n } from "vue-i18n";
import { onBeforeRouteLeave, onBeforeRouteUpdate } from "vue-router";
import RiArrowGoBackLine from "~icons/ri/arrow-go-back-line";
import RiArrowGoForwardLine from "~icons/ri/arrow-go-forward-line";
import VisualAddSectionModal from "./components/VisualAddSectionModal.vue";
import VisualInspector from "./components/VisualInspector.vue";
import VisualPresetModal from "./components/VisualPresetModal.vue";
import VisualPreview from "./components/VisualPreview.vue";
import VisualSectionList from "./components/VisualSectionList.vue";
import type { MobilePanel, VisualSettings } from "./types";
import { useThemeVisualDetail } from "./use-theme-visual-detail";
import { useThemeVisualEditor } from "./use-theme-visual-editor";
import {
  allowedSectionDefinitions,
  sectionDefinition,
} from "./visual-document";

const { t } = useI18n();
const selectedTheme = inject<Ref<Theme | undefined>>("selectedTheme", ref());

const themeName = computed(() => selectedTheme.value?.metadata.name);
const {
  data: detail,
  templates,
  hasVisual,
  isInitialLoading: detailLoading,
  isError: detailError,
  error: detailErrorValue,
  refetch: refetchDetail,
} = useThemeVisualDetail(themeName);

const {
  states,
  hasDirty,
  isDirty,
  loadDocument,
  reloadDocument,
  saveDocument,
  addSection,
  deleteSection,
  moveSection,
  toggleSectionVisibility,
  applyPreset,
  addBlock,
  deleteBlock,
  moveBlock,
  reorderSections,
  reorderBlocks,
  selectSection,
  selectBlock,
  setSectionVariant,
  updateSettings,
  updateBlockSettings,
  undo,
  redo,
} = useThemeVisualEditor(themeName);

const activeTemplateName = ref<string>();
const activeTemplate = computed(
  () =>
    templates.value.find(
      (template) => template.name === activeTemplateName.value
    ) || templates.value[0]
);

const activeState = computed(() => {
  const name = activeTemplate.value?.name;
  return name ? states[name] : undefined;
});

const manifestSections = computed<Section[]>(
  () => detail.value?.manifest?.spec?.sections || []
);

const availableSections = computed(() => {
  if (!activeTemplate.value) {
    return [];
  }
  return allowedSectionDefinitions(
    activeTemplate.value,
    manifestSections.value
  );
});

const selectedSection = computed(() =>
  activeState.value?.document.sections.find(
    (section) => section.id === activeState.value?.selectedSectionId
  )
);

const selectedDefinition = computed(() =>
  selectedSection.value
    ? sectionDefinition(availableSections.value, selectedSection.value.type)
    : undefined
);

const selectedSectionIndex = computed(
  () =>
    activeState.value?.document.sections.findIndex(
      (section) => section.id === selectedSection.value?.id
    ) ?? -1
);

const activeDirty = computed(
  () => !!activeTemplate.value && isDirty(activeTemplate.value.name)
);

const canUndo = computed(
  () => !!activeState.value && activeState.value.historyIndex > 0
);

const canRedo = computed(
  () =>
    !!activeState.value &&
    activeState.value.historyIndex < activeState.value.history.length - 1
);

const saveDisabled = computed(
  () =>
    !activeTemplate.value ||
    !activeState.value ||
    activeState.value.loading ||
    activeState.value.saving ||
    !activeDirty.value
);

const previewRef = ref<InstanceType<typeof VisualPreview>>();
const inspectorRef = ref<InstanceType<typeof VisualInspector>>();
const addSectionVisible = ref(false);
const presetVisible = ref(false);
const mobilePanel = ref<MobilePanel>("preview");
const isMobile = useMediaQuery("(max-width: 1023px)");
const liveMessage = ref("");
let liveTimer: ReturnType<typeof setTimeout> | undefined;

watch(
  templates,
  (items) => {
    if (!items.length) {
      activeTemplateName.value = undefined;
      return;
    }
    if (!items.some((item) => item.name === activeTemplateName.value)) {
      activeTemplateName.value = items[0].name;
    }
  },
  { immediate: true }
);

watch(
  activeTemplate,
  (template) => {
    if (template) {
      void loadDocument(template);
    }
  },
  { immediate: true }
);

function announce(message: string) {
  if (liveTimer) {
    clearTimeout(liveTimer);
  }
  liveMessage.value = "";
  nextTick(() => {
    liveMessage.value = message;
    liveTimer = setTimeout(() => {
      liveMessage.value = "";
    }, 3000);
  });
}

function switchTemplate(name: string) {
  if (activeTemplateName.value === name) {
    return;
  }
  activeTemplateName.value = name;
  mobilePanel.value = "pages";
  announce(
    t("core.theme.visual.announcements.page_switched", {
      page: templates.value.find((item) => item.name === name)?.label || name,
    })
  );
}

function handleSelectSection(sectionId: string) {
  if (!activeTemplate.value) {
    return;
  }
  selectSection(activeTemplate.value.name, sectionId);
  if (isMobile.value) {
    mobilePanel.value = "inspector";
  }
}

function handleSelectBlock(blockId: string | undefined) {
  if (!activeTemplate.value || !selectedSection.value) {
    return;
  }
  selectBlock(activeTemplate.value.name, selectedSection.value.id, blockId);
  if (blockId && isMobile.value) {
    mobilePanel.value = "inspector";
  }
}

function handleAddSection(definition: Section) {
  if (!activeTemplate.value) {
    return;
  }
  const created = addSection(activeTemplate.value.name, definition);
  if (!created) {
    return;
  }
  addSectionVisible.value = false;
  if (isMobile.value) {
    mobilePanel.value = "inspector";
  }
  announce(
    t("core.theme.visual.announcements.section_added", {
      label: definition.label,
    })
  );
}

function handleMoveSection(sectionId: string, offset: number) {
  if (!activeTemplate.value) {
    return;
  }
  moveSection(activeTemplate.value.name, sectionId, offset);
}

function handleDeleteSection() {
  if (!activeTemplate.value || !selectedSection.value) {
    return;
  }
  const label =
    selectedDefinition.value?.label ||
    t("core.theme.visual.unknown_section.label");
  deleteSection(activeTemplate.value.name, selectedSection.value.id);
  if (isMobile.value) {
    mobilePanel.value = "pages";
  }
  announce(t("core.theme.visual.announcements.section_deleted", { label }));
}

function handleToggleVisibility() {
  if (!activeTemplate.value || !selectedSection.value) {
    return;
  }
  toggleSectionVisibility(activeTemplate.value.name, selectedSection.value.id);
  announce(
    selectedSection.value.hidden
      ? t("core.theme.visual.announcements.section_hidden", {
          label:
            selectedDefinition.value?.label ||
            t("core.theme.visual.unknown_section.label"),
        })
      : t("core.theme.visual.announcements.section_shown", {
          label:
            selectedDefinition.value?.label ||
            t("core.theme.visual.unknown_section.label"),
        })
  );
}

function handleSetVariant(variant: string | undefined) {
  if (!activeTemplate.value || !selectedSection.value) {
    return;
  }
  setSectionVariant(
    activeTemplate.value.name,
    selectedSection.value.id,
    variant
  );
}

function handleUpdateSettings(settings: VisualSettings) {
  if (!activeTemplate.value || !selectedSection.value) {
    return;
  }
  updateSettings(activeTemplate.value.name, selectedSection.value.id, settings);
}

function handleAddBlock(definition: Block) {
  if (!activeTemplate.value || !selectedSection.value) {
    return;
  }
  addBlock(activeTemplate.value.name, selectedSection.value.id, definition);
  announce(
    t("core.theme.visual.announcements.block_added", {
      label: definition.label,
    })
  );
}

function handleDeleteBlock(blockId: string) {
  if (!activeTemplate.value || !selectedSection.value) {
    return;
  }
  deleteBlock(activeTemplate.value.name, selectedSection.value.id, blockId);
  announce(t("core.theme.visual.announcements.block_deleted"));
}

function handleMoveBlock(blockId: string, offset: number) {
  if (!activeTemplate.value || !selectedSection.value) {
    return;
  }
  moveBlock(
    activeTemplate.value.name,
    selectedSection.value.id,
    blockId,
    offset
  );
}

function handleReorderSection(sectionId: string, targetIndex: number) {
  if (!activeTemplate.value) {
    return;
  }
  if (reorderSections(activeTemplate.value.name, sectionId, targetIndex)) {
    announce(t("core.theme.visual.announcements.section_reordered"));
  }
}

function handleReorderBlock(blockId: string, targetIndex: number) {
  if (!activeTemplate.value || !selectedSection.value) {
    return;
  }
  if (
    reorderBlocks(
      activeTemplate.value.name,
      selectedSection.value.id,
      blockId,
      targetIndex
    )
  ) {
    announce(t("core.theme.visual.announcements.block_reordered"));
  }
}

function handleUpdateBlockSettings(blockId: string, settings: VisualSettings) {
  if (!activeTemplate.value || !selectedSection.value) {
    return;
  }
  updateBlockSettings(
    activeTemplate.value.name,
    selectedSection.value.id,
    blockId,
    settings
  );
}

function handleApplyPreset(preset: Preset) {
  if (!activeTemplate.value) {
    return;
  }
  applyPreset(
    activeTemplate.value.name,
    preset.sections,
    manifestSections.value
  );
  presetVisible.value = false;
  announce(
    t("core.theme.visual.announcements.preset_applied", {
      label: preset.label,
    })
  );
}

async function handleSave() {
  if (!activeTemplate.value || !activeState.value || saveDisabled.value) {
    return;
  }
  const valid = inspectorRef.value ? await inspectorRef.value.validate() : true;
  if (!valid) {
    Toast.error(t("core.theme.visual.toast.check_fields"));
    announce(t("core.theme.visual.toast.check_fields"));
    await nextTick();
    document
      .querySelector<HTMLElement>(".visual-inspector [aria-invalid='true']")
      ?.focus();
    document
      .querySelector(".visual-inspector .formkit-message")
      ?.scrollIntoView({ block: "nearest" });
    return;
  }
  const saved = await saveDocument(activeTemplate.value.name);
  if (!saved) {
    const message =
      activeState.value.error?.message ||
      t("core.common.toast.save_failed_and_retry");
    Toast.error(message);
    announce(message);
    return;
  }
  Toast.success(t("core.common.toast.save_success"));
  announce(t("core.theme.visual.announcements.saved"));
  previewRef.value?.reload();
}

function handleUndo() {
  if (!activeTemplate.value || !canUndo.value) {
    return;
  }
  undo(activeTemplate.value.name);
  announce(t("core.theme.visual.announcements.undo"));
}

function handleRedo() {
  if (!activeTemplate.value || !canRedo.value) {
    return;
  }
  redo(activeTemplate.value.name);
  announce(t("core.theme.visual.announcements.redo"));
}

function handleReload() {
  if (!activeTemplate.value) {
    return;
  }
  const template = activeTemplate.value;
  Dialog.warning({
    title: t("core.theme.visual.reload.title"),
    description: t("core.theme.visual.reload.description"),
    confirmText: t("core.theme.visual.reload.confirm"),
    confirmType: "danger",
    onConfirm: async () => {
      await reloadDocument(template);
      announce(t("core.theme.visual.announcements.reloaded"));
    },
  });
}

function confirmLeave(next: (valid?: boolean) => void) {
  if (!hasDirty.value) {
    next();
    return;
  }
  Dialog.warning({
    title: t("core.theme.visual.leave.title"),
    description: t("core.theme.visual.leave.description"),
    confirmText: t("core.theme.visual.leave.confirm"),
    confirmType: "danger",
    onConfirm: () => next(),
    onCancel: () => next(false),
  });
}

onBeforeRouteLeave((_to, _from, next) => confirmLeave(next));
onBeforeRouteUpdate((_to, _from, next) => confirmLeave(next));

function isEditableTarget(target: EventTarget | null) {
  if (!(target instanceof HTMLElement)) {
    return false;
  }
  return (
    target.isContentEditable ||
    ["INPUT", "TEXTAREA", "SELECT"].includes(target.tagName)
  );
}

useEventListener(window, "keydown", (event: KeyboardEvent) => {
  if (isEditableTarget(event.target)) {
    return;
  }
  const modifier = event.metaKey || event.ctrlKey;
  const key = event.key.toLowerCase();
  if (modifier && key === "s") {
    event.preventDefault();
    void handleSave();
    return;
  }
  if (modifier && key === "z") {
    event.preventDefault();
    if (event.shiftKey) {
      handleRedo();
    } else {
      handleUndo();
    }
    return;
  }
  if (modifier && key === "y") {
    event.preventDefault();
    handleRedo();
    return;
  }
  if (event.altKey && event.key === "ArrowUp" && selectedSection.value) {
    event.preventDefault();
    handleMoveSection(selectedSection.value.id, -1);
    return;
  }
  if (event.altKey && event.key === "ArrowDown" && selectedSection.value) {
    event.preventDefault();
    handleMoveSection(selectedSection.value.id, 1);
  }
});

const detailNotFound = computed(
  () =>
    isAxiosError(detailErrorValue.value) &&
    detailErrorValue.value.response?.status === 404
);

const panelClass = (panel: MobilePanel) =>
  mobilePanel.value === panel ? "flex" : "hidden lg:flex";

const mobileTabs: { id: MobilePanel; label: string }[] = [
  { id: "pages", label: t("core.theme.visual.mobile.pages") },
  { id: "preview", label: t("core.theme.visual.mobile.preview") },
  { id: "inspector", label: t("core.theme.visual.mobile.inspector") },
];

onBeforeUnmount(() => {
  if (liveTimer) {
    clearTimeout(liveTimer);
  }
});
</script>

<template>
  <div
    class="visual-editor bg-surface text-foreground flex h-[calc(100dvh-17rem)] min-h-[34rem] flex-col overflow-hidden"
  >
    <div
      class="border-border flex min-h-12 flex-wrap items-center justify-between gap-2 border-b px-3 py-2"
    >
      <div class="flex min-w-0 items-center gap-2">
        <span
          class="bg-surface-muted text-foreground-secondary flex size-7 flex-none items-center justify-center rounded-full"
        >
          <IconPages class="size-4" />
        </span>
        <div class="min-w-0">
          <div class="flex items-center gap-2">
            <span class="text-foreground truncate text-sm font-medium">
              {{ activeTemplate?.label || $t("core.theme.visual.title") }}
            </span>
            <span
              v-if="activeDirty"
              class="bg-warning-soft text-warning-strong rounded-full px-1.5 py-0.5 text-xs"
            >
              {{ $t("core.theme.visual.unsaved") }}
            </span>
          </div>
          <span
            v-if="activeTemplate?.route"
            class="text-foreground-muted block truncate font-mono text-xs"
          >
            {{ activeTemplate.route }}
          </span>
        </div>
      </div>

      <div class="flex items-center gap-1">
        <VButton
          :aria-label="$t('core.theme.visual.actions.undo')"
          :disabled="!canUndo"
          shape="circle"
          size="sm"
          variant="ghost"
          @click="handleUndo"
        >
          <template #icon>
            <RiArrowGoBackLine />
          </template>
        </VButton>
        <VButton
          :aria-label="$t('core.theme.visual.actions.redo')"
          :disabled="!canRedo"
          shape="circle"
          size="sm"
          variant="ghost"
          @click="handleRedo"
        >
          <template #icon>
            <RiArrowGoForwardLine />
          </template>
        </VButton>
        <VButton
          :aria-label="$t('core.theme.visual.actions.reload')"
          :disabled="!activeTemplate"
          shape="circle"
          size="sm"
          variant="ghost"
          @click="handleReload"
        >
          <template #icon>
            <IconRefreshLine />
          </template>
        </VButton>
        <VButton
          v-permission="['system:themes:manage']"
          :disabled="saveDisabled"
          :loading="activeState?.saving"
          color="primary"
          size="sm"
          @click="handleSave"
        >
          <template #icon>
            <IconSave />
          </template>
          {{ $t("core.common.buttons.save") }}
        </VButton>
      </div>
    </div>

    <div
      class="border-border flex border-b lg:hidden"
      role="tablist"
      :aria-label="$t('core.theme.visual.mobile.label')"
    >
      <button
        v-for="tab in mobileTabs"
        :key="tab.id"
        class="flex-1 px-3 py-2 text-xs font-medium transition-colors"
        :class="
          mobilePanel === tab.id
            ? 'bg-surface-selected text-foreground'
            : 'text-foreground-muted'
        "
        type="button"
        role="tab"
        :aria-selected="mobilePanel === tab.id"
        @click="mobilePanel = tab.id"
      >
        {{ tab.label }}
      </button>
    </div>

    <div
      v-if="activeState?.error"
      class="border-border bg-danger-soft text-danger-strong flex flex-wrap items-center justify-between gap-2 border-b px-3 py-2 text-xs"
    >
      <span class="flex min-w-0 items-center gap-2">
        <IconErrorWarning class="size-4 flex-none" />
        <span class="min-w-0">
          {{
            activeState.error.status === 409
              ? $t("core.theme.visual.error.conflict")
              : activeState.error.message
          }}
        </span>
      </span>
      <VButton
        v-if="activeState.error.status === 409"
        size="sm"
        @click="handleReload"
      >
        {{ $t("core.theme.visual.error.reload") }}
      </VButton>
    </div>

    <div
      v-if="detailLoading || (activeState?.loading && !activeState.loaded)"
      class="flex flex-1 items-center justify-center"
    >
      <VLoading />
    </div>
    <div
      v-else-if="detailError && !hasVisual"
      class="flex flex-1 items-center justify-center p-6"
    >
      <VEmpty
        :title="
          detailNotFound
            ? $t('core.theme.visual.unavailable.title')
            : $t('core.common.status.loading_error')
        "
        :message="
          detailNotFound
            ? $t('core.theme.visual.unavailable.message')
            : undefined
        "
      >
        <template #actions>
          <VButton v-if="!detailNotFound" @click="refetchDetail()">
            {{ $t("core.common.buttons.retry") }}
          </VButton>
        </template>
      </VEmpty>
    </div>
    <div
      v-else-if="!hasVisual"
      class="flex flex-1 items-center justify-center p-6"
    >
      <VEmpty
        :title="$t('core.theme.visual.unavailable.title')"
        :message="$t('core.theme.visual.unavailable.message')"
      />
    </div>
    <div
      v-else-if="
        activeState?.error &&
        activeState.error.status !== 409 &&
        !activeState.loaded
      "
      class="flex flex-1 items-center justify-center p-6"
    >
      <VEmpty
        :title="$t('core.common.status.loading_error')"
        :message="activeState.error.message"
      >
        <template #actions>
          <VButton @click="handleReload">
            {{ $t("core.common.buttons.retry") }}
          </VButton>
        </template>
      </VEmpty>
    </div>
    <div
      v-else-if="activeTemplate && activeState"
      class="grid min-h-0 flex-1 lg:grid-cols-[17rem_minmax(0,1fr)_22rem]"
    >
      <aside
        class="border-border bg-surface min-h-0 flex-col border-r"
        :class="panelClass('pages')"
        :aria-label="$t('core.theme.visual.pages.title')"
      >
        <div class="border-border border-b p-2">
          <p
            class="text-foreground-muted mb-1.5 px-1 text-xs font-semibold tracking-wide uppercase"
          >
            {{ $t("core.theme.visual.pages.title") }}
          </p>
          <button
            v-for="template in templates"
            :key="template.name"
            class="rounded-base flex w-full items-center gap-2 px-2 py-2 text-left transition-colors"
            :class="
              template.name === activeTemplate.name
                ? 'bg-surface-selected'
                : 'hover:bg-surface-hover-subtle'
            "
            type="button"
            :aria-current="
              template.name === activeTemplate.name ? 'page' : undefined
            "
            @click="switchTemplate(template.name)"
          >
            <span
              class="relative flex size-6 flex-none items-center justify-center rounded-full"
              :class="
                template.name === activeTemplate.name
                  ? 'bg-primary text-primary-foreground'
                  : 'bg-surface-muted text-foreground-secondary'
              "
            >
              <IconPages class="size-3.5" />
              <span
                v-if="isDirty(template.name)"
                class="bg-warning-strong border-surface absolute -top-0.5 -right-0.5 size-2 rounded-full border"
                :aria-label="$t('core.theme.visual.unsaved')"
              />
            </span>
            <span class="min-w-0">
              <span class="text-foreground block truncate text-sm">
                {{ template.label }}
              </span>
              <span
                class="text-foreground-muted block truncate font-mono text-xs"
              >
                {{ template.route || template.name }}
              </span>
            </span>
          </button>
        </div>

        <VisualSectionList
          :definitions="availableSections"
          :dirty="activeDirty"
          :document="activeState.document"
          :loading="activeState.loading"
          :selected-section-id="activeState.selectedSectionId"
          :template="activeTemplate"
          @add="addSectionVisible = true"
          @move="handleMoveSection"
          @presets="presetVisible = true"
          @reorder="handleReorderSection"
          @select="handleSelectSection"
        />
      </aside>

      <main
        class="min-h-0 min-w-0 flex-col"
        :class="panelClass('preview')"
        :aria-label="$t('core.theme.visual.preview.title')"
      >
        <VisualPreview
          ref="previewRef"
          :dirty="activeDirty"
          :document="activeState.document"
          :selected-section-id="activeState.selectedSectionId"
          :template="activeTemplate"
          :theme-name="themeName || ''"
          @select-section="handleSelectSection"
        />
      </main>

      <aside
        class="visual-inspector border-border bg-surface min-h-0 flex-col border-l"
        :class="panelClass('inspector')"
        :aria-label="$t('core.theme.visual.inspector.title')"
      >
        <VisualInspector
          ref="inspectorRef"
          :definition="selectedDefinition"
          :external-revision="activeState.externalRevision"
          :section="selectedSection"
          :section-count="activeState.document.sections.length"
          :section-index="selectedSectionIndex"
          :selected-block-id="activeState.selectedBlockId"
          :template="activeTemplate"
          @add-block="handleAddBlock"
          @delete-block="handleDeleteBlock"
          @delete-section="handleDeleteSection"
          @move-block="handleMoveBlock"
          @reorder-block="handleReorderBlock"
          @move-section="
            selectedSection && handleMoveSection(selectedSection.id, $event)
          "
          @select-block="handleSelectBlock"
          @set-variant="handleSetVariant"
          @toggle-visibility="handleToggleVisibility"
          @update-block-settings="handleUpdateBlockSettings"
          @update-settings="handleUpdateSettings"
        />
      </aside>
    </div>

    <VisualAddSectionModal
      v-if="addSectionVisible && activeState"
      :definitions="availableSections"
      :document="activeState.document"
      @add="handleAddSection"
      @close="addSectionVisible = false"
    />
    <VisualPresetModal
      v-if="presetVisible && activeTemplate"
      :definitions="manifestSections"
      :sections="activeState?.document.sections || []"
      :template="activeTemplate"
      @apply="handleApplyPreset"
      @close="presetVisible = false"
    />

    <div class="sr-only" aria-live="polite" aria-atomic="true">
      {{ liveMessage }}
    </div>
  </div>
</template>
