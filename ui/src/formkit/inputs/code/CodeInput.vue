<script lang="ts" setup>
import type { FormKitFrameworkContext } from "@formkit/core";
import { VButton, VPageHeader } from "@halo-dev/components";
import { useEventListener } from "@vueuse/core";
import { computed, ref, type PropType } from "vue";
import RiFullscreenLine from "~icons/ri/fullscreen-line";
import type { CodemirrorProps } from "@/components/codemirror/supports";

const props = defineProps({
  context: {
    type: Object as PropType<FormKitFrameworkContext>,
    required: true,
  },
});

const codeInputWrapperRef = ref();

const language = props.context.language as CodemirrorProps["language"];

const onChange = (value: string) => {
  props.context.node.input(value);
};

const fullscreen = ref(false);

const height = computed(() => {
  return fullscreen.value ? "100%" : (props.context.height as string);
});

useEventListener(codeInputWrapperRef, "keydown", (e: KeyboardEvent) => {
  if (e.key === "Escape" && fullscreen.value) {
    fullscreen.value = false;
  }
});

const editorHeight = computed(() => {
  if (fullscreen.value) {
    // VPageHeader height is 3.5rem
    return "calc(100vh - 3.5rem)";
  }

  return (props.context.height as string) ?? "100%";
});
</script>

<template>
  <Suspense>
    <Teleport to="body" :disabled="!fullscreen">
      <div
        ref="codeInputWrapperRef"
        :style="{ height }"
        :class="{ 'bg-surface !fixed inset-0 z-[99999] !block': fullscreen }"
        class="group relative h-[var(--ui-control-height-md)] w-full"
      >
        <VPageHeader v-if="fullscreen" :title="context.label" class="border-b">
          <template #actions>
            <VButton @click="fullscreen = false">
              {{ $t("core.formkit.code.fullscreen.exit") }}
            </VButton>
          </template>
        </VPageHeader>

        <VCodemirror
          :model-value="props.context._value"
          v-bind="context.attrs"
          :height="editorHeight"
          :language="language"
          @change="onChange"
        />

        <button
          v-if="!fullscreen"
          v-tooltip="$t('core.formkit.code.fullscreen.enter')"
          :aria-label="$t('core.formkit.code.fullscreen.enter')"
          class="bg-primary text-primary-foreground absolute right-2 bottom-2 inline-flex cursor-pointer items-center justify-center rounded-full p-1.5 opacity-0 transition-all group-hover:opacity-100 hover:!opacity-90 hover:shadow"
          type="button"
          @click="fullscreen = true"
        >
          <RiFullscreenLine aria-hidden="true" class="text-xs" />
        </button>
      </div>
    </Teleport>

    <template #fallback>
      <span class="text-foreground-muted p-1 text-xs">
        {{ $t("core.common.status.loading") }}...
      </span>
    </template>
  </Suspense>
</template>
