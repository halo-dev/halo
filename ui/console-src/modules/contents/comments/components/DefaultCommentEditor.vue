<script setup lang="ts">
import i18n from "@emoji-mart/data/i18n/zh.json";
import { IconMotionLine, VPopover } from "@halo-dev/components";
import type { Picker } from "emoji-mart";
import { nextTick, onMounted, ref, useId, watch } from "vue";
import { setFocus } from "@/formkit/utils/focus";

const props = withDefaults(
  defineProps<{
    autoFocus?: boolean;
    initialContent?: string;
  }>(),
  {
    autoFocus: true,
    initialContent: "",
  }
);

const emit = defineEmits<{
  (event: "update", value: { content: string; characterCount: number }): void;
}>();

const emojiPickerRef = ref<HTMLElement | null>(null);
const emojiPickerOpen = ref(false);

type EmojiPickerElement = Picker & HTMLElement;

const pickerThemeColors = {
  "--rgb-color": "--ui-color-foreground",
  "--rgb-accent": "--ui-color-primary",
  "--rgb-background": "--ui-color-surface-elevated",
  "--rgb-input": "--ui-color-surface-muted",
};

function resolveColorChannels(token: string) {
  const color = getComputedStyle(document.documentElement)
    .getPropertyValue(token)
    .trim();
  const canvas = document.createElement("canvas");
  canvas.width = 1;
  canvas.height = 1;
  const context = canvas.getContext("2d");

  if (!context) {
    return "";
  }

  context.fillStyle = color;
  context.fillRect(0, 0, 1, 1);

  const [red, green, blue] = context.getImageData(0, 0, 1, 1).data;

  return `${red}, ${green}, ${blue}`;
}

function applyEmojiPickerColors(picker: EmojiPickerElement) {
  for (const [property, token] of Object.entries(pickerThemeColors)) {
    picker.style.setProperty(property, resolveColorChannels(token));
  }
}

const handleCreateEmojiPicker = async () => {
  const mountedPicker = emojiPickerRef.value
    ?.firstElementChild as unknown as EmojiPickerElement | null;

  if (mountedPicker) {
    applyEmojiPickerColors(mountedPicker);
    return;
  }

  const { Picker } = await import("emoji-mart");
  const data = await import("@emoji-mart/data");

  const emojiPicker = new Picker({
    data: Object.assign({}, data),
    theme: "light",
    autoFocus: true,
    i18n: i18n,
    onEmojiSelect: onEmojiSelect,
  }) as EmojiPickerElement;

  emojiPicker.classList.add("halo-emoji-picker");
  applyEmojiPickerColors(emojiPicker);
  emojiPickerRef.value?.appendChild(emojiPicker as unknown as Node);
};

const inputId = useId();
const raw = ref(props.initialContent);

watch(emojiPickerOpen, async (open) => {
  if (!open) {
    return;
  }

  await nextTick();
  await handleCreateEmojiPicker();
});

const onEmojiSelect = (emoji: { native: string }) => {
  raw.value += emoji.native;
  emojiPickerOpen.value = false;
  setFocus(inputId);
};

onMounted(() => {
  if (props.autoFocus) {
    setFocus(inputId);
  }
});

watch(
  () => raw.value,
  (value) => {
    emit("update", {
      content: value,
      characterCount: value.length,
    });
  }
);
</script>
<template>
  <FormKit
    :id="inputId"
    v-model="raw"
    type="textarea"
    name="raw"
    :aria-label="$t('core.comment.reply_modal.fields.content.label')"
    :validation-label="$t('core.comment.reply_modal.fields.content.label')"
    :rows="6"
  ></FormKit>
  <div class="flex w-full justify-end sm:max-w-lg">
    <VPopover v-model:open="emojiPickerOpen" content-class="!p-0">
      <IconMotionLine
        class="text-foreground-muted hover:text-foreground h-5 w-5 cursor-pointer transition-all"
      />
      <template #content>
        <div ref="emojiPickerRef"></div>
      </template>
    </VPopover>
  </div>
</template>

<style>
.halo-emoji-picker {
  --border-radius: var(--ui-radius-md);
  --shadow: none;
  --font-family: var(--ui-font-sans);
  --font-size: 14px;
  --color-border: var(--ui-color-border);
  --color-border-over: var(--ui-color-border-strong);
}
</style>
