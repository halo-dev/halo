<script lang="ts" setup>
import {
  IconErrorWarning,
  IconRefreshLine,
  IconSearch,
  VButton,
} from "@halo-dev/components";
import {
  ComboboxContent,
  ComboboxGroup,
  ComboboxInput,
  ComboboxLabel,
  ComboboxRoot,
  ComboboxViewport,
  DialogContent,
  DialogDescription,
  DialogOverlay,
  DialogPortal,
  DialogRoot,
  DialogTitle,
  VisuallyHidden,
} from "reka-ui";
import { computed, onBeforeUnmount, onMounted, ref } from "vue";
import { useI18n } from "vue-i18n";
import CommandPaletteItem from "./CommandPaletteItem.vue";
import { useCommandPalette } from "./use-command-palette";

const emit = defineEmits<{
  (e: "close"): void;
}>();

const { t } = useI18n();
const open = ref(true);

const {
  keyword,
  normalizedKeyword,
  sections,
  flatItems,
  select,
  isInitial,
  isSearching,
  hasPartialFailure,
  isPreparingDefaults,
  isRecentPostsLoading,
} = useCommandPalette({ open });

const hasResults = computed(() => flatItems.value.length > 0);
const showDefaultsSkeleton = computed(
  () =>
    isInitial.value &&
    !sections.value.length &&
    (isPreparingDefaults.value || isRecentPostsLoading.value)
);
const showInitialHint = computed(
  () => isInitial.value && !sections.value.length && !showDefaultsSkeleton.value
);
const showNoResults = computed(
  () => !isInitial.value && !isSearching.value && !hasResults.value
);
const showSearchSkeleton = computed(
  () => !isInitial.value && isSearching.value && !hasResults.value
);

async function handleSelect(value: unknown) {
  if (typeof value !== "string") {
    return;
  }
  const item = flatItems.value.find((result) => result.id === value);
  if (!item) {
    return;
  }
  await select(item);
  emit("close");
}

function handleDialogOpenChange(value: boolean) {
  if (!value) {
    emit("close");
  }
}

const TABBABLE_SELECTOR = [
  "input:not([disabled])",
  "button:not([disabled])",
  "[href]",
  "[tabindex]:not([tabindex='-1'])",
  "[data-reka-combobox-viewport]",
].join(",");

function handleTabKeydown(event: KeyboardEvent) {
  if (event.key !== "Tab" || event.isComposing) {
    return;
  }

  const panel = document.querySelector<HTMLElement>(
    '[data-testid="command-palette"]'
  );
  if (!panel) {
    return;
  }

  const focusable = [
    ...panel.querySelectorAll<HTMLElement>(TABBABLE_SELECTOR),
  ].filter(
    (element) =>
      element.getAttribute("tabindex") !== "-1" &&
      element.getClientRects().length > 0 &&
      !element.hasAttribute("aria-hidden")
  );

  if (!focusable.length) {
    event.preventDefault();
    return;
  }

  const first = focusable[0];
  const last = focusable[focusable.length - 1];
  const active = document.activeElement as HTMLElement | null;

  if (!active || !panel.contains(active)) {
    return;
  }

  if (!focusable.includes(active)) {
    event.preventDefault();
    (event.shiftKey ? last : first).focus();
    return;
  }

  if (!event.shiftKey && active === last) {
    event.preventDefault();
    first.focus();
  } else if (event.shiftKey && active === first) {
    event.preventDefault();
    last.focus();
  }
}

onMounted(() => {
  document.addEventListener("keydown", handleTabKeydown, true);
});

onBeforeUnmount(() => {
  document.removeEventListener("keydown", handleTabKeydown, true);
});
</script>

