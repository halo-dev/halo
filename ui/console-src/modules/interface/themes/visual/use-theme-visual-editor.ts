import type { Block, Section, Template } from "@halo-dev/api-client";
import { consoleApiClient } from "@halo-dev/api-client";
import { useEventListener } from "@vueuse/core";
import { isAxiosError } from "axios";
import { computed, reactive, watch, type Ref } from "vue";
import type {
  VisualBlock,
  VisualDocumentState,
  VisualError,
  VisualSection,
} from "./types";
import {
  canAddBlock,
  canAddSection,
  countBlocks,
  moveItem,
  moveItemTo,
  newBlock,
  newSection,
  newSectionsFromPreset,
  normalizeDocument,
  parseSnapshot,
  serializeDocument,
} from "./visual-document";

const HISTORY_LIMIT = 50;
const HISTORY_DELAY = 450;

export function useThemeVisualEditor(themeName: Ref<string | undefined>) {
  const states = reactive<Record<string, VisualDocumentState>>({});
  const pendingHistory = new Map<string, ReturnType<typeof setTimeout>>();

  const isDirty = (templateName: string) => {
    const state = states[templateName];
    return !!state && serializeDocument(state.document) !== state.savedSnapshot;
  };

  const hasDirty = computed(() =>
    Object.keys(states).some((templateName) => isDirty(templateName))
  );

  const scheduleHistory = (templateName: string) => {
    const existing = pendingHistory.get(templateName);
    if (existing) {
      clearTimeout(existing);
    }
    pendingHistory.set(
      templateName,
      setTimeout(() => {
        pendingHistory.delete(templateName);
        commitHistory(templateName);
      }, HISTORY_DELAY)
    );
  };

  const commitHistory = (templateName: string) => {
    const state = states[templateName];
    if (!state) {
      return;
    }
    const snapshot = serializeDocument(state.document);
    if (state.history[state.historyIndex] === snapshot) {
      return;
    }
    state.history = state.history.slice(0, state.historyIndex + 1);
    state.history.push(snapshot);
    if (state.history.length > HISTORY_LIMIT) {
      state.history.shift();
    }
    state.historyIndex = state.history.length - 1;
  };

  watch(
    states,
    () => {
      for (const [templateName, state] of Object.entries(states)) {
        if (
          !state.loading &&
          serializeDocument(state.document) !==
            state.history[state.historyIndex]
        ) {
          scheduleHistory(templateName);
        }
      }
    },
    { deep: true }
  );

  useEventListener(window, "beforeunload", (event: BeforeUnloadEvent) => {
    if (!hasDirty.value) {
      return;
    }
    event.preventDefault();
    event.returnValue = "";
  });

  const loadDocument = async (template: Template): Promise<void> => {
    if (!themeName.value) {
      return;
    }
    if (states[template.name] && !states[template.name].error) {
      return;
    }
    const existing = states[template.name];
    if (existing) {
      existing.loading = true;
      existing.error = undefined;
    } else {
      states[template.name] = {
        template,
        document: normalizeDocument(undefined, template.name),
        savedSnapshot: "",
        revision: "",
        history: [],
        historyIndex: 0,
        loaded: false,
        loading: true,
        saving: false,
        externalRevision: 0,
      };
    }
    const state = states[template.name];
    try {
      const { data } =
        await consoleApiClient.theme.visual.fetchThemeVisualDocument({
          name: themeName.value,
          templateName: template.name,
        });
      const document = normalizeDocument(data.document, template.name);
      const snapshot = serializeDocument(document);
      state.template = data.template || template;
      state.document = document;
      state.savedSnapshot = snapshot;
      state.revision = data.revision || "";
      state.history = [snapshot];
      state.historyIndex = 0;
      state.selectedSectionId = document.sections[0]?.id;
      state.loaded = true;
      state.loading = false;
      state.error = undefined;
      state.externalRevision++;
    } catch (error) {
      state.loading = false;
      state.error = describeError(error);
    }
  };

  const reloadDocument = async (template: Template): Promise<void> => {
    if (pendingHistory.has(template.name)) {
      clearTimeout(pendingHistory.get(template.name));
      pendingHistory.delete(template.name);
    }
    delete states[template.name];
    await loadDocument(template);
  };

  const saveDocument = async (templateName: string): Promise<boolean> => {
    const state = states[templateName];
    if (!state || !themeName.value) {
      return false;
    }
    state.saving = true;
    state.error = undefined;
    try {
      const { data } =
        await consoleApiClient.theme.visual.saveThemeVisualDocument({
          name: themeName.value,
          templateName,
          saveThemeVisualDocumentRequest: {
            document: state.document,
            expectedRevision: state.revision,
          },
        });
      state.revision = data.revision || state.revision;
      state.savedSnapshot = serializeDocument(state.document);
      state.template = data.template || state.template;
      return true;
    } catch (error) {
      state.error = describeError(error);
      return false;
    } finally {
      state.saving = false;
    }
  };

  const pushHistory = (templateName: string) => {
    if (pendingHistory.has(templateName)) {
      clearTimeout(pendingHistory.get(templateName));
      pendingHistory.delete(templateName);
    }
    commitHistory(templateName);
  };

  const undo = (templateName: string) => {
    const state = states[templateName];
    if (!state || state.historyIndex <= 0) {
      return;
    }
    state.historyIndex--;
    state.document = parseSnapshot(state.history[state.historyIndex]);
    state.externalRevision++;
  };

  const redo = (templateName: string) => {
    const state = states[templateName];
    if (!state || state.historyIndex >= state.history.length - 1) {
      return;
    }
    state.historyIndex++;
    state.document = parseSnapshot(state.history[state.historyIndex]);
    state.externalRevision++;
  };

  const addSection = (
    templateName: string,
    definition: Section
  ): VisualSection | undefined => {
    const state = states[templateName];
    if (!state || !canAddSection(state.document, definition)) {
      return undefined;
    }
    const section = newSection(definition);
    const selectedIndex = state.document.sections.findIndex(
      (item) => item.id === state.selectedSectionId
    );
    const insertAt =
      selectedIndex >= 0 ? selectedIndex + 1 : state.document.sections.length;
    state.document.sections.splice(insertAt, 0, section);
    state.selectedSectionId = section.id;
    state.selectedBlockId = undefined;
    pushHistory(templateName);
    return section;
  };

  const deleteSection = (templateName: string, sectionId: string) => {
    const state = states[templateName];
    if (!state) {
      return;
    }
    const index = state.document.sections.findIndex(
      (section) => section.id === sectionId
    );
    if (index < 0) {
      return;
    }
    state.document.sections.splice(index, 1);
    const next =
      state.document.sections[index] || state.document.sections[index - 1];
    state.selectedSectionId = next?.id;
    state.selectedBlockId = undefined;
    pushHistory(templateName);
  };

  const moveSection = (
    templateName: string,
    sectionId: string,
    offset: number
  ) => {
    const state = states[templateName];
    if (!state) {
      return;
    }
    const index = state.document.sections.findIndex(
      (section) => section.id === sectionId
    );
    if (moveItem(state.document.sections, index, offset)) {
      pushHistory(templateName);
    }
  };

  const toggleSectionVisibility = (templateName: string, sectionId: string) => {
    const section = findSection(states[templateName], sectionId);
    if (!section) {
      return;
    }
    section.hidden = !section.hidden;
    pushHistory(templateName);
  };

  const applyPreset = (
    templateName: string,
    instances: Parameters<typeof newSectionsFromPreset>[0],
    definitions: Section[]
  ) => {
    const state = states[templateName];
    if (!state) {
      return;
    }
    state.document.sections = newSectionsFromPreset(instances, definitions);
    state.selectedSectionId = state.document.sections[0]?.id;
    state.selectedBlockId = undefined;
    state.externalRevision++;
    pushHistory(templateName);
  };

  const addBlock = (
    templateName: string,
    sectionId: string,
    definition: Block
  ) => {
    const state = states[templateName];
    const section = findSection(states[templateName], sectionId);
    if (
      !state ||
      !section ||
      !definition ||
      !canAddBlock(section, definition)
    ) {
      return;
    }
    const block = newBlock(
      definition,
      countBlocks(section, definition.type),
      undefined,
      section.variant
    );
    section.blocks.push(block);
    state.selectedBlockId = block.id;
    pushHistory(templateName);
  };

  const deleteBlock = (
    templateName: string,
    sectionId: string,
    blockId: string
  ) => {
    const section = findSection(states[templateName], sectionId);
    if (!section) {
      return;
    }
    const index = section.blocks.findIndex((block) => block.id === blockId);
    if (index >= 0) {
      section.blocks.splice(index, 1);
      const next = section.blocks[index] || section.blocks[index - 1];
      const state = states[templateName];
      if (state?.selectedBlockId === blockId) {
        state.selectedBlockId = next?.id;
      }
      pushHistory(templateName);
    }
  };

  const moveBlock = (
    templateName: string,
    sectionId: string,
    blockId: string,
    offset: number
  ) => {
    const section = findSection(states[templateName], sectionId);
    if (!section) {
      return;
    }
    const index = section.blocks.findIndex((block) => block.id === blockId);
    if (moveItem(section.blocks, index, offset)) {
      pushHistory(templateName);
    }
  };

  const reorderSections = (
    templateName: string,
    sectionId: string,
    targetIndex: number
  ): boolean => {
    const state = states[templateName];
    if (!state) {
      return false;
    }
    const sections = state.document.sections;
    const index = sections.findIndex((section) => section.id === sectionId);
    if (moveItemTo(sections, index, targetIndex)) {
      pushHistory(templateName);
      return true;
    }
    return false;
  };

  const reorderBlocks = (
    templateName: string,
    sectionId: string,
    blockId: string,
    targetIndex: number
  ): boolean => {
    const section = findSection(states[templateName], sectionId);
    if (!section) {
      return false;
    }
    const index = section.blocks.findIndex((block) => block.id === blockId);
    if (moveItemTo(section.blocks, index, targetIndex)) {
      pushHistory(templateName);
      return true;
    }
    return false;
  };

  const selectSection = (
    templateName: string,
    sectionId: string | undefined
  ) => {
    const state = states[templateName];
    if (state) {
      state.selectedSectionId = sectionId;
      state.selectedBlockId = undefined;
    }
  };

  const selectBlock = (
    templateName: string,
    sectionId: string,
    blockId: string | undefined
  ) => {
    const state = states[templateName];
    if (state) {
      state.selectedSectionId = sectionId;
      state.selectedBlockId = blockId;
    }
  };

  const setSectionVariant = (
    templateName: string,
    sectionId: string,
    variant: string | undefined
  ) => {
    const state = states[templateName];
    const section = findSection(state, sectionId);
    if (!state || !section || section.variant === variant) {
      return;
    }
    section.variant = variant;
    state.externalRevision++;
    pushHistory(templateName);
  };

  const updateSettings = (
    templateName: string,
    sectionId: string,
    values: Record<string, unknown>
  ) => {
    const section = findSection(states[templateName], sectionId);
    if (section) {
      Object.assign(section.settings, values);
    }
  };

  const updateBlockSettings = (
    templateName: string,
    sectionId: string,
    blockId: string,
    values: Record<string, unknown>
  ) => {
    const block = findBlock(states[templateName], sectionId, blockId);
    if (block) {
      Object.assign(block.settings, values);
    }
  };

  return {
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
    pushHistory,
  };
}

function findSection(
  state: VisualDocumentState | undefined,
  sectionId: string
): VisualSection | undefined {
  return state?.document.sections.find((section) => section.id === sectionId);
}

function findBlock(
  state: VisualDocumentState | undefined,
  sectionId: string,
  blockId: string
): VisualBlock | undefined {
  return findSection(state, sectionId)?.blocks.find(
    (block) => block.id === blockId
  );
}

function describeError(error: unknown): VisualError {
  if (isAxiosError(error)) {
    const status = error.response?.status;
    const data = error.response?.data as
      | { detail?: string; title?: string; message?: string }
      | undefined;
    return {
      status,
      message: data?.detail || data?.title || data?.message || error.message,
    };
  }
  if (error instanceof Error) {
    return { message: error.message };
  }
  return { message: String(error) };
}
