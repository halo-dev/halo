<script lang="ts" setup>
import { VLoading } from "@halo-dev/components";
import type { IconifyInfo } from "@iconify/types";
import { Icon } from "@iconify/vue";
import { useQuery } from "@tanstack/vue-query";
import { useVirtualizer } from "@tanstack/vue-virtual";
import { useFuse, type UseFuseOptions } from "@vueuse/integrations/useFuse";
import { computed, ref, useTemplateRef, watch } from "vue";
import { iconifyClient } from "./api";

const ROW_HEIGHT = 80;
const ROW_GAP = 8;

const modelValue = defineModel<string | undefined>();

const container = useTemplateRef<HTMLDivElement>("container");

const { data, isLoading } = useQuery({
  queryKey: ["iconify:collections"],
  queryFn: () =>
    iconifyClient
      .get<Record<string, IconifyInfo>>("/collections")
      .then((res) => res.data),
});

const collections = computed(() => {
  return Object.entries(data.value || {})
    .map(([key, value]) => ({
      key,
      value,
    }))
    .filter(({ value }) => value.hidden !== true);
});

const keyword = ref<string>("");

const fuseOptions: UseFuseOptions<{
  key: string;
  value: IconifyInfo;
}> = {
  matchAllWhenSearchEmpty: true,
  fuseOptions: {
    keys: ["key", "value.name"],
  },
};

const { results } = useFuse(keyword, collections, fuseOptions);

const rowVirtualizerOptions = computed(() => ({
  count: results.value.length,
  getScrollElement: () => container.value,
  estimateSize: () => ROW_HEIGHT + ROW_GAP,
  overscan: 5,
}));

const rowVirtualizer = useVirtualizer(rowVirtualizerOptions);

const virtualRows = computed(() => rowVirtualizer.value.getVirtualItems());
const totalSize = computed(() => rowVirtualizer.value.getTotalSize());

const activeDescendant = computed(() => {
  const index = results.value.findIndex(
    ({ item }) => item.key === modelValue.value
  );
  return index === -1 ? undefined : `collection-${modelValue.value}`;
});

function moveSelection(delta: number) {
  if (!results.value.length) {
    return;
  }
  const currentIndex = results.value.findIndex(
    ({ item }) => item.key === modelValue.value
  );
  const nextIndex = Math.min(
    Math.max(currentIndex + delta, 0),
    results.value.length - 1
  );
  modelValue.value = results.value[nextIndex].item.key;
  rowVirtualizer.value.scrollToIndex(nextIndex);
}

watch(
  () => results.value,
  (value) => {
    if (value.length) {
      modelValue.value = value[0].item.key;
    }
    rowVirtualizer.value.scrollToIndex(0);
  },
  {
    immediate: true,
  }
);
</script>
<template>
  <div class="flex-none">
    <SearchInput
      v-model="keyword"
      :placeholder="$t('core.formkit.iconify.collection_search_placeholder')"
      sync
    />
  </div>
  <VLoading v-if="isLoading" />
  <div
    v-else
    ref="container"
    :aria-activedescendant="activeDescendant"
    :aria-label="$t('core.formkit.iconify.tabs.collections')"
    class="size-full min-h-0 flex-1 shrink overflow-auto"
    role="listbox"
    tabindex="0"
    @keydown.down.prevent="moveSelection(1)"
    @keydown.end.prevent="moveSelection(results.length)"
    @keydown.home.prevent="moveSelection(-results.length)"
    @keydown.up.prevent="moveSelection(-1)"
  >
    <div
      :style="{
        height: `${totalSize}px`,
        width: '100%',
        position: 'relative',
      }"
    >
      <div
        v-for="virtualRow in virtualRows"
        :id="`collection-${results[virtualRow.index].item.key}`"
        :key="virtualRow.index"
        :aria-selected="modelValue === results[virtualRow.index].item.key"
        class="rounded-base focus-visible:ring-ring absolute left-0 flex w-full cursor-pointer items-center justify-between gap-2 border p-2 transition-all focus-visible:ring-2 focus-visible:outline-hidden"
        :class="{
          'border-primary': modelValue === results[virtualRow.index].item.key,
        }"
        role="option"
        :style="{
          height: `${ROW_HEIGHT}px`,
          transform: `translateY(${virtualRow.start}px)`,
        }"
        @click="modelValue = results[virtualRow.index].item.key"
      >
        <div>
          <div class="line-clamp-1 text-sm">
            {{ results[virtualRow.index].item.value.name }}
          </div>
          <div class="text-foreground-secondary line-clamp-1 text-xs">
            {{ results[virtualRow.index].item.value.license.title }}
          </div>
          <div class="text-foreground-secondary text-xs">
            {{ results[virtualRow.index].item.value.total }}
          </div>
        </div>

        <div class="hidden sm:grid! sm:grid-cols-3 sm:gap-1">
          <Icon
            v-for="sample in results[virtualRow.index].item.value.samples"
            :key="sample"
            :icon="`${results[virtualRow.index].item.key}:${sample}`"
          />
        </div>
      </div>
    </div>
  </div>
</template>
