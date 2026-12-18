<script lang="ts" setup>
import type { Section } from "@halo-dev/api-client";
import { IconPages, VEmpty, VModal } from "@halo-dev/components";
import type { VisualDocument } from "../types";
import { canAddSection, countSections } from "../visual-document";

defineProps<{
  definitions: Section[];
  document: VisualDocument;
}>();

const emit = defineEmits<{
  (event: "close"): void;
  (event: "add", definition: Section): void;
}>();
</script>

<template>
  <VModal
    :title="$t('core.theme.visual.add_section.title')"
    :width="580"
    @close="emit('close')"
  >
    <div v-if="definitions.length" class="space-y-2">
      <button
        v-for="definition in definitions"
        :key="definition.type"
        class="border-border bg-surface hover:border-border-strong rounded-base flex w-full items-start gap-3 border p-3 text-left transition-colors disabled:cursor-not-allowed disabled:opacity-50"
        type="button"
        :disabled="!canAddSection(document, definition)"
        @click="emit('add', definition)"
      >
        <span
          class="bg-surface-muted text-foreground-secondary flex size-9 flex-none items-center justify-center rounded-full"
        >
          <IconPages />
        </span>
        <span class="min-w-0 flex-1">
          <span class="text-foreground block text-sm font-medium">
            {{ definition.label }}
          </span>
          <span
            v-if="definition.description"
            class="text-foreground-muted mt-0.5 block text-xs leading-5"
          >
            {{ definition.description }}
          </span>
          <span
            v-if="definition.limit"
            class="text-foreground-muted mt-1 block text-xs"
          >
            {{
              $t("core.theme.visual.add_section.limit", {
                current: countSections(document, definition.type),
                limit: definition.limit,
              })
            }}
          </span>
        </span>
        <span
          class="text-foreground-secondary border-border rounded-base mt-0.5 flex-none border px-2.5 py-1 text-xs font-medium"
        >
          {{ $t("core.theme.visual.actions.add") }}
        </span>
      </button>
    </div>
    <VEmpty
      v-else
      :title="$t('core.theme.visual.add_section.empty_title')"
      :message="$t('core.theme.visual.add_section.empty_message')"
    />
  </VModal>
</template>
