<script lang="ts" setup>
import { IconCloseCircle, IconSearch } from "@halo-dev/components";
import { useEventListener } from "@vueuse/core";
import { ref } from "vue";

const keyword = defineModel<string>({ required: true });

const input = ref<HTMLInputElement>();

function isEditable(target: EventTarget | null) {
  return (
    target instanceof HTMLElement &&
    (target.isContentEditable ||
      ["INPUT", "TEXTAREA", "SELECT"].includes(target.tagName))
  );
}

useEventListener(window, "keydown", (event: KeyboardEvent) => {
  if (
    event.key !== "/" ||
    event.ctrlKey ||
    event.metaKey ||
    event.altKey ||
    isEditable(event.target)
  ) {
    return;
  }
  event.preventDefault();
  input.value?.focus();
});

function clear() {
  keyword.value = "";
  input.value?.focus();
}

function handleEscape() {
  if (keyword.value) {
    keyword.value = "";
    return;
  }
  input.value?.blur();
}
</script>

<template>
  <div
    class="bg-surface border-input focus-within:border-ring focus-within:ring-ring/30 rounded-base flex h-[var(--ui-control-height-md)] items-center border transition-all focus-within:ring-2"
  >
    <IconSearch
      class="text-foreground-muted ml-[var(--ui-control-padding-x-md)] size-4 flex-none"
      aria-hidden="true"
    />
    <input
      ref="input"
      v-model="keyword"
      type="search"
      :placeholder="$t('core.setting.search_placeholder')"
      :aria-label="$t('core.setting.search_placeholder')"
      class="text-foreground placeholder:text-foreground-muted h-full min-w-0 flex-1 border-none bg-transparent px-2 text-[length:var(--ui-control-font-size-md)] outline-none [&::-webkit-search-cancel-button]:hidden"
      @keydown.esc="handleEscape"
    />
    <button
      v-if="keyword"
      type="button"
      class="text-foreground-muted hover:text-foreground mr-1 flex size-7 flex-none items-center justify-center rounded-full"
      :aria-label="$t('core.common.buttons.clear')"
      @click="clear"
    >
      <IconCloseCircle class="size-4" />
    </button>
    <kbd
      v-else
      class="border-border text-foreground-muted mr-2 hidden rounded border px-1.5 font-sans text-xs leading-5 sm:block!"
      aria-hidden="true"
    >
      /
    </kbd>
  </div>
</template>
