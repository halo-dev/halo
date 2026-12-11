<script lang="ts" setup>
import {
  GetThumbnailByUriSizeEnum,
  type Attachment,
} from "@halo-dev/api-client";
import {
  IconCalendar,
  IconCharacterRecognition,
  IconExchange,
  IconFolder,
  IconImageAddLine,
  IconLink,
  IconUserFollow,
  Toast,
  VButton,
  VDropdown,
  VDropdownItem,
  VLoading,
  VScrollArea,
  VTabItem,
  VTabs,
} from "@halo-dev/components";
import {
  convertToMediaContents,
  Editor,
  Extension,
  ExtensionHeading,
  ExtensionsKit,
  RichTextEditor,
  ToolbarItem,
  ToolboxItem,
  VueEditor,
  type Extensions,
  type MatchAttachmentPermalinks,
  type Upload,
  type UploadFile,
} from "@halo-dev/richtext-editor";
import { utils, type AttachmentLike } from "@halo-dev/ui-shared";
import { useDebounceFn, useFileDialog, useLocalStorage } from "@vueuse/core";
import type { AxiosRequestConfig } from "axios";
import {
  inject,
  markRaw,
  nextTick,
  onBeforeUnmount,
  onMounted,
  ref,
  shallowRef,
  watch,
  type ComputedRef,
} from "vue";
import { useI18n } from "vue-i18n";
import LucideHeading1 from "~icons/lucide/heading-1";
import LucideHeading2 from "~icons/lucide/heading-2";
import LucideHeading3 from "~icons/lucide/heading-3";
import LucideHeading4 from "~icons/lucide/heading-4";
import LucideHeading5 from "~icons/lucide/heading-5";
import LucideHeading6 from "~icons/lucide/heading-6";
import MingcuteFoldVerticalLine from "~icons/mingcute/fold-vertical-line";
import MingcuteLayoutRightLine from "~icons/mingcute/layout-right-line";
import MingcuteUnfoldVerticalLine from "~icons/mingcute/unfold-vertical-line";
import { i18n } from "@/locales";
import { usePluginModuleStore } from "@/stores/plugin";
import { assignHeadingDepths } from "./utils/heading-outline";

const { t } = useI18n();

const props = withDefaults(
  defineProps<{
    title?: string;
    compact?: boolean;
    bodyOnly?: boolean;
    raw?: string;
    content?: string;
    cover?: string;
    uploadImage?: (
      file: File,
      options?: AxiosRequestConfig
    ) => Promise<Attachment>;
    upload?: Upload;
    matchAttachmentPermalinks?: MatchAttachmentPermalinks;
  }>(),
  {
    title: "",
    compact: false,
    bodyOnly: false,
    raw: "",
    content: "",
    cover: undefined,
    uploadImage: undefined,
    upload: undefined,
    matchAttachmentPermalinks: undefined,
  }
);

const emit = defineEmits<{
  (event: "update:title", value: string): void;
  (event: "update:raw", value: string): void;
  (event: "update:content", value: string): void;
  (event: "update", value: string): void;
  (event: "update:cover", value: string | undefined): void;
}>();

const owner = inject<ComputedRef<string | undefined>>("owner");
const publishTime = inject<ComputedRef<string | undefined>>("publishTime");
const permalink = inject<ComputedRef<string | undefined>>("permalink");

interface HeadingNode {
  id: string;
  level: number;
  text: string;
  depth: number;
}

const headingIcons = {
  1: markRaw(LucideHeading1),
  2: markRaw(LucideHeading2),
  3: markRaw(LucideHeading3),
  4: markRaw(LucideHeading4),
  5: markRaw(LucideHeading5),
  6: markRaw(LucideHeading6),
};

const headingNodes = ref<HeadingNode[]>();
const selectedHeadingNode = ref<HeadingNode>();
const extraActiveId = ref("toc");

function syncHeadingNodes(doc: Editor["state"]["doc"]) {
  const headings: Omit<HeadingNode, "depth">[] = [];
  doc.descendants((node) => {
    if (node.type.name === ExtensionHeading.name) {
      headings.push({
        level: node.attrs.level,
        text: node.textContent,
        id: node.attrs.id,
      });
    }
  });

  headingNodes.value = assignHeadingDepths(headings);

  if (!selectedHeadingNode.value) {
    selectedHeadingNode.value = headingNodes.value[0];
  }
}

const editor = shallowRef<VueEditor>();
const editorTitleRef = ref();

