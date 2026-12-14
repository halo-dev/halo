<script lang="ts" setup>
import { computed, nextTick, ref, watch } from "vue";
import type { SettingSection, SettingSectionCategory } from "../sections/types";

const props = withDefaults(
  defineProps<{
    sections: SettingSection[];
    activeId?: string;
    dirtyIds?: ReadonlySet<string>;
    disabledIds?: ReadonlySet<string>;
    orientation?: "vertical" | "horizontal";
  }>(),
  {
    activeId: undefined,
    dirtyIds: () => new Set<string>(),
    disabledIds: () => new Set<string>(),
    orientation: "vertical",
  }
);

function isDisabled(id: string) {
  return props.disabledIds.has(id);
}

const emit = defineEmits<{
  (event: "select", id: string): void;
}>();

const groups = computed(() =>
  props.sections.reduce<
    { category: SettingSectionCategory; sections: SettingSection[] }[]
  >((result, section) => {
    const last = result[result.length - 1];
    if (last?.category.id === section.category.id) {
      last.sections.push(section);
    } else {
      result.push({ category: section.category, sections: [section] });
    }
    return result;
  }, [])
);

const strip = ref<HTMLElement>();

// Keeps the active item of the horizontal strip in view without scrolling
// the page, which `scrollIntoView` would do.
watch(
  () => props.activeId,
  async (id) => {
    if (props.orientation !== "horizontal" || !id || isDisabled(id)) {
      return;
    }
    await nextTick();
    const item = strip.value?.querySelector<HTMLElement>(
      `[data-section-id="${id}"]`
    );
    if (!strip.value || !item) {
      return;
    }
    const { offsetLeft, offsetWidth } = item;
    const { scrollLeft, clientWidth } = strip.value;
    if (offsetLeft < scrollLeft) {
      strip.value.scrollTo({ left: offsetLeft - 8, behavior: "smooth" });
    } else if (offsetLeft + offsetWidth > scrollLeft + clientWidth) {
      strip.value.scrollTo({
        left: offsetLeft + offsetWidth - clientWidth + 8,
        behavior: "smooth",
      });
    }
  }
);
</script>

<template>
  <nav v-if="orientation === 'vertical'" class="space-y-5">
    <div v-for="group in groups" :key="group.category.id">
      <div
        class="text-foreground-muted mb-1 px-3 text-xs font-medium select-none"
      >
        {{ $t(group.category.label) }}
      </div>
      <ul class="space-y-0.5" role="list">
        <li v-for="section in group.sections" :key="section.id">
          <button
            type="button"
            :aria-current="
              section.id === activeId && !isDisabled(section.id)
                ? 'location'
                : undefined
            "
            :disabled="isDisabled(section.id)"
            :class="
              isDisabled(section.id)
                ? 'text-foreground-subtle cursor-not-allowed opacity-50'
                : section.id === activeId
                  ? 'bg-primary-soft text-primary-strong font-medium'
                  : 'text-foreground-secondary hover:bg-surface-hover hover:text-foreground'
            "
            class="rounded-base flex w-full items-center gap-2.5 px-3 py-1.5 text-left text-sm transition-colors"
            @click="emit('select', section.id)"
          >
            <component
              :is="section.icon"
              :class="
                isDisabled(section.id)
                  ? 'text-foreground-subtle'
                  : section.id === activeId
                    ? 'text-primary'
                    : 'text-foreground-muted'
              "
              class="size-4 flex-none"
              aria-hidden="true"
            />
            <span class="min-w-0 flex-1 truncate">
              {{ section.navTitle ?? section.title }}
            </span>
            <span
              v-if="dirtyIds.has(section.id)"
              class="bg-warning size-1.5 flex-none rounded-full"
              aria-hidden="true"
            />
          </button>
        </li>
      </ul>
    </div>
  </nav>

  <nav
    v-else
    ref="strip"
    class="-mx-2 flex [scrollbar-width:none] gap-1 overflow-x-auto px-2"
  >
    <button
      v-for="section in sections"
      :key="section.id"
      type="button"
      :data-section-id="section.id"
      :aria-current="
        section.id === activeId && !isDisabled(section.id)
          ? 'location'
          : undefined
      "
      :disabled="isDisabled(section.id)"
      :class="
        isDisabled(section.id)
          ? 'text-foreground-subtle cursor-not-allowed opacity-50'
          : section.id === activeId
            ? 'bg-primary-soft text-primary-strong font-medium'
            : 'text-foreground-secondary'
      "
      class="rounded-base flex flex-none items-center gap-1.5 px-2.5 py-1.5 text-sm whitespace-nowrap"
      @click="emit('select', section.id)"
    >
      <component
        :is="section.icon"
        :class="
          isDisabled(section.id)
            ? 'text-foreground-subtle'
            : section.id === activeId
              ? 'text-primary'
              : 'text-foreground-muted'
        "
        class="size-4 flex-none"
        aria-hidden="true"
      />
      {{ section.navTitle ?? section.title }}
      <span
        v-if="dirtyIds.has(section.id)"
        class="bg-warning size-1.5 flex-none rounded-full"
        aria-hidden="true"
      />
    </button>
  </nav>
</template>
