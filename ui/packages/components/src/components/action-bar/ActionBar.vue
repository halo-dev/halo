<script lang="ts" setup>
import { computed, ref, useSlots } from "vue";
import { IconClose } from "../../icons/icons";
import { useComponentsI18n } from "../../locales";
import { VButton } from "../button";

defineOptions({ name: "VActionBar" });

const props = withDefaults(
  defineProps<{
    /**
     * Controls whether the action bar is shown. It is usually driven by the
     * selection state of the list.
     */
    open?: boolean;
    /**
     * Whether to hide the action bar while a modal is open. Set it to false
     * when the action bar belongs to a list rendered inside a modal.
     */
    hideOnModal?: boolean;
    /**
     * Teleport target for the action bar. Point it at the modal content when
     * the list lives in a modal so the controls stay in its focus scope.
     */
    teleportTo?: string | HTMLElement;
    /**
     * Number of selected items shown in the leading count. Omit it for
     * non-selection action bars, optionally together with the summary slot.
     */
    count?: number;
    /** Accessible name of the toolbar. */
    ariaLabel?: string;
    /** Accessible name of the close button. */
    closeLabel?: string;
  }>(),
  {
    open: false,
    hideOnModal: true,
    teleportTo: "body",
    count: undefined,
    ariaLabel: undefined,
    closeLabel: undefined,
  }
);

const emit = defineEmits<{
  (event: "close"): void;
}>();

const { t } = useComponentsI18n();
const slots = useSlots();

const visible = computed(() => props.open);
const hasCount = computed(() => typeof props.count === "number");
const hasSummary = computed(() => hasCount.value || !!slots.summary);
const selectedLabel = computed(() =>
  props.count === 1
    ? t("action_bar.item_selected")
    : t("action_bar.items_selected")
);
const selectedSummary = computed(() =>
  hasCount.value ? `${props.count} ${selectedLabel.value}` : ""
);
const toolbarLabel = computed(
  () =>
    props.ariaLabel ??
    (hasCount.value ? t("action_bar.actions") : t("action_bar.generic_actions"))
);
const clearLabel = computed(
  () =>
    props.closeLabel ??
    (hasCount.value ? t("action_bar.clear") : t("common.close"))
);

const toolbar = ref<HTMLElement | null>(null);

function getToolbarButtons() {
  if (!toolbar.value) {
    return [];
  }

  return Array.from(
    toolbar.value.querySelectorAll<HTMLElement>(
      'button:not([disabled]):not([aria-disabled="true"]), [role="button"]:not([aria-disabled="true"])'
    )
  );
}

function handleKeydown(event: KeyboardEvent) {
  if (event.key === "Escape") {
    const activeElement = document.activeElement as HTMLElement | null;

    if (
      document.querySelector('[role="menu"][data-state="open"]') ||
      activeElement?.closest('[aria-expanded="true"]')
    ) {
      return;
    }

    event.preventDefault();
    event.stopPropagation();
    emit("close");
    return;
  }

  if (!["ArrowLeft", "ArrowRight", "Home", "End"].includes(event.key)) {
    return;
  }

  const buttons = getToolbarButtons();

  if (!buttons.length) {
    return;
  }

  event.preventDefault();

  const activeElement = document.activeElement as HTMLElement | null;
  const currentIndex = buttons.findIndex(
    (button) =>
      button === activeElement || button.contains(activeElement as Node | null)
  );

  let nextIndex = 0;

  if (event.key === "End") {
    nextIndex = buttons.length - 1;
  } else if (event.key === "ArrowRight") {
    nextIndex = currentIndex < 0 ? 0 : (currentIndex + 1) % buttons.length;
  } else if (event.key === "ArrowLeft") {
    nextIndex =
      currentIndex < 0
        ? buttons.length - 1
        : (currentIndex - 1 + buttons.length) % buttons.length;
  }

  buttons[nextIndex]?.focus();
}
</script>

