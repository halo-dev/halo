<script lang="ts" setup>
import {
  IconExchange,
  VAvatar,
  VDropdown,
  VDropdownItem,
} from "@halo-dev/components";
import type { EditorProvider } from "@halo-dev/ui-shared";
import { useEditorExtensionPoints } from "@/composables/use-editor-extension-points";

withDefaults(
  defineProps<{
    provider?: EditorProvider;
    allowForcedSelect?: boolean;
  }>(),
  {
    provider: undefined,
    allowForcedSelect: false,
  }
);

const emit = defineEmits<{
  (event: "select", provider: EditorProvider): void;
}>();

const { editorProviders, fetchEditorProviders } = useEditorExtensionPoints();

fetchEditorProviders();
</script>

<template>
  <VDropdown>
    <div
      class="group hover:bg-surface-hover flex w-full cursor-pointer items-center gap-2 rounded-sm p-1"
    >
      <VAvatar v-if="provider?.logo" :src="provider.logo" size="xs"></VAvatar>
      <div
        class="text-foreground-secondary group-hover:text-foreground text-sm whitespace-nowrap select-none"
      >
        {{ provider?.displayName }}
      </div>
      <IconExchange
        class="text-foreground-secondary group-hover:text-foreground h-4 w-4"
      />
    </div>
    <template #popper>
      <VDropdownItem
        v-for="(editorProvider, index) in editorProviders"
        :key="index"
        v-tooltip="{
          disabled:
            allowForcedSelect ||
            provider?.rawType.toLowerCase() ===
              editorProvider.rawType.toLowerCase(),
          content: $t(
            'core.components.editor_provider_selector.tooltips.disallow'
          ),
        }"
        checkable
        :selected="provider?.name === editorProvider.name"
        :disabled="
          !allowForcedSelect &&
          provider?.rawType.toLowerCase() !==
            editorProvider.rawType.toLowerCase()
        "
        @click="emit('select', editorProvider)"
      >
        <template v-if="editorProvider.logo" #prefix-icon>
          <VAvatar :src="editorProvider.logo" size="xs"></VAvatar>
        </template>
        {{ editorProvider.displayName }}
      </VDropdownItem>
    </template>
  </VDropdown>
</template>