<template>
  <DialogRoot :open="open" @update:open="handleDialogOpenChange">
    <DialogPortal>
      <DialogOverlay
        class="command-palette-overlay bg-overlay fixed inset-0 z-[2000]"
      />
      <DialogContent
        class="command-palette-content border-border bg-surface-elevated fixed inset-x-0 top-4 z-[2001] mx-auto flex max-h-[min(560px,calc(100vh-2rem))] w-[calc(100vw-2rem)] max-w-[680px] flex-col overflow-hidden rounded-xl border shadow-2xl outline-hidden sm:top-[12vh]"
        aria-modal="true"
        data-halo-overlay="dialog"
        data-testid="command-palette"
        @open-auto-focus.prevent
      >
        <VisuallyHidden>
          <DialogTitle>
            {{ t("core.components.command_palette.title") }}
          </DialogTitle>
          <DialogDescription>
            {{ t("core.components.command_palette.description") }}
          </DialogDescription>
        </VisuallyHidden>

        <ComboboxRoot
          :open="true"
          :ignore-filter="true"
          :reset-search-term-on-select="false"
          :highlight-on-hover="false"
          :loop="true"
          class="flex min-h-0 flex-1 flex-col"
          @update:model-value="handleSelect"
        >
          <div
            class="border-border/60 flex flex-none items-center gap-2.5 border-b px-3.5"
          >
            <IconSearch
              class="text-foreground-subtle h-4 w-4 flex-none"
              aria-hidden="true"
            />
            <ComboboxInput
              v-model="keyword"
              auto-focus
              :placeholder="
                t('core.components.command_palette.search_placeholder')
              "
              autocomplete="off"
              autocorrect="off"
              spellcheck="false"
              class="text-foreground placeholder:text-foreground-subtle h-11 min-w-0 flex-1 border-0 bg-transparent p-0 text-[15px] outline-hidden focus:ring-0"
            />
            <IconRefreshLine
              v-if="isSearching"
              class="text-foreground-subtle h-4 w-4 flex-none animate-spin"
              :aria-label="t('core.components.global_search.states.loading')"
              role="status"
            />
            <kbd
              class="border-border bg-surface text-foreground-subtle hidden flex-none rounded-sm border px-1.5 py-0.5 text-[10px] shadow-xs sm:inline-flex!"
            >
              esc
            </kbd>
          </div>

          <ComboboxContent
            position="inline"
            class="min-h-0 flex-1 overflow-hidden py-2"
            @escape-key-down.prevent="emit('close')"
          >
            <ComboboxViewport
              class="max-h-[min(440px,calc(100vh-15rem))] overflow-y-auto overscroll-contain px-1.5"
            >
              <div
                v-if="showDefaultsSkeleton"
                class="space-y-1.5 p-1"
                aria-hidden="true"
              >
                <div
                  v-for="index in 4"
                  :key="index"
                  class="rounded-base bg-surface-muted h-9 animate-pulse"
                />
              </div>

              <div
                v-else-if="showInitialHint"
                class="flex flex-col items-center px-6 py-10 text-center"
              >
                <span
                  class="bg-surface-muted text-foreground-subtle flex h-10 w-10 items-center justify-center rounded-full"
                >
                  <IconSearch class="h-5 w-5" aria-hidden="true" />
                </span>
                <p class="text-foreground mt-3 text-sm font-medium">
                  {{ t("core.components.global_search.states.initial") }}
                </p>
                <p class="text-foreground-subtle mt-1 text-xs">
                  {{ t("core.components.command_palette.states.initial_hint") }}
                </p>
              </div>

              <div
                v-else-if="showNoResults"
                class="flex flex-col items-center px-6 py-10 text-center"
              >
                <span
                  class="bg-surface-muted text-foreground-subtle flex h-10 w-10 items-center justify-center rounded-full"
                >
                  <IconSearch class="h-5 w-5" aria-hidden="true" />
                </span>
                <p class="text-foreground mt-3 text-sm font-medium">
                  {{
                    t(
                      "core.components.command_palette.states.no_results_title",
                      {
                        keyword: normalizedKeyword,
                      }
                    )
                  }}
                </p>
                <p class="text-foreground-subtle mt-1 text-xs">
                  {{
                    t("core.components.command_palette.states.no_results_hint")
                  }}
                </p>
              </div>

              <div
                v-else-if="showSearchSkeleton"
                class="space-y-1.5 p-1"
                aria-hidden="true"
              >
                <div
                  v-for="index in 4"
                  :key="index"
                  class="rounded-base bg-surface-muted h-9 animate-pulse"
                />
              </div>

              <template v-else>
                <ComboboxGroup
                  v-for="(section, sectionIndex) in sections"
                  :key="section.id"
                  class="pb-0.5"
                >
                  <div
                    class="bg-surface-elevated sticky top-0 z-10 flex items-center justify-between px-2.5 pt-2 pb-1"
                  >
                    <ComboboxLabel
                      class="text-foreground-subtle text-[11px] font-medium"
                    >
                      {{ section.label }}
                    </ComboboxLabel>
                    <span v-if="section.action" class="contents" @click.stop>
                      <VButton
                        size="sm"
                        variant="ghost"
                        tabindex="-1"
                        @click="section.action.onSelect"
                        @pointerdown.prevent.stop
                      >
                        {{ section.action.label }}
                      </VButton>
                    </span>
                  </div>

                  <CommandPaletteItem
                    v-for="item in section.items"
                    :key="item.id"
                    :item="item"
                    :keyword="isInitial ? '' : normalizedKeyword"
                    :show-group="section.id === 'history'"
                  />

                  <div
                    v-if="sectionIndex < sections.length - 1"
                    class="bg-border/60 mx-2.5 my-1.5 h-px"
                  />
                </ComboboxGroup>

                <div
                  v-if="hasPartialFailure"
                  class="text-foreground-subtle flex items-center gap-2 px-3 py-2 text-xs"
                >
                  <IconErrorWarning
                    class="h-3.5 w-3.5 flex-none"
                    aria-hidden="true"
                  />
                  <span>
                    {{
                      t("core.components.global_search.states.partial_failure")
                    }}
                  </span>
                </div>
              </template>
            </ComboboxViewport>
          </ComboboxContent>

          <div
            class="border-border/60 flex flex-none items-center justify-between border-t px-3.5 py-2"
          >
            <div
              class="text-foreground-subtle flex flex-wrap items-center gap-x-3 gap-y-1 text-xs"
            >
              <span v-if="hasResults" class="inline-flex items-center gap-1">
                {{ t("core.components.global_search.buttons.select") }}
                <kbd
                  class="border-border bg-surface text-foreground-muted inline-flex h-5 min-w-5 items-center justify-center rounded-sm border px-1 text-[10px] shadow-xs"
                >
                  ↑
                </kbd>
                <kbd
                  class="border-border bg-surface text-foreground-muted inline-flex h-5 min-w-5 items-center justify-center rounded-sm border px-1 text-[10px] shadow-xs"
                >
                  ↓
                </kbd>
              </span>
              <span v-if="hasResults" class="inline-flex items-center gap-1">
                {{ t("core.common.buttons.confirm") }}
                <kbd
                  class="border-border bg-surface text-foreground-muted inline-flex h-5 min-w-5 items-center justify-center rounded-sm border px-1 text-[10px] shadow-xs"
                >
                  ↵
                </kbd>
              </span>
              <span class="inline-flex items-center gap-1">
                {{ t("core.common.buttons.close") }}
                <kbd
                  class="border-border bg-surface text-foreground-muted inline-flex h-5 min-w-5 items-center justify-center rounded-sm border px-1 text-[10px] shadow-xs"
                >
                  esc
                </kbd>
              </span>
            </div>
            <span class="text-foreground-subtle hidden text-xs sm:inline!">
              {{ t("core.components.command_palette.title") }}
            </span>
          </div>
        </ComboboxRoot>
      </DialogContent>
    </DialogPortal>
  </DialogRoot>
</template>

<style scoped>
.command-palette-overlay[data-state="open"] {
  animation: command-palette-overlay-in 160ms ease-out;
}

.command-palette-content[data-state="open"] {
  animation: command-palette-content-in 180ms cubic-bezier(0.32, 0.72, 0, 1);
}

@keyframes command-palette-overlay-in {
  from {
    opacity: 0;
  }
  to {
    opacity: 1;
  }
}

@keyframes command-palette-content-in {
  from {
    opacity: 0;
    transform: translateY(-8px) scale(0.98);
  }
  to {
    opacity: 1;
    transform: translateY(0) scale(1);
  }
}

@media (prefers-reduced-motion: reduce) {
  .command-palette-overlay,
  .command-palette-content {
    animation: none !important;
  }
}
</style>