<template>
  <Teleport :to="teleportTo">
    <Transition
      enter-active-class="transition duration-200 ease-out motion-reduce:transition-none"
      enter-from-class="translate-y-2 opacity-0"
      enter-to-class="translate-y-0 opacity-100"
      leave-active-class="transition duration-150 ease-in motion-reduce:transition-none"
      leave-from-class="translate-y-0 opacity-100"
      leave-to-class="translate-y-2 opacity-0"
    >
      <div
        v-if="visible"
        class="action-bar"
        :class="{ 'action-bar--keep-on-modal': !hideOnModal }"
      >
        <div
          ref="toolbar"
          class="action-bar__surface"
          :class="{ 'action-bar__surface--summaryless': !hasSummary }"
          role="toolbar"
          :aria-label="toolbarLabel"
          @keydown="handleKeydown"
        >
          <div
            v-if="hasSummary"
            class="action-bar__summary"
            role="status"
            aria-live="polite"
            aria-atomic="true"
          >
            <slot name="summary">
              <span class="action-bar__count" aria-hidden="true">{{
                count
              }}</span>
              <span class="action-bar__text" aria-hidden="true">
                {{ selectedLabel }}
              </span>
              <span class="sr-only">{{ selectedSummary }}</span>
            </slot>
          </div>
          <span
            v-if="hasSummary"
            class="action-bar__separator hidden sm:block"
            aria-hidden="true"
          ></span>
          <div class="action-bar__actions">
            <slot />
          </div>
          <span
            class="action-bar__separator hidden sm:block"
            aria-hidden="true"
          ></span>
          <VButton
            class="action-bar__close"
            :label="clearLabel"
            variant="ghost"
            size="sm"
            @click="emit('close')"
          >
            <template #icon>
              <IconClose />
            </template>
          </VButton>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<style>
@reference "../../styles/tailwind.css";

.action-bar {
  position: fixed;
  right: 0;
  bottom: calc(4.25rem + env(safe-area-inset-bottom));
  left: 0;
  z-index: 2000;
  display: flex;
  justify-content: center;
  padding-inline: theme("spacing.4");
  pointer-events: none;

  @media (min-width: theme("screens.md")) {
    bottom: theme("spacing.6");
    left: theme("width.64");
  }
}

.action-bar__surface {
  @apply border-border bg-surface/95 text-foreground pointer-events-auto flex max-w-full flex-wrap items-center gap-2 rounded-2xl border p-2 shadow-xl backdrop-blur transition-transform duration-300 ease-out;

  transition-delay: 100ms;
}

@media (prefers-reduced-motion: no-preference) {
  .action-bar__surface:hover {
    transform: scale(1.05);
  }
}

.action-bar__summary {
  @apply flex shrink-0 items-center gap-2 pl-1;
}

.action-bar__count {
  @apply bg-surface-muted text-foreground-secondary inline-flex h-7 min-w-7 items-center justify-center rounded-full px-2 text-sm font-medium tabular-nums;
}

.action-bar__text {
  @apply text-foreground-secondary text-sm;
}

.action-bar__actions {
  @apply flex min-w-0 flex-wrap items-center gap-1;
}

.action-bar__actions .btn,
.action-bar__close {
  --btn-height: var(--ui-control-height-lg);
  --btn-icon-size: var(--ui-control-icon-size-lg);
}

.action-bar__actions .btn:not(.btn-circle):not(.btn-round),
.action-bar__close:not(.btn-circle):not(.btn-round) {
  border-radius: 0.5rem;
}

.action-bar__separator {
  @apply bg-border h-5 w-px shrink-0;
}

body:has(.modal-content[data-state="open"])
  .action-bar:not(.action-bar--keep-on-modal),
body:has(.dialog-content[data-state="open"]) .action-bar,
body:has(.drawer-panel[data-state="open"]) .action-bar {
  display: none;
}

@media (max-width: 639px) {
  .action-bar .action-bar__surface {
    display: grid;
    grid-template-areas:
      "summary close"
      "actions actions";
    grid-template-columns: minmax(0, 1fr) auto;
    row-gap: 0.5rem;
  }

  .action-bar .action-bar__surface--summaryless {
    grid-template-areas: "actions close";
    grid-template-columns: minmax(0, 1fr) auto;
  }

  .action-bar .action-bar__summary {
    grid-area: summary;
  }

  .action-bar .action-bar__close {
    grid-area: close;
  }

  .action-bar .action-bar__actions {
    display: flex;
    flex-wrap: wrap;
    grid-area: actions;
    gap: 0.5rem;
    width: 100%;
  }

  .action-bar .action-bar__actions .btn:not(.btn-icon-only) {
    flex: 1 1 calc(50% - 0.25rem);
    width: 100%;
  }
}
</style>
