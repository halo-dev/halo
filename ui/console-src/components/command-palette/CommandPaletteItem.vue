<script lang="ts" setup>
import { ComboboxItem } from "reka-ui";
import { computed } from "vue";
import type { GlobalSearchResult } from "./types";

const props = withDefaults(
  defineProps<{
    item: GlobalSearchResult;
    keyword?: string;
    showGroup?: boolean;
  }>(),
  {
    keyword: "",
    showGroup: false,
  }
);

interface HighlightPart {
  text: string;
  matched: boolean;
}

function splitHighlightedText(value: string, keyword: string): HighlightPart[] {
  const normalizedKeyword = keyword.trim();
  if (!normalizedKeyword) {
    return [{ text: value, matched: false }];
  }

  const lowerValue = value.toLowerCase();
  const lowerKeyword = normalizedKeyword.toLowerCase();
  const parts: HighlightPart[] = [];
  let cursor = 0;

  while (cursor < value.length) {
    const index = lowerValue.indexOf(lowerKeyword, cursor);
    if (index === -1) {
      parts.push({ text: value.slice(cursor), matched: false });
      break;
    }

    if (index > cursor) {
      parts.push({ text: value.slice(cursor, index), matched: false });
    }
    parts.push({
      text: value.slice(index, index + normalizedKeyword.length),
      matched: true,
    });
    cursor = index + normalizedKeyword.length;
  }

  return parts;
}

const titleParts = computed(() =>
  splitHighlightedText(props.item.title, props.keyword)
);

const contextParts = computed(() =>
  props.item.context
    ? splitHighlightedText(props.item.context, props.keyword)
    : []
);
</script>

<template>
  <ComboboxItem
    :value="item.id"
    :text-value="item.title"
    class="group rounded-base hover:bg-surface-muted data-[highlighted]:bg-surface-muted relative flex cursor-pointer items-center gap-2.5 px-2.5 py-1.5 outline-hidden"
  >
    <span
      class="rounded-base border-border bg-surface text-foreground-muted flex h-6 w-6 flex-none items-center justify-center border p-1"
    >
      <component
        :is="item.icon.component"
        v-if="'component' in item.icon"
        class="h-full w-full"
        aria-hidden="true"
      />
      <img
        v-if="'src' in item.icon"
        :src="item.icon.src"
        class="h-full w-full object-cover"
        alt=""
      />
    </span>

    <span class="min-w-0 flex-1">
      <span
        class="text-foreground block truncate text-[13px] leading-[18px] font-medium"
      >
        <template
          v-for="(part, partIndex) in titleParts"
          :key="`title-${partIndex}`"
        >
          <mark
            v-if="part.matched"
            class="bg-primary-soft text-foreground rounded-xs px-0.5"
          >
            {{ part.text }}
          </mark>
          <template v-else>{{ part.text }}</template>
        </template>
      </span>
      <span
        v-if="item.context"
        class="text-foreground-subtle mt-px block truncate text-[11px] leading-[14px]"
      >
        <template
          v-for="(part, partIndex) in contextParts"
          :key="`context-${partIndex}`"
        >
          <mark
            v-if="part.matched"
            class="bg-primary-soft text-foreground-secondary rounded-xs px-0.5"
          >
            {{ part.text }}
          </mark>
          <template v-else>{{ part.text }}</template>
        </template>
      </span>
    </span>

    <span v-if="showGroup" class="text-foreground-subtle flex-none text-[11px]">
      {{ item.group }}
    </span>
  </ComboboxItem>
</template>
