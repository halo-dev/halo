<script lang="ts" setup>
import type { Section, Template } from "@halo-dev/api-client";
import {
  IconAddCircle,
  IconArrowDownLine,
  IconArrowUpLine,
  IconEyeOff,
  IconList,
  IconMagic,
  VButton,
} from "@halo-dev/components";
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";
import type { VisualDocument, VisualSection } from "../types";

const props = defineProps<{
  document: VisualDocument;
  template: Template;
  definitions: Section[];
  selectedSectionId?: string;
  dirty: boolean;
  loading: boolean;
}>();

const emit = defineEmits<{
  (event: "select", sectionId: string): void;
  (event: "add"): void;
  (event: "presets"): void;
  (event: "move", sectionId: string, offset: number): void;
  (event: "reorder", sectionId: string, targetIndex: number): void;
}>();

const { t } = useI18n();

const definitionMap = computed(
  () => new Map(props.definitions.map((item) => [item.type, item]))
);

function sectionTitle(section: VisualSection) {
  const title = section.settings?.title;
  return typeof title === "string" && title.trim() ? title.trim() : undefined;
}

interface SectionRow {
  section: VisualSection;
  definition?: Section;
  label: string;
  detail?: string;
  hidden: boolean;
  index: number;
}

const rows = computed<SectionRow[]>(() =>
  props.document.sections.map((section, index) => {
    const definition = definitionMap.value.get(section.type);
    const title = sectionTitle(section);
    const variant = definition?.variants?.find(
      (item) => item.value === section.variant
    );
    const blockCount = section.blocks.length;
    const details = [
      title ? definition?.label : undefined,
      variant?.label,
      blockCount
        ? t(
            "core.theme.visual.sections.block_count",
            { count: blockCount },
            blockCount
          )
        : undefined,
    ].filter(Boolean);
    return {
      section,
      definition,
      label:
        title ||
        definition?.label ||
        t("core.theme.visual.unknown_section.label"),
      detail: details.join(" · "),
      hidden: section.hidden === true,
      index,
    };
  })
);

const draggingId = ref<string>();
const dragOverIndex = ref<number>();

function handleDragStart(event: DragEvent, row: SectionRow) {
  draggingId.value = row.section.id;
  dragOverIndex.value = row.index;
  if (event.dataTransfer) {
    event.dataTransfer.effectAllowed = "move";
    event.dataTransfer.setData("text/plain", row.section.id);
  }
}

function handleDragOver(event: DragEvent, index: number) {
  if (!draggingId.value) {
    return;
  }
  event.preventDefault();
  if (event.dataTransfer) {
    event.dataTransfer.dropEffect = "move";
  }
  dragOverIndex.value = index;
}

function handleDrop(index: number) {
  const sectionId = draggingId.value;
  resetDrag();
  if (sectionId) {
    emit("reorder", sectionId, index);
  }
}

function resetDrag() {
  draggingId.value = undefined;
  dragOverIndex.value = undefined;
}
</script>

