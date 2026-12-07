<script lang="ts" setup>
import { VPopover, vTooltip } from "@halo-dev/components";
import { TextSelection } from "@tiptap/pm/state";
import { test } from "linkifyjs";
import { computed } from "vue";
import MingcuteLinkLine from "~icons/mingcute/link-line";
import Input from "@/components/base/Input.vue";
import { i18n } from "@/locales";
import type { BubbleItemComponentProps } from "@/types";
import { ExtensionLink } from ".";

const props = defineProps<BubbleItemComponentProps>();

const href = computed({
  get() {
    const attrs = props.editor.getAttributes(ExtensionLink.name);
    return attrs?.href;
  },
  set(value) {
    props.editor.commands.setLink({
      href: value,
      target: target.value ? "_blank" : "_self",
      rel: rel.value ? "nofollow" : "",
    });
  },
});

const target = computed({
  get() {
    const attrs = props.editor.getAttributes(ExtensionLink.name);
    return attrs?.target === "_blank";
  },
  set(value) {
    props.editor.commands.setLink({
      href: href.value,
      target: value ? "_blank" : "_self",
      rel: rel.value ? "nofollow" : "",
    });
  },
});

const rel = computed({
  get() {
    const attrs = props.editor.getAttributes(ExtensionLink.name);
    return attrs?.rel === "nofollow";
  },
  set(value) {
    props.editor.commands.setLink({
      href: href.value,
      target: target.value ? "_blank" : "_self",
      rel: value ? "nofollow" : "",
    });
  },
});

/**
 * Convert the currently selected text when clicking the link
 */
const handleLinkBubbleButton = () => {
  if (props.isActive?.({ editor: props.editor })) {
    return;
  }
  const { state } = props.editor;
  const { selection } = state;
  const { empty } = selection;

  if (selection instanceof TextSelection) {
    if (empty) {
      return false;
    }
    const { content } = selection.content();
    if (!content || content.childCount !== 1) {
      return false;
    }
    const text = content.firstChild?.textContent;
    if (text && test(text, "url")) {
      props.editor.commands.setLink({
        href: text,
        target: "_self",
        rel: "",
      });
    }
  }
};
</script>

<template>
  <VPopover :offset="10">
    <button
      v-tooltip="
        isActive?.({ editor })
          ? i18n.global.t('editor.extensions.link.edit_link')
          : i18n.global.t('editor.extensions.link.add_link')
      "
      :aria-label="
        isActive?.({ editor })
          ? i18n.global.t('editor.extensions.link.edit_link')
          : i18n.global.t('editor.extensions.link.add_link')
      "
      type="button"
      class="text-foreground-secondary active:!bg-surface-pressed focus-visible:ring-ring inline-flex size-8 items-center justify-center rounded-md text-lg focus-visible:ring-2 focus-visible:outline-hidden"
      :class="{
        'bg-surface-selected !text-foreground': isActive?.({ editor }),
        'hover:bg-surface-hover': !isActive?.({ editor }),
      }"
      @click="handleLinkBubbleButton"
    >
      <MingcuteLinkLine aria-hidden="true" />
    </button>

    <template #content>
      <div class="relative w-96">
        <Input
          v-model.lazy="href"
          auto-focus
          :placeholder="i18n.global.t('editor.extensions.link.placeholder')"
        />
        <label class="mt-2 mr-2 inline-flex items-center">
          <input v-model="target" type="checkbox" />
          <span class="text-foreground-muted ml-2 text-sm">
            {{ i18n.global.t("editor.extensions.link.open_in_new_window") }}
          </span>
        </label>
        <label class="mt-2 inline-flex items-center">
          <!-- nofollow -->
          <input v-model="rel" type="checkbox" />
          <span class="text-foreground-muted ml-2 text-sm">
            {{ i18n.global.t("editor.extensions.link.nofollow") }}
          </span>
        </label>
      </div>
    </template>
  </VPopover>
</template>
