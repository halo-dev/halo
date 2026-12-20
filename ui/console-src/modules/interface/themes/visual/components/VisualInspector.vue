<script lang="ts" setup>
import type { Block, Section, Template } from "@halo-dev/api-client";
import {
  Dialog,
  IconAddCircle,
  IconArrowDownLine,
  IconArrowUpLine,
  IconClipboardLine,
  IconDeleteBin,
  IconErrorWarning,
  IconEyeOff,
  IconList,
  Toast,
  VButton,
  VEmpty,
  VSwitch,
} from "@halo-dev/components";
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";
import RiDownload2Line from "~icons/ri/download-2-line";
import type {
  VisualBlock,
  VisualField,
  VisualSection,
  VisualSettings,
} from "../types";
import {
  canAddBlock,
  effectiveSectionSettings,
  sectionVariant,
} from "../visual-document";
import VisualDocumentForm from "./VisualDocumentForm.vue";

const props = defineProps<{
  section?: VisualSection;
  definition?: Section;
  template: Template;
  sectionIndex: number;
  sectionCount: number;
  selectedBlockId?: string;
  externalRevision: number;
}>();

const emit = defineEmits<{
  (event: "update-settings", settings: VisualSettings): void;
  (event: "set-variant", variant: string | undefined): void;
  (event: "toggle-visibility"): void;
  (event: "move-section", offset: number): void;
  (event: "delete-section"): void;
  (event: "select-block", blockId: string | undefined): void;
  (
    event: "update-block-settings",
    blockId: string,
    settings: VisualSettings
  ): void;
  (event: "add-block", definition: Block): void;
  (event: "delete-block", blockId: string): void;
  (event: "move-block", blockId: string, offset: number): void;
  (event: "reorder-block", blockId: string, targetIndex: number): void;
}>();

const { t } = useI18n();

const draggingBlockId = ref<string>();
const dragOverBlockIndex = ref<number>();

const sectionFormRef = ref<InstanceType<typeof VisualDocumentForm>>();
const blockFormRef = ref<
  | InstanceType<typeof VisualDocumentForm>
  | InstanceType<typeof VisualDocumentForm>[]
>();

const definitionFields = computed(
  () => (props.definition?.fields || []) as unknown as VisualField[]
);

const resolvedVariant = computed(() => {
  if (!props.section || !props.definition) {
    return undefined;
  }
  return props.section.variant || sectionVariant(props.definition);
});

const sectionSettings = computed(() => {
  if (!props.section) {
    return {};
  }
  return effectiveSectionSettings(
    definitionFields.value,
    props.section.settings,
    resolvedVariant.value
  );
});

const blocks = computed(() => props.section?.blocks || []);

const selectedBlock = computed(() =>
  blocks.value.find((block) => block.id === props.selectedBlockId)
);

const selectedBlockDefinition = computed(() =>
  props.definition?.blocks?.find(
    (block) => block.type === selectedBlock.value?.type
  )
);

const selectedBlockFields = computed(
  () =>
    (selectedBlockDefinition.value?.fields || []) as unknown as VisualField[]
);

const selectedBlockSettings = computed(() => {
  if (!selectedBlock.value) {
    return {};
  }
  return effectiveSectionSettings(
    selectedBlockFields.value,
    selectedBlock.value.settings,
    resolvedVariant.value
  );
});

const addableBlocks = computed(() =>
  (props.definition?.blocks || []).map((definition) => ({
    definition,
    available: props.section ? canAddBlock(props.section, definition) : false,
  }))
);

const rawSection = computed(() => JSON.stringify(props.section || {}, null, 2));

const rawBlock = computed(() =>
  JSON.stringify(selectedBlock.value || {}, null, 2)
);

async function copyJson(payload: string) {
  try {
    await navigator.clipboard.writeText(payload);
    Toast.success(t("core.theme.visual.inspector.raw_copied"));
  } catch {
    Toast.error(t("core.theme.visual.inspector.copy_failed"));
  }
}