// debounce OnUpdate
const debounceOnUpdate = useDebounceFn(() => {
  if (!editor.value || editor.value.isDestroyed) {
    return;
  }
  const html = editor.value.getHTML();
  emit("update:raw", html);
  emit("update:content", html);
  emit("update", html);
}, 250);

const { pluginModules } = usePluginModuleStore();

const showSidebar = useLocalStorage("halo:editor:show-sidebar", true);

// Attachment Selector Modal
const attachmentSelectorModalVisible = ref(false);
function onAttachmentSelect(attachments: AttachmentLike[]) {
  const contents = convertToMediaContents(editor.value!, attachments);
  if (contents.length) {
    editor.value?.chain().focus().insertContent(contents).run();
  }
}

const customExtensions = [
  Extension.create({
    name: "custom-attachment-extension",
    addOptions() {
      // If user has no permission to view attachments, return
      if (
        !utils.permission.has([
          "system:attachments:manage",
          "uc:attachments:manage",
        ])
      ) {
        return this;
      }

      return {
        getToolboxItems({ editor }: { editor: Editor }) {
          return [
            {
              priority: 0,
              component: markRaw(ToolboxItem),
              props: {
                editor,
                icon: markRaw(IconFolder),
                title: i18n.global.t(
                  "core.components.default_editor.toolbox.attachment"
                ),
                action: () => {
                  attachmentSelectorModalVisible.value = true;
                  return true;
                },
              },
            },
          ];
        },
      };
    },
  }),
  Extension.create({
    name: "custom-sidebar-toggle-extension",
    addOptions() {
      return {
        getToolbarItems({ editor }: { editor: Editor }) {
          if (props.compact) {
            return [];
          }
          return {
            priority: 1000,
            component: markRaw(ToolbarItem),
            props: {
              editor,
              isActive: showSidebar.value,
              icon: markRaw(MingcuteLayoutRightLine),
              title: i18n.global.t(
                "core.components.default_editor.toolbox.show_hide_sidebar"
              ),
              action: () => {
                showSidebar.value = !showSidebar.value;
              },
            },
          };
        },
      };
    },
  }),
  Extension.create({
    name: "get-heading-id-extension",
    onCreate() {
      syncHeadingNodes(this.editor.state.doc);
    },
    onTransaction({ transaction }) {
      if (transaction.docChanged) {
        syncHeadingNodes(transaction.doc);
      }
    },
  }),
];

const isInitialized = ref(false);

const uploadFile: UploadFile | undefined =
  props.upload || props.uploadImage
    ? async (file, options) => {
        if (props.upload) {
          return props.upload(file, options);
        }

        return props.uploadImage?.(file, options);
      }
    : undefined;

onMounted(async () => {
  const extensionsFromPlugins: Extensions = [];

  for (const pluginModule of pluginModules) {
    const callbackFunction =
      pluginModule?.extensionPoints?.["default:editor:extension:create"];

    if (typeof callbackFunction !== "function") {
      continue;
    }

    const extensions = await callbackFunction();

    extensionsFromPlugins.push(...extensions);
  }

  editor.value = new VueEditor({
    content: props.raw,
    extensions: [
      ExtensionsKit.configure({
        image: {
          uploadImage: uploadFile,
        },
        gallery: {
          uploadImage: uploadFile,
        },
        video: {
          uploadVideo: uploadFile,
        },
        audio: {
          uploadAudio: uploadFile,
        },
        upload: {
          matchAttachmentPermalinks: props.matchAttachmentPermalinks,
          upload: props.upload,
        },
        placeholder: {
          placeholder: t(
            "core.components.default_editor.extensions.placeholder.options.placeholder"
          ),
        },
        customExtensions: [...customExtensions, ...extensionsFromPlugins],
      }),
    ],
    parseOptions: {
      preserveWhitespace: true,
    },
    onUpdate: () => {
      debounceOnUpdate();
    },
    onCreate() {
      isInitialized.value = true;
      nextTick(() => {
        if (props.bodyOnly || !editor.value || editor.value.isDestroyed) {
          return;
        }
        if (editor.value.isEmpty && !props.title && editorTitleRef.value) {
          editorTitleRef.value.focus();
        } else {
          editor.value?.commands.focus();
        }
      });
    },
  });
});

onBeforeUnmount(() => {
  debounceOnUpdate.cancel();
  editor.value?.destroy();
});

const handleSelectHeadingNode = (node: HeadingNode) => {
  selectedHeadingNode.value = node;
  document.getElementById(node.id)?.scrollIntoView({ behavior: "smooth" });
};

