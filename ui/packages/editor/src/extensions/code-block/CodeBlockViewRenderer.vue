<script lang="ts" setup>
import { useTimeout } from "@vueuse/core";
import { computed } from "vue";
import MingcuteCheckCircleLine from "~icons/mingcute/check-circle-line";
import MingcuteCopyLine from "~icons/mingcute/copy-line";
import MingcuteRightSmallFill from "~icons/mingcute/right-small-fill";
import { i18n } from "@/locales";
import {
  NodeViewContent,
  NodeViewWrapper,
  type NodeViewProps,
} from "@/tiptap/vue-3";
import CodeBlockSelect from "./CodeBlockSelect.vue";

const props = defineProps<NodeViewProps>();

const languageOptions = computed(() => {
  let languages: Array<{
    label: string;
    value: string;
  }> = [];
  const lang = props.extension.options.languages;
  if (typeof lang === "function") {
    languages = lang(props.editor.state);
  } else {
    languages = lang;
  }
  return [
    {
      label: i18n.global.t("editor.common.codeblock.language.none"),
      value: "",
    },
    ...(languages || []).filter((language) => language.value !== ""),
  ];
});

const selectedLanguage = computed({
  get: () => {
    return props.node?.attrs.language || "";
  },
  set: (language: string) => {
    props.updateAttributes({ language: language || null });
  },
});

const themeOptions = computed(() => {
  let themes:
    | Array<{
        label: string;
        value: string;
      }>
    | undefined = [];
  const theme = props.extension.options.themes;
  if (typeof theme === "function") {
    themes = theme(props.editor.state);
  } else {
    themes = theme;
  }

  if (!themes) {
    return undefined;
  }
  return themes;
});

const selectedTheme = computed({
  get: () => {
    return props.node?.attrs.theme || themeOptions.value?.[0].value;
  },
  set: (theme: string) => {
    props.updateAttributes({ theme: theme });
  },
});

const collapsed = computed<boolean>({
  get: () => {
    return props.node.attrs.collapsed || false;
  },
  set: (collapsed: boolean) => {
    props.updateAttributes({ collapsed: collapsed });
  },
});

const { ready, start } = useTimeout(2000, { controls: true, immediate: false });

const handleCopyCode = () => {
  if (!ready.value) return;
  const code = props.node.textContent;
  navigator.clipboard.writeText(code).then(() => {
    start();
  });
};
</script>
<template>
  <node-view-wrapper
    as="div"
    class="code-node rounded-base my-4 overflow-hidden border-[1px]"
  >
    <div
      contenteditable="false"
      class="border-border bg-surface-muted flex items-center justify-between border-b py-1"
    >
      <div
        class="flex flex-1 items-center pl-3"
        @click.self="collapsed ? (collapsed = false) : null"
      >
        <div class="flex items-center pr-3">
          <button
            type="button"
            :aria-label="
              i18n.global.t(
                collapsed
                  ? 'editor.common.codeblock.expand'
                  : 'editor.common.codeblock.collapse'
              )
            "
            class="hover:bg-surface-hover-strong active:!bg-surface-pressed-strong focus-visible:ring-ring flex size-8 cursor-pointer items-center justify-center rounded-sm transition-colors focus-visible:ring-2 focus-visible:outline-hidden focus-visible:ring-inset"
            @click.stop="collapsed = !collapsed"
          >
            <MingcuteRightSmallFill
              aria-hidden="true"
              class="size-6 transition-all"
              :class="{ 'rotate-90': !collapsed }"
            />
          </button>
        </div>
        <div class="w-48">
          <CodeBlockSelect
            v-model="selectedLanguage"
            :options="languageOptions"
            :aria-label="
              i18n.global.t('editor.common.codeblock.language.title')
            "
          >
          </CodeBlockSelect>
        </div>
        <div v-if="themeOptions && themeOptions.length > 0" class="w-48">
          <CodeBlockSelect
            v-model="selectedTheme"
            :options="themeOptions"
            :aria-label="i18n.global.t('editor.common.codeblock.theme.title')"
          >
          </CodeBlockSelect>
        </div>
      </div>
      <div class="flex items-center pr-3">
        <button
          v-tooltip="
            ready
              ? i18n.global.t('editor.common.codeblock.copy_code')
              : i18n.global.t('editor.common.codeblock.copy_code_success')
          "
          :aria-label="i18n.global.t('editor.common.codeblock.copy_code')"
          type="button"
          class="focus-visible:ring-ring flex size-8 cursor-pointer items-center justify-center rounded-sm focus-visible:ring-2 focus-visible:outline-hidden focus-visible:ring-inset"
          :class="{
            'hover:bg-surface-hover-strong active:!bg-surface-pressed-strong':
              ready,
          }"
          @click="handleCopyCode"
        >
          <MingcuteCheckCircleLine
            v-if="!ready"
            aria-hidden="true"
            class="text-success size-4"
          />
          <MingcuteCopyLine
            v-else
            aria-hidden="true"
            class="text-foreground-muted size-4"
          />
        </button>
      </div>
    </div>
    <pre v-show="!collapsed"><node-view-content as="code" class="hljs" /></pre>
  </node-view-wrapper>
</template>