<template>
  <div class="flex min-h-0 flex-1 flex-col">
    <div
      class="border-border flex items-center justify-between border-b px-3 py-2.5"
    >
      <div class="flex items-center gap-2">
        <span
          class="text-foreground text-xs font-semibold tracking-wide uppercase"
        >
          {{ $t("core.theme.visual.sections.title") }}
        </span>
        <span
          class="bg-surface-muted text-foreground-muted rounded-full px-1.5 text-xs"
        >
          {{ document.sections.length }}
        </span>
        <span
          v-if="dirty"
          class="bg-warning-soft text-warning-strong rounded-full px-1.5 text-xs"
        >
          {{ $t("core.theme.visual.unsaved") }}
        </span>
      </div>
      <VButton
        v-permission="['system:themes:manage']"
        :aria-label="$t('core.theme.visual.add_section.action')"
        :disabled="loading"
        shape="circle"
        size="sm"
        variant="ghost"
        @click="emit('add')"
      >
        <template #icon>
          <IconAddCircle />
        </template>
      </VButton>
    </div>

    <ol
      class="min-h-0 flex-1 space-y-1 overflow-y-auto p-2"
      :aria-label="$t('core.theme.visual.sections.title')"
    >
      <li
        v-for="row in rows"
        :key="row.section.id"
        @dragover="handleDragOver($event, row.index)"
        @drop.prevent="handleDrop(row.index)"
      >
        <div
          class="rounded-base group flex items-center gap-1 transition-colors"
          :class="
            dragOverIndex === row.index &&
            draggingId &&
            draggingId !== row.section.id
              ? 'ring-primary bg-surface-selected ring-1'
              : row.section.id === selectedSectionId
                ? 'bg-surface-selected'
                : 'hover:bg-surface-hover-subtle'
          "
        >
          <span
            class="text-foreground-muted flex flex-none cursor-grab items-center pl-1.5 opacity-100 active:cursor-grabbing sm:opacity-0 sm:group-focus-within:opacity-100 sm:group-hover:opacity-100"
            draggable="true"
            aria-hidden="true"
            @dragstart.stop="handleDragStart($event, row)"
            @dragend="resetDrag"
          >
            <IconList class="size-3.5" />
          </span>
          <button
            class="min-w-0 flex-1 px-2 py-2 text-left"
            type="button"
            :aria-current="
              row.section.id === selectedSectionId ? 'true' : undefined
            "
            @click="emit('select', row.section.id)"
          >
            <span class="flex items-center gap-1.5">
              <span
                class="truncate text-sm"
                :class="
                  row.definition
                    ? 'text-foreground font-medium'
                    : 'text-foreground-muted'
                "
              >
                {{ row.label }}
              </span>
              <IconEyeOff
                v-if="row.hidden"
                class="text-foreground-muted size-3.5 flex-none"
                :aria-label="$t('core.theme.visual.sections.hidden')"
              />
            </span>
            <span
              v-if="row.detail || row.definition?.description"
              class="text-foreground-muted mt-0.5 block truncate text-xs"
            >
              {{ row.detail || row.definition?.description }}
            </span>
            <span
              v-if="!row.definition"
              class="text-foreground-subtle mt-0.5 block truncate font-mono text-xs"
            >
              {{ row.section.type }}
            </span>
          </button>
          <div
            class="flex flex-none items-center pr-1 opacity-100 sm:opacity-0 sm:group-focus-within:opacity-100 sm:group-hover:opacity-100"
          >
            <VButton
              :aria-label="$t('core.theme.visual.actions.move_up')"
              :disabled="row.index === 0"
              shape="circle"
              size="sm"
              variant="ghost"
              @click="emit('move', row.section.id, -1)"
            >
              <template #icon>
                <IconArrowUpLine />
              </template>
            </VButton>
            <VButton
              :aria-label="$t('core.theme.visual.actions.move_down')"
              :disabled="row.index === rows.length - 1"
              shape="circle"
              size="sm"
              variant="ghost"
              @click="emit('move', row.section.id, 1)"
            >
              <template #icon>
                <IconArrowDownLine />
              </template>
            </VButton>
          </div>
        </div>
      </li>
    </ol>

    <div class="border-border border-t p-2">
      <VButton
        v-permission="['system:themes:manage']"
        class="w-full"
        :disabled="loading"
        @click="emit('add')"
      >
        <template #icon>
          <IconAddCircle />
        </template>
        {{ $t("core.theme.visual.add_section.action") }}
      </VButton>
      <VButton
        v-if="template.presets?.length"
        v-permission="['system:themes:manage']"
        class="mt-2 w-full"
        :disabled="loading"
        @click="emit('presets')"
      >
        <template #icon>
          <IconMagic />
        </template>
        {{ $t("core.theme.visual.presets.action") }}
      </VButton>
    </div>
  </div>
</template>