watch(
  () => props.raw,
  () => {
    if (!editor.value || editor.value.isDestroyed) {
      return;
    }
    if (props.raw !== editor.value.getHTML()) {
      editor.value.commands.setContent(props.raw, {
        emitUpdate: !props.bodyOnly,
      });
    }
  },
  {
    immediate: true,
  }
);

// fixme: temporary solution
const currentLocale = i18n.global.locale.value as
  | "zh-CN"
  | "en"
  | "zh"
  | "en-US";

function onTitleInput(event: Event) {
  emit("update:title", (event.target as HTMLInputElement).value);
}

function handleFocusEditor(event) {
  if (event.isComposing) {
    return;
  }
  editor.value?.commands.focus("start");
}

// Cover
const coverSelectorModalVisible = ref(false);

function onCoverSelect(attachments: AttachmentLike[]) {
  const attachment = attachments[0];
  if (!attachment) {
    return;
  }
  emit("update:cover", utils.attachment.getUrl(attachment));
}

const { onChange: onCoverInputChange, open: openCoverInputDialog } =
  useFileDialog({
    accept: "image/*", // Set to accept only image files
    multiple: false,
  });

const uploadProgress = ref(0);

onCoverInputChange((files) => {
  const file = files?.[0];
  if (!file) {
    return;
  }
  if (!uploadFile) {
    return;
  }
  uploadFile(file, {
    onUploadProgress: (progress) => {
      uploadProgress.value = Math.round(
        (progress.loaded * 100) / (progress.total || 1)
      );
    },
  })
    .then((attachment) => {
      if (!attachment) {
        return;
      }
      emit("update:cover", attachment.status?.permalink);
    })
    .catch((e: Error) => {
      Toast.error(
        t("core.components.default_editor.cover.toast.upload_failed", {
          message: e.message,
        })
      );
    })
    .finally(() => {
      uploadProgress.value = 0;
    });
});

const expandedCover = ref(false);

// Parent save actions can synchronously collect edits pending in the debounce window.
defineExpose({
  flush: () => {
    if (!editor.value || editor.value.isDestroyed) {
      return;
    }
    debounceOnUpdate.cancel();
    const html = editor.value.getHTML();
    emit("update:raw", html);
    emit("update:content", html);
    emit("update", html);
  },
});
</script>