function downloadJson(payload: string, filename: string) {
  const blob = new Blob([payload], { type: "application/json" });
  const href = URL.createObjectURL(blob);
  const anchor = document.createElement("a");
  anchor.href = href;
  anchor.download = filename;
  anchor.click();
  URL.revokeObjectURL(href);
}

function blockName(block: VisualBlock) {
  return (
    props.definition?.blocks?.find((item) => item.type === block.type)?.label ||
    t("core.theme.visual.unknown_block.label")
  );
}

function blockTitle(block: VisualBlock) {
  const title = block.settings?.title;
  return typeof title === "string" && title.trim()
    ? title.trim()
    : blockName(block);
}

function blockSubtitle(block: VisualBlock, index: number) {
  const label = props.definition?.blocks?.find(
    (item) => item.type === block.type
  )?.label;
  const order = t("core.theme.visual.inspector.block_order", {
    index: index + 1,
  });
  return label ? `${label} · ${order}` : `${block.type} · ${order}`;
}

function handleDeleteSection() {
  if (!props.section) {
    return;
  }
  Dialog.warning({
    title: t("core.theme.visual.inspector.delete_section_title"),
    description: props.definition
      ? t("core.theme.visual.inspector.delete_section_description")
      : t("core.theme.visual.inspector.delete_unknown_section_description"),
    confirmText: t("core.theme.visual.actions.delete"),
    confirmType: "danger",
    onConfirm: () => emit("delete-section"),
  });
}

function handleDeleteBlock(block: VisualBlock) {
  Dialog.warning({
    title: t("core.theme.visual.inspector.delete_block_title"),
    description: t(
      props.definition?.blocks?.some((item) => item.type === block.type)
        ? "core.theme.visual.inspector.delete_block_description"
        : "core.theme.visual.inspector.delete_unknown_block_description"
    ),
    confirmText: t("core.theme.visual.actions.delete"),
    confirmType: "danger",
    onConfirm: () => emit("delete-block", block.id),
  });
}

function handleBlockDragStart(event: DragEvent, block: VisualBlock) {
  draggingBlockId.value = block.id;
  if (event.dataTransfer) {
    event.dataTransfer.effectAllowed = "move";
    event.dataTransfer.setData("text/plain", block.id);
  }
}

function handleBlockDragOver(event: DragEvent, index: number) {
  if (!draggingBlockId.value) {
    return;
  }
  event.preventDefault();
  if (event.dataTransfer) {
    event.dataTransfer.dropEffect = "move";
  }
  dragOverBlockIndex.value = index;
}

function handleBlockDrop(index: number) {
  const blockId = draggingBlockId.value;
  resetBlockDrag();
  if (blockId) {
    emit("reorder-block", blockId, index);
  }
}

function resetBlockDrag() {
  draggingBlockId.value = undefined;
  dragOverBlockIndex.value = undefined;
}

async function validate(): Promise<boolean> {
  let valid = true;
  if (sectionFormRef.value) {
    valid = (await sectionFormRef.value.validate()) && valid;
  }
  const blockForms = Array.isArray(blockFormRef.value)
    ? blockFormRef.value
    : blockFormRef.value
      ? [blockFormRef.value]
      : [];
  for (const form of blockForms) {
    valid = (await form.validate()) && valid;
  }
  return valid;
}

defineExpose({
  validate,
});
</script>

