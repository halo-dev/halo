<script lang="ts" setup>
import { i18n } from "@/locales";
import { formatShortcut, formatShortcutParts } from "@/utils";

withDefaults(
  defineProps<{
    shortcuts: string[];
    compact?: boolean;
  }>(),
  {
    compact: false,
  }
);
</script>

<template>
  <span
    class="inline-flex flex-wrap items-center justify-end gap-1"
    :aria-label="shortcuts.map(formatShortcut).join(' / ')"
  >
    <template v-for="(shortcut, shortcutIndex) in shortcuts" :key="shortcut">
      <span
        v-if="shortcutIndex"
        aria-hidden="true"
        class="text-foreground-subtle px-0.5 text-[10px]"
      >
        {{ i18n.global.t("editor.shortcuts.or") }}
      </span>
      <kbd
        v-for="part in formatShortcutParts(shortcut)"
        :key="`${shortcut}-${part}`"
        class="border-border bg-surface-subtle text-foreground-secondary inline-flex items-center justify-center border font-sans font-medium shadow-xs"
        :class="
          compact
            ? 'min-w-5 rounded-sm px-1 py-0 text-[10px] leading-4'
            : 'min-w-6 rounded-md px-1.5 py-0.5 text-[11px] leading-5'
        "
      >
        {{ part }}
      </kbd>
    </template>
  </span>
</template>