<template>
  <VLoading v-if="!isInitialized" />
  <div v-else>
    <AttachmentSelectorModal
      v-if="attachmentSelectorModalVisible"
      @select="onAttachmentSelect"
      @close="attachmentSelectorModalVisible = false"
    />
    <!-- For cover image -->
    <AttachmentSelectorModal
      v-if="coverSelectorModalVisible"
      :min="1"
      :max="1"
      :accepts="['image/*']"
      @select="onCoverSelect"
      @close="coverSelectorModalVisible = false"
    />
    <RichTextEditor v-if="editor" :editor="editor" :locale="currentLocale">
      <template v-if="!bodyOnly" #content>
        <div class="group">
          <div
            v-if="cover || uploadProgress"
            class="group/cover relative overflow-hidden rounded-lg transition-all"
            :class="expandedCover ? 'aspect-[16/9]' : 'aspect-[4/1]'"
          >
            <img
              v-if="cover"
              :src="
                utils.attachment.getThumbnailUrl(
                  cover,
                  GetThumbnailByUriSizeEnum.Xl
                )
              "
              class="size-full object-cover"
              @error="utils.attachment.handleThumbnailError($event, cover)"
            />
            <div
              v-if="uploadProgress"
              class="bg-scrim-strong absolute inset-0 flex flex-col items-center justify-center text-white"
            >
              <VLoading class="!py-3" />
              <span class="text-sm">{{ uploadProgress }}%</span>
            </div>

            <div
              class="from-scrim absolute inset-x-0 top-0 flex h-12 items-center justify-end gap-2 bg-gradient-to-b to-transparent px-2 opacity-0 transition-all group-hover/cover:opacity-100"
            >
              <VButton
                size="sm"
                variant="ghost"
                @click="expandedCover = !expandedCover"
              >
                <template #icon>
                  <MingcuteUnfoldVerticalLine v-if="!expandedCover" />
                  <MingcuteFoldVerticalLine v-else />
                </template>
                {{
                  expandedCover
                    ? $t("core.common.buttons.fold")
                    : $t("core.common.buttons.unfold")
                }}
              </VButton>
              <HasPermission
                :permissions="[
                  'system:attachments:view',
                  'uc:attachments:manage',
                ]"
              >
                <VDropdown>
                  <VButton color="primary" size="sm">
                    <template #icon>
                      <IconExchange />
                    </template>
                    {{
                      $t("core.components.default_editor.cover.options.change")
                    }}
                  </VButton>
                  <template #popper>
                    <HasPermission :permissions="['uc:attachments:manage']">
                      <VDropdownItem @click="openCoverInputDialog()">
                        {{
                          $t(
                            "core.components.default_editor.cover.options.upload"
                          )
                        }}
                      </VDropdownItem>
                    </HasPermission>
                    <VDropdownItem @click="coverSelectorModalVisible = true">
                      {{
                        $t(
                          "core.components.default_editor.cover.options.attachment"
                        )
                      }}
                    </VDropdownItem>
                    <VDropdownItem
                      type="danger"
                      @click="emit('update:cover', undefined)"
                    >
                      {{ $t("core.common.buttons.delete") }}
                    </VDropdownItem>
                  </template>
                </VDropdown>
              </HasPermission>
            </div>
          </div>
          <HasPermission
            :permissions="['system:attachments:view', 'uc:attachments:manage']"
          >
            <div
              class="mt-2 opacity-0"
              :class="{
                'group-hover:opacity-100': !cover,
                'pointer-events-none': cover,
              }"
            >
              <VDropdown class="!inline-flex">
                <VButton size="xs">
                  <template #icon>
                    <IconImageAddLine />
                  </template>
                  {{ $t("core.components.default_editor.cover.options.add") }}
                </VButton>
                <template #popper>
                  <HasPermission :permissions="['uc:attachments:manage']">
                    <VDropdownItem @click="openCoverInputDialog()">
                      {{
                        $t(
                          "core.components.default_editor.cover.options.upload"
                        )
                      }}
                    </VDropdownItem>
                  </HasPermission>
                  <VDropdownItem @click="coverSelectorModalVisible = true">
                    {{
                      $t(
                        "core.components.default_editor.cover.options.attachment"
                      )
                    }}
                  </VDropdownItem>
                </template>
              </VDropdown>
            </div>
          </HasPermission>
          <input
            ref="editorTitleRef"
            :value="title"
            type="text"
            :placeholder="
              $t('core.components.default_editor.title_placeholder')
            "
            class="!border-border placeholder:text-foreground-muted w-full border-x-0 border-t-0 !border-b !border-solid p-0 !py-2 text-4xl leading-none font-semibold"
            @input="onTitleInput"
            @keydown.enter="handleFocusEditor"
          />
          <slot name="content" />
        </div>
      </template>
      <template v-if="showSidebar && !compact" #extra>
        <VScrollArea class="bg-surface h-full border-l" content-class="p-2">
          <VTabs v-model:active-id="extraActiveId" variant="outline">
            <VTabItem
              id="toc"
              :label="$t('core.components.default_editor.tabs.toc.title')"
            >
              <ul v-if="headingNodes?.length" class="space-y-1">
                <li v-for="(node, index) in headingNodes" :key="index">
                  <button
                    :class="[
                      {
                        'bg-surface-selected':
                          node.id === selectedHeadingNode?.id,
                        'hover:bg-surface-hover':
                          node.id !== selectedHeadingNode?.id,
                      },
                    ]"
                    class="group rounded-base text-foreground-secondary hover:text-foreground focus-visible:ring-ring block w-full cursor-pointer truncate px-1.5 py-1 text-left text-sm focus-visible:ring-2 focus-visible:outline-hidden"
                    type="button"
                    @click="handleSelectHeadingNode(node)"
                  >
                    <div
                      :style="{
                        paddingLeft: `${node.depth * 0.8}rem`,
                      }"
                      class="flex items-center gap-2"
                    >
                      <component
                        :is="headingIcons[node.level]"
                        class="group-hover:bg-surface bg-surface-muted h-4 w-4 rounded-xs p-0.5"
                        :class="[
                          {
                            '!bg-surface': node.id === selectedHeadingNode?.id,
                          },
                        ]"
                      />
                      <span class="flex-1 truncate">{{ node.text }}</span>
                    </div>
                  </button>
                </li>
              </ul>
              <div v-else class="flex flex-col items-center py-10">
                <span class="text-foreground-secondary text-sm">
                  {{ $t("core.components.default_editor.tabs.toc.empty") }}
                </span>
              </div>
            </VTabItem>
            <VTabItem
              id="information"
              :label="$t('core.components.default_editor.tabs.detail.title')"
            >
              <div class="flex flex-col gap-2">
                <div class="grid grid-cols-2 gap-2">
                  <div
                    class="group bg-surface-muted flex cursor-pointer flex-col gap-y-5 rounded-md px-1.5 py-1 transition-all"
                  >
                    <div class="flex items-center justify-between">
                      <div
                        class="text-foreground-muted group-hover:text-foreground text-sm"
                      >
                        {{
                          $t(
                            "core.components.default_editor.tabs.detail.fields.character_count"
                          )
                        }}
                      </div>
                      <div class="bg-surface rounded-sm p-0.5">
                        <IconCharacterRecognition
                          class="text-foreground-secondary group-hover:text-foreground h-4 w-4"
                        />
                      </div>
                    </div>
                    <div class="text-foreground text-base font-medium">
                      {{ editor.storage.characterCount.characters() }}
                    </div>
                  </div>
                  <div
                    class="group bg-surface-muted flex cursor-pointer flex-col gap-y-5 rounded-md px-1.5 py-1 transition-all"
                  >
                    <div class="flex items-center justify-between">
                      <div
                        class="text-foreground-muted group-hover:text-foreground text-sm"
                      >
                        {{
                          $t(
                            "core.components.default_editor.tabs.detail.fields.word_count"
                          )
                        }}
                      </div>
                      <div class="bg-surface rounded-sm p-0.5">
                        <IconCharacterRecognition
                          class="text-foreground-secondary group-hover:text-foreground h-4 w-4"
                        />
                      </div>
                    </div>
                    <div class="text-foreground text-base font-medium">
                      {{ editor.storage.characterCount.words() }}
                    </div>
                  </div>
                </div>

                <div v-if="publishTime" class="grid grid-cols-1 gap-2">
                  <div
                    class="group bg-surface-muted flex cursor-pointer flex-col gap-y-5 rounded-md px-1.5 py-1 transition-all"
                  >
                    <div class="flex items-center justify-between">
                      <div
                        class="text-foreground-muted group-hover:text-foreground text-sm"
                      >
                        {{
                          $t(
                            "core.components.default_editor.tabs.detail.fields.publish_time"
                          )
                        }}
                      </div>
                      <div class="bg-surface rounded-sm p-0.5">
                        <IconCalendar
                          class="text-foreground-secondary group-hover:text-foreground h-4 w-4"
                        />
                      </div>
                    </div>
                    <div class="text-foreground text-base font-medium">
                      {{
                        utils.date.format(publishTime) ||
                        $t(
                          "core.components.default_editor.tabs.detail.fields.draft"
                        )
                      }}
                    </div>
                  </div>
                </div>
                <div v-if="owner" class="grid grid-cols-1 gap-2">
                  <div
                    class="group bg-surface-muted flex cursor-pointer flex-col gap-y-5 rounded-md px-1.5 py-1 transition-all"
                  >
                    <div class="flex items-center justify-between">
                      <div
                        class="text-foreground-muted group-hover:text-foreground text-sm"
                      >
                        {{
                          $t(
                            "core.components.default_editor.tabs.detail.fields.owner"
                          )
                        }}
                      </div>
                      <div class="bg-surface rounded-sm p-0.5">
                        <IconUserFollow
                          class="text-foreground-secondary group-hover:text-foreground h-4 w-4"
                        />
                      </div>
                    </div>
                    <div class="text-foreground text-base font-medium">
                      {{ owner }}
                    </div>
                  </div>
                </div>
                <div v-if="permalink" class="grid grid-cols-1 gap-2">
                  <div
                    class="group bg-surface-muted flex cursor-pointer flex-col gap-y-5 rounded-md px-1.5 py-1 transition-all"
                  >
                    <div class="flex items-center justify-between">
                      <div
                        class="text-foreground-muted group-hover:text-foreground text-sm"
                      >
                        {{
                          $t(
                            "core.components.default_editor.tabs.detail.fields.permalink"
                          )
                        }}
                      </div>
                      <div class="bg-surface rounded-sm p-0.5">
                        <IconLink
                          class="text-foreground-secondary group-hover:text-foreground h-4 w-4"
                        />
                      </div>
                    </div>
                    <div>
                      <a
                        :href="permalink"
                        :title="permalink"
                        target="_blank"
                        class="text-foreground hover:text-primary-strong text-sm"
                      >
                        {{ permalink }}
                      </a>
                    </div>
                  </div>
                </div>
              </div>
            </VTabItem>
          </VTabs>
        </VScrollArea>
      </template>
    </RichTextEditor>
  </div>
</template>
