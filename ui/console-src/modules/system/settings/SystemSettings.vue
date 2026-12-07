<script lang="ts" setup>
import {
  IconSettings,
  VButton,
  VEmpty,
  VLoading,
  VPageHeader,
  VPageShell,
} from "@halo-dev/components";
import { useIsFetching } from "@tanstack/vue-query";
import { useElementSize } from "@vueuse/core";
import { omit } from "es-toolkit";
import { computed, nextTick, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import SchemaSection from "./components/SchemaSection.vue";
import SettingsNav from "./components/SettingsNav.vue";
import SettingsSearch from "./components/SettingsSearch.vue";
import { useSectionScrollSpy } from "./composables/use-section-scroll-spy";
import { useSettingSections } from "./composables/use-setting-sections";
import { provideSettingsDirtyState } from "./composables/use-settings-dirty-state";
import { useSettingsSearch } from "./composables/use-settings-search";

const route = useRoute();
const router = useRouter();

const { sections, isLoading } = useSettingSections();
const { dirtySections } = provideSettingsDirtyState();

const keyword = ref("");
const { results } = useSettingsSearch(sections, keyword);
// Searching keeps every section in the navigation; the ones without a match
// are disabled there instead of disappearing.
const disabledIds = computed(
  () =>
    new Set(
      results.value
        .filter((result) => !result.matched)
        .map((result) => result.section.id)
    )
);
const visibleResults = computed(() =>
  results.value.filter((result) => result.matched)
);

watch(keyword, () => window.scrollTo({ top: 0 }));

// The sticky band holding the search box: sections scroll to just below it.
const band = ref<HTMLElement>();
const { height: bandHeight } = useElementSize(band, undefined, {
  box: "border-box",
});
const scrollMargin = computed(() => bandHeight.value + 16);

const sectionElements = new Map<string, HTMLElement>();

function setSectionElement(id: string, element: unknown) {
  if (element instanceof HTMLElement) {
    sectionElements.set(id, element);
  } else {
    sectionElements.delete(id);
  }
}

const { activeId, scrollTo } = useSectionScrollSpy(
  () => visibleResults.value.map((result) => result.section.id),
  {
    getElement: (id) => sectionElements.get(id),
    offset: () => scrollMargin.value + 24,
  }
);

// `?tab=<group>` links (the command palette, older bookmarks) scroll to the
// section once the summaries have loaded and the layout has settled.
const fetchingCount = useIsFetching();

watch(
  [() => route.query.tab, () => sections.value.length, fetchingCount],
  async ([tab]) => {
    if (typeof tab !== "string" || !sections.value.length) {
      return;
    }
    await nextTick();
    if (fetchingCount.value > 0) {
      return;
    }
    keyword.value = "";
    await nextTick();
    scrollTo(tab, "auto");
    router.replace({ query: omit(route.query, ["tab"]) });
  },
  { immediate: true }
);
</script>

<template>
  <VPageShell>
    <template #header>
      <VPageHeader :title="$t('core.setting.title')">
        <template #icon>
          <IconSettings />
        </template>
      </VPageHeader>
    </template>

    <div class="flex max-w-5xl gap-8">
      <aside class="hidden w-52 flex-none lg:block">
        <SettingsNav
          class="sticky top-[var(--ui-page-padding-block)]"
          :sections="sections"
          :active-id="activeId"
          :dirty-ids="dirtySections"
          :disabled-ids="disabledIds"
          @select="scrollTo"
        />
      </aside>

      <div class="min-w-0 flex-1">
        <div
          ref="band"
          class="bg-background sticky top-0 z-[5] -mx-2 -mt-[var(--ui-page-padding-block)] px-2 pt-[var(--ui-page-padding-block)] pb-3"
        >
          <SettingsSearch v-model="keyword" />
          <SettingsNav
            v-if="sections.length"
            class="mt-2 lg:hidden"
            orientation="horizontal"
            :sections="sections"
            :active-id="activeId"
            :dirty-ids="dirtySections"
            :disabled-ids="disabledIds"
            @select="scrollTo"
          />
        </div>

        <VLoading v-if="isLoading" />

        <VEmpty
          v-else-if="!visibleResults.length"
          :title="$t('core.setting.search_empty')"
        >
          <template #actions>
            <VButton @click="keyword = ''">
              {{ $t("core.common.buttons.clear") }}
            </VButton>
          </template>
        </VEmpty>

        <div
          v-else
          class="space-y-4 pt-1"
          :style="{ '--settings-sticky-offset': `${bandHeight}px` }"
        >
          <section
            v-for="{ section, hits } in visibleResults"
            :key="section.id"
            :ref="(element) => setSectionElement(section.id, element)"
            :style="{ scrollMarginTop: `${scrollMargin}px` }"
          >
            <component
              :is="section.definition?.component ?? SchemaSection"
              :section="section"
              :search-hits="hits"
            />
          </section>
        </div>
      </div>
    </div>
  </VPageShell>
</template>
