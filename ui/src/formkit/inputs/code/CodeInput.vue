<script lang="ts" setup>
import type { FormKitFrameworkContext } from "@formkit/core";
import { VButton, VModal } from "@halo-dev/components";
import { computed, nextTick, ref, watch, type PropType } from "vue";
import RiFullscreenLine from "~icons/ri/fullscreen-line";
import type { CodemirrorProps } from "@/components/codemirror/supports";

const props = defineProps({
  context: {
    type: Object as PropType<FormKitFrameworkContext>,
    required: true,
  },
});

const fullscreenBodyRef = ref<HTMLElement>();

const language = props.context.language as CodemirrorProps["language"];

const onChange = (value: string) => {
  props.context.node.input(value);
};

const fullscreen = ref(false);

const inlineHeight = computed(() => props.context.height as string | undefined);

watch(fullscreen, async (value) => {
  if (!value) {
    return;
  }

  await nextTick();
  fullscreenBodyRef.value?.querySelector<HTMLElement>(".cm-content")?.focus();
});
</script>

<template>
  <Suspense>
    <div class="contents">
      <div
        :style="{ height: inlineHeight }"
        class="group relative h-[var(--ui-control-height-md)] w-full"
      >
        <VCodemirror
          :model-value="props.context._value"
          v-bind="context.attrs"
          :height="inlineHeight ?? '100%'"
          :language="language"
          :focus-ring="false"
          @change="onChange"
        />

        <button
          v-tooltip="$t('core.formkit.code.fullscreen.enter')"
          :aria-label="$t('core.formkit.code.fullscreen.enter')"
          class="bg-primary text-primary-foreground absolute right-1.5 bottom-1.5 inline-flex size-6 cursor-pointer items-center justify-center rounded-full p-0 opacity-0 transition-all group-hover:opacity-100 hover:!opacity-90 hover:shadow focus-visible:opacity-100"
          type="button"
          @click="fullscreen = true"
        >
          <RiFullscreenLine aria-hidden="true" class="text-xs" />
        </button>
      </div>

      <VModal
        v-if="fullscreen"
        :visible="fullscreen"
        mount-to-body
        fullscreen
        :title="context.label"
        :body-class="['!p-0']"
        @close="fullscreen = false"
      >
        <template #actions>
          <VButton @click="fullscreen = false">
            {{ $t("core.formkit.code.fullscreen.exit") }}
          </VButton>
        </template>
        <div ref="fullscreenBodyRef" class="h-full">
          <VCodemirror
            :model-value="props.context._value"
            class="h-full"
            height="100%"
            :language="language"
            @change="onChange"
          />
        </div>
      </VModal>
    </div>

    <template #fallback>
      <span class="text-foreground-muted p-1 text-xs">
        {{ $t("core.common.status.loading") }}...
      </span>
    </template>
  </Suspense>
</template>
