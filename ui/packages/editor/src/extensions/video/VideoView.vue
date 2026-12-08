<script lang="ts" setup>
import { VButton } from "@halo-dev/components";
import { utils, type AttachmentSimple } from "@halo-dev/ui-shared";
import { computed, ref } from "vue";
import MingcuteVideoLine from "~icons/mingcute/video-line";
import { EditorLinkObtain } from "@/components";
import { ResourceReplaceButton } from "@/components/upload";
import { useExternalAssetsTransfer } from "@/composables/use-attachment";
import { i18n } from "@/locales";
import {
  findParentNodeClosestToPos,
  NodeViewWrapper,
  type NodeViewProps,
} from "@/tiptap";
import { ExtensionFigure } from "../figure";

const props = defineProps<NodeViewProps>();

const src = computed({
  get: () => {
    return props.node?.attrs.src;
  },
  set: (src: string) => {
    props.updateAttributes({ src: src });
  },
});

const controls = computed(() => {
  return props.node.attrs.controls;
});

const autoplay = computed(() => {
  return props.node.attrs.autoplay;
});

const loop = computed(() => {
  return props.node.attrs.loop;
});

const initialization = computed(() => {
  return !src.value;
});

const editorLinkObtain = ref();

const handleSetExternalLink = (attachment?: AttachmentSimple) => {
  if (!attachment) return;
  props.updateAttributes({
    src: attachment.url,
  });
};

const resetUpload = () => {
  const { file } = props.node.attrs;
  if (file) {
    props.updateAttributes({
      width: undefined,
      height: undefined,
      file: undefined,
    });
  }
};

const handleUploadRetry = () => {
  editorLinkObtain.value?.reset();
};

const handleUploadAbort = () => {
  editorLinkObtain.value?.abort();
};

const { isExternalAsset, transferring, handleTransfer } =
  useExternalAssetsTransfer(src, handleSetExternalLink, props.editor);

const isPercentageWidth = computed(() => {
  return props.node?.attrs.width?.includes("%");
});

// Get the align items of the image from the figure parent
const alignItems = computed(() => {
  const pos = props.getPos();
  if (!pos) {
    return "start";
  }
  const $pos = props.editor.state.doc.resolve(pos);
  const figureParent = findParentNodeClosestToPos(
    $pos,
    (node) => node.type.name === ExtensionFigure.name
  );

  if (figureParent) {
    return figureParent.node.attrs.alignItems;
  }

  return "start";
});
</script>

<template>
  <node-view-wrapper
    as="div"
    class="flex w-full"
    :class="{
      [`justify-${alignItems}`]: true,
    }"
  >
    <div
      class="relative inline-block h-full max-w-full overflow-hidden rounded-md text-center transition-all"
      :class="{
        'ring-primary rounded-md ring-2': selected,
      }"
      :style="{
        width: initialization ? '100%' : node.attrs.width,
        height: initialization ? '100%' : node.attrs.height,
      }"
    >
      <div v-if="src" class="group relative">
        <video
          :src="src"
          :controls="controls"
          :autoplay="autoplay"
          :loop="loop"
          playsinline
          preload="metadata"
          class="m-0 rounded-md"
          :style="{
            width: isPercentageWidth ? '100%' : node.attrs.width,
            height: isPercentageWidth ? '100%' : node.attrs.height,
          }"
        ></video>
        <div
          v-if="src"
          class="from-surface-muted/90 absolute top-0 left-0 hidden w-full cursor-pointer justify-end gap-2 bg-gradient-to-b to-transparent p-2 ease-in-out group-hover:flex!"
        >
          <VButton
            v-if="
              utils.permission.has([
                'uc:attachments:manage',
                'system:attachments:manage',
              ]) && isExternalAsset
            "
            v-tooltip="
              i18n.global.t(
                'editor.extensions.upload.operations.transfer.tooltip'
              )
            "
            :loading="transferring"
            size="sm"
            variant="ghost"
            @click="handleTransfer"
          >
            {{
              i18n.global.t(
                "editor.extensions.upload.operations.transfer.button"
              )
            }}
          </VButton>
          <ResourceReplaceButton
            accept="video/*"
            :original-link="src"
            :upload="extension.options.uploadVideo"
            @change="handleSetExternalLink"
          />
        </div>
      </div>
      <div v-show="!src" class="relative">
        <EditorLinkObtain
          ref="editorLinkObtain"
          :accept="'video/*'"
          :editor="editor"
          :upload-to-attachment-file="extension.options.uploadVideo"
          :uploaded-file="node?.attrs.file"
          @set-external-link="handleSetExternalLink"
          @on-upload-finish="resetUpload"
          @on-upload-abort="resetUpload"
        >
          <template #icon>
            <MingcuteVideoLine class="text-primary-strong text-xl" />
          </template>
          <template #uploading="{ progress }">
            <div class="bg-scrim absolute top-0 size-full">
              <div class="absolute top-[50%] w-full space-y-2 text-white">
                <div class="px-10">
                  <div
                    class="bg-surface-muted relative h-4 w-full overflow-hidden rounded-full"
                  >
                    <div
                      class="bg-primary h-full"
                      :style="{
                        width: `${progress || 0}%`,
                      }"
                    ></div>
                    <div
                      class="absolute top-0 left-[50%] -translate-x-[50%] text-xs leading-4 text-white"
                    >
                      {{
                        progress
                          ? `${progress}%`
                          : `${i18n.global.t("editor.extensions.upload.loading")}...`
                      }}
                    </div>
                  </div>
                </div>

                <button
                  class="inline-block cursor-pointer text-sm hover:opacity-70"
                  type="button"
                  @click="handleUploadAbort"
                >
                  {{ i18n.global.t("editor.common.button.cancel") }}
                </button>
              </div>
            </div>
          </template>
          <template #error>
            <div class="bg-scrim absolute top-0 size-full">
              <div class="absolute top-[50%] w-full space-y-2 text-white">
                <div class="px-10">
                  <div
                    class="bg-surface-muted relative h-4 w-full overflow-hidden rounded-full"
                  >
                    <div class="bg-danger size-full"></div>
                    <div
                      class="absolute top-0 left-[50%] -translate-x-[50%] text-xs leading-4 text-white"
                    >
                      {{ i18n.global.t("editor.extensions.upload.error") }}
                    </div>
                  </div>
                </div>
                <button
                  class="inline-block cursor-pointer text-sm hover:opacity-70"
                  type="button"
                  @click="handleUploadRetry"
                >
                  {{ i18n.global.t("editor.extensions.upload.click_retry") }}
                </button>
              </div>
            </div>
          </template>
        </EditorLinkObtain>
      </div>
    </div>
  </node-view-wrapper>
</template>
