<script lang="ts" setup>
import type { Preset, Section, Template } from "@halo-dev/api-client";
import { Dialog, VButton, VEmpty, VModal } from "@halo-dev/components";
import { useI18n } from "vue-i18n";
import type { VisualSection } from "../types";

const props = defineProps<{
  template: Template;
  definitions: Section[];
  sections: VisualSection[];
}>();

const emit = defineEmits<{
  (event: "close"): void;
  (event: "apply", preset: Preset): void;
}>();

const { t } = useI18n();

function sectionLabel(definition: Section | undefined, type: string) {
  return definition?.label || type;
}

function countByType(sections: { type: string }[]) {
  const counts = new Map<string, number>();
  for (const section of sections) {
    counts.set(section.type, (counts.get(section.type) || 0) + 1);
  }
  return counts;
}

function presetDiff(preset: Preset, current: VisualSection[]) {
  const currentCounts = countByType(current);
  const nextCounts = countByType(preset.sections || []);
  const added = Array.from(nextCounts)
    .filter(([type, count]) => count > (currentCounts.get(type) || 0))
    .map(([type]) =>
      sectionLabel(
        props.definitions.find((item) => item.type === type),
        type
      )
    );
  const removed = Array.from(currentCounts)
    .filter(([type, count]) => count > (nextCounts.get(type) || 0))
    .map(([type]) =>
      sectionLabel(
        props.definitions.find((item) => item.type === type),
        type
      )
    );
  return { added, removed };
}

function handleApply(preset: Preset, sections: VisualSection[]) {
  const diff = presetDiff(preset, sections);
  const detail = [
    t("core.theme.visual.presets.confirm_description", {
      label: preset.label,
      current: sections.length,
      next: preset.sections?.length || 0,
    }),
    diff.added.length
      ? t("core.theme.visual.presets.diff.added", {
          sections: diff.added.join(", "),
        })
      : undefined,
    diff.removed.length
      ? t("core.theme.visual.presets.diff.removed", {
          sections: diff.removed.join(", "),
        })
      : undefined,
  ]
    .filter(Boolean)
    .join(" ");
  Dialog.warning({
    title: t("core.theme.visual.presets.confirm_title"),
    description: detail,
    confirmText: t("core.theme.visual.presets.apply"),
    onConfirm() {
      emit("apply", preset);
      emit("close");
    },
  });
}
</script>

<template>
  <VModal
    :title="$t('core.theme.visual.presets.title')"
    :width="640"
    @close="emit('close')"
  >
    <div v-if="template.presets?.length" class="space-y-3">
      <div
        v-for="preset in template.presets"
        :key="preset.id"
        class="border-border rounded-base border p-4"
      >
        <div class="flex items-start justify-between gap-4">
          <div>
            <h3 class="text-foreground text-sm font-medium">
              {{ preset.label }}
            </h3>
            <p
              v-if="preset.description"
              class="text-foreground-muted mt-1 text-xs leading-5"
            >
              {{ preset.description }}
            </p>
          </div>
          <VButton
            size="sm"
            color="primary"
            @click="handleApply(preset, sections)"
          >
            {{ $t("core.theme.visual.presets.apply") }}
          </VButton>
        </div>
        <ol class="mt-3 flex flex-wrap gap-1.5">
          <li
            v-for="(section, index) in preset.sections"
            :key="`${preset.id}-${section.type}-${index}`"
            class="bg-surface-muted text-foreground-secondary rounded-sm px-2 py-1 text-xs"
          >
            {{
              sectionLabel(
                definitions.find((item) => item.type === section.type),
                section.type
              )
            }}
          </li>
        </ol>
        <p
          v-if="presetDiff(preset, sections).added.length"
          class="text-foreground-muted mt-2 text-xs"
        >
          {{
            $t("core.theme.visual.presets.diff.added", {
              sections: presetDiff(preset, sections).added.join(", "),
            })
          }}
        </p>
        <p
          v-if="presetDiff(preset, sections).removed.length"
          class="text-foreground-muted mt-1 text-xs"
        >
          {{
            $t("core.theme.visual.presets.diff.removed", {
              sections: presetDiff(preset, sections).removed.join(", "),
            })
          }}
        </p>
      </div>
    </div>
    <VEmpty
      v-else
      :title="$t('core.theme.visual.presets.empty_title')"
      :message="$t('core.theme.visual.presets.empty_message')"
    />
  </VModal>
</template>