<template>
  <div class="flex h-full min-h-0 flex-col">
    <div
      v-if="section"
      class="border-border flex min-h-11 items-center justify-between gap-2 border-b px-3 py-2"
    >
      <div class="min-w-0">
        <p class="text-foreground truncate text-sm font-medium">
          {{
            definition?.label || $t("core.theme.visual.unknown_section.label")
          }}
        </p>
        <p class="text-foreground-muted truncate font-mono text-xs">
          {{ section.type }}
        </p>
      </div>
      <div class="flex flex-none items-center">
        <VButton
          :aria-label="$t('core.theme.visual.actions.move_up')"
          :disabled="sectionIndex === 0"
          shape="circle"
          size="sm"
          variant="ghost"
          @click="emit('move-section', -1)"
        >
          <template #icon>
            <IconArrowUpLine />
          </template>
        </VButton>
        <VButton
          :aria-label="$t('core.theme.visual.actions.move_down')"
          :disabled="sectionIndex === sectionCount - 1"
          shape="circle"
          size="sm"
          variant="ghost"
          @click="emit('move-section', 1)"
        >
          <template #icon>
            <IconArrowDownLine />
          </template>
        </VButton>
        <VButton
          v-permission="['system:themes:manage']"
          :aria-label="$t('core.theme.visual.actions.delete')"
          shape="circle"
          size="sm"
          variant="ghost"
          @click="handleDeleteSection"
        >
          <template #icon>
            <IconDeleteBin />
          </template>
        </VButton>
      </div>
    </div>

    <div class="min-h-0 flex-1 overflow-y-auto">
      <div v-if="!section" class="flex h-full items-center justify-center p-6">
        <VEmpty
          :title="$t('core.theme.visual.inspector.no_selection_title')"
          :message="$t('core.theme.visual.inspector.no_selection_message')"
        />
      </div>

      <div v-else-if="!definition" class="space-y-4 p-3">
        <div class="rounded-base bg-warning-soft p-3">
          <p
            class="text-warning-strong flex items-start gap-2 text-sm font-medium"
          >
            <IconErrorWarning class="mt-0.5 size-4 flex-none" />
            {{ $t("core.theme.visual.unknown_section.title") }}
          </p>
          <p class="text-foreground-secondary mt-1.5 text-xs leading-5">
            {{ $t("core.theme.visual.unknown_section.message") }}
          </p>
        </div>
        <div>
          <div class="mb-2 flex items-center justify-between">
            <span class="text-foreground-muted text-xs font-medium uppercase">
              {{ $t("core.theme.visual.inspector.raw_json") }}
            </span>
            <div class="flex gap-1">
              <VButton
                :aria-label="$t('core.theme.visual.inspector.copy')"
                shape="circle"
                size="sm"
                variant="ghost"
                @click="copyJson(rawSection)"
              >
                <template #icon>
                  <IconClipboardLine />
                </template>
              </VButton>
              <VButton
                :aria-label="$t('core.theme.visual.inspector.export')"
                shape="circle"
                size="sm"
                variant="ghost"
                @click="
                  downloadJson(
                    rawSection,
                    `${section.type || 'section'}-${section.id}.json`
                  )
                "
              >
                <template #icon>
                  <RiDownload2Line />
                </template>
              </VButton>
            </div>
          </div>
          <pre
            class="bg-surface-subtle border-border max-h-96 overflow-auto rounded-sm border p-3 font-mono text-xs leading-5"
            >{{ rawSection }}</pre>
        </div>
      </div>

      <div v-else class="space-y-5 p-3">
        <div class="grid gap-3">
          <label
            v-if="definition.variants?.length"
            class="block"
            :for="`visual-variant-${section.id}`"
          >
            <span class="text-foreground mb-1.5 block text-xs font-medium">
              {{ $t("core.theme.visual.inspector.variant") }}
            </span>
            <select
              :id="`visual-variant-${section.id}`"
              class="border-border bg-surface text-foreground rounded-base w-full border px-3 py-2 text-sm"
              :value="resolvedVariant"
              @change="
                emit(
                  'set-variant',
                  ($event.target as HTMLSelectElement).value || undefined
                )
              "
            >
              <option
                v-for="variant in definition.variants"
                :key="variant.value"
                :value="variant.value"
              >
                {{ variant.label }}
              </option>
            </select>
          </label>

          <div
            v-if="template.allowSectionVisibility !== false"
            class="border-border flex items-center justify-between border-b pb-3"
          >
            <div>
              <p class="text-foreground text-sm">
                {{ $t("core.theme.visual.inspector.visible") }}
              </p>
              <p class="text-foreground-muted mt-0.5 text-xs">
                {{
                  section.hidden
                    ? $t("core.theme.visual.inspector.visibility_hidden_hint")
                    : $t("core.theme.visual.inspector.visibility_visible_hint")
                }}
              </p>
            </div>
            <VSwitch
              :model-value="!section.hidden"
              :aria-label="$t('core.theme.visual.inspector.visible')"
              @update:model-value="emit('toggle-visibility')"
            />
          </div>
        </div>

        <div
          v-if="section.hidden"
          class="bg-warning-soft text-warning-strong flex items-center gap-2 rounded-sm px-2.5 py-2 text-xs"
        >
          <IconEyeOff class="size-3.5 flex-none" />
          {{ $t("core.theme.visual.inspector.hidden_notice") }}
        </div>

        <section v-if="definitionFields.length">
          <h3
            class="text-foreground mb-3 text-xs font-semibold tracking-wide uppercase"
          >
            {{ $t("core.theme.visual.inspector.settings") }}
          </h3>
          <VisualDocumentForm
            ref="sectionFormRef"
            :external-revision="externalRevision"
            :fields="definitionFields"
            :form-id="`visual-section-${section.id}`"
            :settings="sectionSettings"
            :variant="resolvedVariant"
            @update:settings="emit('update-settings', $event)"
          >
            <template #empty>
              {{ $t("core.theme.visual.inspector.empty_fields") }}
            </template>
          </VisualDocumentForm>
        </section>

        <section
          v-if="definition.blocks?.length"
          class="border-border border-t pt-4"
        >
          <div class="mb-2 flex items-center justify-between">
            <h3
              class="text-foreground text-xs font-semibold tracking-wide uppercase"
            >
              {{ $t("core.theme.visual.inspector.blocks") }}
            </h3>
            <span class="text-foreground-muted text-xs">
              {{ blocks.length }}
            </span>
          </div>

          <div v-if="blocks.length" class="space-y-1.5">
            <div
              v-for="(block, index) in blocks"
              :key="block.id"
              class="rounded-base group border transition-colors"
              :class="
                dragOverBlockIndex === index &&
                draggingBlockId &&
                draggingBlockId !== block.id
                  ? 'border-border-strong bg-surface-selected ring-primary ring-1'
                  : block.id === selectedBlockId
                    ? 'border-border-strong bg-surface-selected'
                    : 'border-border bg-surface hover:bg-surface-hover-subtle'
              "
              @dragover="handleBlockDragOver($event, index)"
              @drop.prevent="handleBlockDrop(index)"
            >
              <div class="flex items-center gap-1">
                <span
                  class="text-foreground-muted flex flex-none cursor-grab items-center pl-1.5 opacity-100 active:cursor-grabbing sm:opacity-0 sm:group-focus-within:opacity-100 sm:group-hover:opacity-100"
                  draggable="true"
                  aria-hidden="true"
                  @dragstart.stop="handleBlockDragStart($event, block)"
                  @dragend="resetBlockDrag"
                >
                  <IconList class="size-3.5" />
                </span>
                <button
                  class="min-w-0 flex-1 px-2.5 py-2 text-left"
                  type="button"
                  :aria-expanded="block.id === selectedBlockId"
                  @click="
                    emit(
                      'select-block',
                      block.id === selectedBlockId ? undefined : block.id
                    )
                  "
                >
                  <span class="text-foreground block truncate text-sm">
                    {{ blockTitle(block) }}
                  </span>
                  <span class="text-foreground-muted block truncate text-xs">
                    {{ blockSubtitle(block, index) }}
                  </span>
                </button>
                <VButton
                  :aria-label="$t('core.theme.visual.actions.move_up')"
                  :disabled="index === 0"
                  shape="circle"
                  size="sm"
                  variant="ghost"
                  @click="emit('move-block', block.id, -1)"
                >
                  <template #icon>
                    <IconArrowUpLine />
                  </template>
                </VButton>
                <VButton
                  :aria-label="$t('core.theme.visual.actions.move_down')"
                  :disabled="index === blocks.length - 1"
                  shape="circle"
                  size="sm"
                  variant="ghost"
                  @click="emit('move-block', block.id, 1)"
                >
                  <template #icon>
                    <IconArrowDownLine />
                  </template>
                </VButton>
                <VButton
                  v-permission="['system:themes:manage']"
                  :aria-label="$t('core.theme.visual.actions.delete')"
                  shape="circle"
                  size="sm"
                  variant="ghost"
                  @click="handleDeleteBlock(block)"
                >
                  <template #icon>
                    <IconDeleteBin />
                  </template>
                </VButton>
              </div>

              <div
                v-if="block.id === selectedBlockId"
                class="border-border border-t p-3"
              >
                <template v-if="selectedBlockDefinition">
                  <VisualDocumentForm
                    v-if="selectedBlockFields.length"
                    ref="blockFormRef"
                    :external-revision="externalRevision"
                    :fields="selectedBlockFields"
                    :form-id="`visual-block-${block.id}`"
                    :settings="selectedBlockSettings"
                    :variant="resolvedVariant"
                    @update:settings="
                      emit('update-block-settings', block.id, $event)
                    "
                  >
                    <template #empty>
                      {{ $t("core.theme.visual.inspector.empty_fields") }}
                    </template>
                  </VisualDocumentForm>
                  <p v-else class="text-foreground-muted text-xs">
                    {{ $t("core.theme.visual.inspector.empty_fields") }}
                  </p>
                </template>
                <template v-else>
                  <div class="rounded-base bg-warning-soft mb-2 p-2.5">
                    <p
                      class="text-warning-strong flex items-start gap-2 text-xs font-medium"
                    >
                      <IconErrorWarning class="mt-0.5 size-3.5 flex-none" />
                      {{ $t("core.theme.visual.unknown_block.title") }}
                    </p>
                    <p class="text-foreground-secondary mt-1 text-xs leading-5">
                      {{ $t("core.theme.visual.unknown_block.message") }}
                    </p>
                  </div>
                  <div class="mb-1.5 flex items-center justify-between">
                    <span class="text-foreground-muted text-xs">
                      {{ $t("core.theme.visual.inspector.raw_json") }}
                    </span>
                    <div class="flex gap-1">
                      <VButton
                        :aria-label="$t('core.theme.visual.inspector.copy')"
                        shape="circle"
                        size="sm"
                        variant="ghost"
                        @click="copyJson(rawBlock)"
                      >
                        <template #icon>
                          <IconClipboardLine />
                        </template>
                      </VButton>
                      <VButton
                        :aria-label="$t('core.theme.visual.inspector.export')"
                        shape="circle"
                        size="sm"
                        variant="ghost"
                        @click="
                          downloadJson(
                            rawBlock,
                            `${block.type || 'block'}-${block.id}.json`
                          )
                        "
                      >
                        <template #icon>
                          <RiDownload2Line />
                        </template>
                      </VButton>
                    </div>
                  </div>
                  <pre
                    class="bg-surface-subtle border-border max-h-64 overflow-auto rounded-sm border p-2.5 font-mono text-xs leading-5"
                    >{{ rawBlock }}</pre>
                </template>
              </div>
            </div>
          </div>

          <p v-else class="text-foreground-muted text-xs">
            {{ $t("core.theme.visual.inspector.no_blocks") }}
          </p>

          <div
            v-permission="['system:themes:manage']"
            class="mt-2 flex flex-wrap gap-1.5"
          >
            <VButton
              v-for="item in addableBlocks"
              :key="item.definition.type"
              size="sm"
              :disabled="!item.available"
              @click="emit('add-block', item.definition)"
            >
              <template #icon>
                <IconAddCircle />
              </template>
              {{ item.definition.label }}
            </VButton>
          </div>
        </section>

        <section
          v-if="definition.blocks?.length"
          class="border-border border-t pt-4"
        >
          <button
            v-if="selectedBlockDefinition"
            class="text-foreground-muted hover:text-foreground-secondary flex items-center gap-1 text-xs"
            type="button"
            @click="emit('select-block', undefined)"
          >
            {{ $t("core.theme.visual.inspector.back_to_section") }}
          </button>
        </section>

        <section
          v-if="!definitionFields.length && !definition.blocks?.length"
          class="text-foreground-muted text-xs"
        >
          {{ $t("core.theme.visual.inspector.empty_module") }}
        </section>
      </div>
    </div>
  </div>
</template>
