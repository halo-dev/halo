<script lang="ts" setup>
import {
  IconExchange,
  VAvatar,
  VDropdown,
  VDropdownItem,
} from "@halo-dev/components";
import type { EditorProvider } from "@halo-dev/ui-shared";
import { useMediaQuery } from "@vueuse/core";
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

const isMobile = useMediaQuery("(max-width: 639px)");
</script>

<template>
  <VDropdown>
    <div
      class="group hover:bg-surface-hover rounded-base active:bg-surface-pressed flex h-[var(--ui-control-height-md)] cursor-pointer items-center gap-1.5 px-2.5 transition-colors"
      :class="{ 'w-full': !isMobile }"
    >
      <VAvatar
        v-if="provider?.logo"
        :src="provider.logo"
        size="xs"
        width="1.25rem"
        height="1.25rem"
        :style="{ borderRadius: 'var(--ui-radius-sm)' }"
      ></VAvatar>
      <div
        v-if="!isMobile"
        class="text-foreground-secondary group-hover:text-foreground text-sm whitespace-nowrap select-none"
      >
        {{ provider?.displayName }}
      </div>
      <IconExchange
        class="text-foreground-secondary group-hover:text-foreground h-5 w-5"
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
