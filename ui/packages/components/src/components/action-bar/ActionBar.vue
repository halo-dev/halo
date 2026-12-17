<script lang="ts" setup>
import { computed, onBeforeUnmount, ref, useSlots, watch } from "vue";
import { IconClose } from "../../icons/icons";
import { useComponentsI18n } from "../../locales";
import { VButton } from "../button";
import { provideDropdownMenuScope } from "../dropdown/scope";

defineOptions({ name: "VActionBar" });

const props = withDefaults(
  defineProps<{
    /**
     * Controls whether the action bar is shown. It is usually driven by the
     * selection state of the list.
     *
     * @example
     * ```vue
     * <VActionBar :open="selected.length > 0" :count="selected.length" @close="selected = []">
     *   <VButton color="danger" variant="soft">Delete</VButton>
     * </VActionBar>
     * ```
     */
    open?: boolean;
    /**
     * Whether to hide the action bar while a modal is open. Set it to false
     * when the action bar belongs to a list rendered inside a modal.
     */
    hideOnModal?: boolean;
    /**
     * Positions the action bar relative to its Teleport container instead of
     * the viewport. Defaults to true when `teleportTo` is not `"body"`.
     */
    contained?: boolean;
    /**
     * Teleport target for the action bar. Point it at the modal content when
     * the list lives in a modal so the controls stay in its focus scope. When
     * the list lives in a third-party Reka Dialog, mark that dialog's content
     * with `data-halo-overlay="modal"` (or use `.modal-content`) so Escape can
     * be handled by the ActionBar instead of being blocked as a nested overlay.
     */
    teleportTo?: string | HTMLElement;
    /**
     * Number of selected items shown in the leading count. Omit it for
     * non-selection action bars, optionally together with the summary slot.
     */
    count?: number;
    /**
     * Whether all items in the current view are selected. When provided, shows
     * a compact toggle button in the summary area that emits `toggle-select-all`.
     */
    allSelected?: boolean;
    /** Accessible name of the toolbar. */
    ariaLabel?: string;
    /** Accessible name of the close button. */
    closeLabel?: string;
  }>(),
  {
    open: false,
    hideOnModal: true,
    contained: undefined,
    teleportTo: "body",
    count: undefined,
    allSelected: undefined,
    ariaLabel: undefined,
    closeLabel: undefined,
  }
);

const emit = defineEmits<{
  (event: "close"): void;
  (event: "toggle-select-all"): void;
}>();

const { t } = useComponentsI18n();
const slots = useSlots();

provideDropdownMenuScope(false);

const visible = computed(() => props.open);
const mounted = ref(props.open);
const isContained = computed(
  () => props.contained ?? props.teleportTo !== "body"
);
const hasCount = computed(() => typeof props.count === "number");
const hasSummary = computed(() => hasCount.value || Boolean(slots.summary));
const showSelectAll = computed(
  () => hasCount.value && typeof props.allSelected === "boolean"
);
const selectAllLabel = computed(() =>
  props.allSelected ? t("action_bar.deselect_all") : t("action_bar.select_all")
);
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

function handleAfterLeave() {
  if (!props.open) {
    mounted.value = false;
  }
}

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

function isEditableElement(target: EventTarget | null): boolean {
  if (!(target instanceof HTMLElement)) {
    return false;
  }

  if (target.isContentEditable) {
    return true;
  }

  const tagName = target.tagName;
  if (tagName === "TEXTAREA" || tagName === "SELECT") {
    return true;
  }

  if (tagName === "INPUT") {
    const inputType = (target as HTMLInputElement).type;
    return inputType !== "checkbox" && inputType !== "radio";
  }

  return false;
}

const MODAL_SELECTOR = '.modal-content, [data-halo-overlay="modal"]';
const OPEN_MODAL_SELECTOR =
  '.modal-content[data-state="open"], [data-halo-overlay="modal"][data-state="open"]';
const OPEN_OVERLAY_SELECTOR = '[data-halo-overlay][data-state="open"]';

function isModalElement(element: Element) {
  return element.matches(MODAL_SELECTOR);
}

function hasBlockingOverlay(): boolean {
  const activeElement = document.activeElement as HTMLElement | null;

  // Halo overlays expose `data-halo-overlay` on their Reka content element
  // with `data-state="open"` while visible. Any marked non-modal overlay
  // blocks Escape; keep the legacy class, test id and Reka role selectors so
  // existing plugin overlays continue to be recognized. Plugin dialogs hosting
  // a contained ActionBar should mark their Reka DialogContent with
  // `data-halo-overlay="modal"` so it is recognized as the container modal;
  // unmarked dialogs stay blocking to avoid closing both on one Escape.
  const openOverlays = document.querySelectorAll(OPEN_OVERLAY_SELECTOR);

  if (
    document.querySelector(
      [
        '[role="menu"][data-state="open"]',
        '.dialog-content[data-state="open"]',
        '.drawer-panel[data-state="open"]',
        '[data-testid="command-palette"][data-state="open"]',
      ].join(", ")
    ) ||
    Array.from(openOverlays).some((element) => !isModalElement(element)) ||
    activeElement?.closest('[aria-expanded="true"]')
  ) {
    return true;
  }

  const openDialogs = document.querySelectorAll<HTMLElement>(
    '[role="dialog"][data-state="open"], [role="alertdialog"][data-state="open"]'
  );

  if (Array.from(openDialogs).some((element) => !isModalElement(element))) {
    return true;
  }

  const openModals = document.querySelectorAll(OPEN_MODAL_SELECTOR);

  if (!openModals.length) {
    return false;
  }

  if (!isContained.value && props.hideOnModal) {
    return true;
  }

  if (isContained.value) {
    const hostModal = toolbar.value?.closest(MODAL_SELECTOR);
    if (!hostModal) {
      return true;
    }

    const topmostModal = openModals[openModals.length - 1];
    return Boolean(topmostModal && topmostModal !== hostModal);
  }

  return false;
}

function handleWindowKeydown(event: KeyboardEvent) {
  if (!props.open || event.key !== "Escape") {
    return;
  }

  if (event.defaultPrevented || event.isComposing) {
    return;
  }

  if (isEditableElement(event.target) || hasBlockingOverlay()) {
    return;
  }

  event.preventDefault();
  event.stopPropagation();
  emit("close");
}

watch(
  () => props.open,
  (isOpen) => {
    if (isOpen) {
      mounted.value = true;
      window.addEventListener("keydown", handleWindowKeydown, true);
      return;
    }

    window.removeEventListener("keydown", handleWindowKeydown, true);
  },
  { immediate: true }
);

onBeforeUnmount(() => {
  window.removeEventListener("keydown", handleWindowKeydown, true);
});

function handleToolbarKeydown(event: KeyboardEvent) {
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
  <Teleport v-if="mounted" :to="teleportTo">
    <Transition
      appear
      enter-active-class="transition duration-200 ease-out motion-reduce:transition-none"
      enter-from-class="translate-y-2 opacity-0"
      enter-to-class="translate-y-0 opacity-100"
      leave-active-class="transition duration-150 ease-in motion-reduce:transition-none"
      leave-from-class="translate-y-0 opacity-100"
      leave-to-class="translate-y-2 opacity-0"
      @after-leave="handleAfterLeave"
    >
      <div
        v-if="visible"
        class="action-bar"
        :class="{
          'action-bar--keep-on-modal': !hideOnModal,
          'action-bar--contained': isContained,
        }"
      >
        <div
          ref="toolbar"
          class="action-bar__surface"
          :class="{ 'action-bar__surface--summaryless': !hasSummary }"
          role="toolbar"
          :aria-label="toolbarLabel"
          @keydown="handleToolbarKeydown"
        >
          <div v-if="hasSummary" class="action-bar__summary">
            <div
              class="action-bar__status"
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
            <button
              v-if="showSelectAll"
              type="button"
              class="action-bar__select-all"
              @click="emit('toggle-select-all')"
            >
              {{ selectAllLabel }}
            </button>
          </div>
          <span
            v-if="hasSummary"
            class="action-bar__separator"
            aria-hidden="true"
          ></span>
          <div class="action-bar__actions">
            <slot />
          </div>
          <span class="action-bar__separator" aria-hidden="true"></span>
          <VButton
            class="action-bar__close"
            :label="clearLabel"
            variant="ghost"
            shape="round"
            size="sm"
            @click="emit('close')"
          >
            <span class="action-bar__close-inner">
              <kbd class="action-bar__kbd" aria-hidden="true"> Esc </kbd>
              <IconClose class="action-bar__close-icon" aria-hidden="true" />
            </span>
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
  bottom: calc(4rem + env(safe-area-inset-bottom));
  left: 0;
  z-index: 40;
  container-type: inline-size;
  display: flex;
  justify-content: center;
  padding-inline: theme("spacing.3");
  pointer-events: none;

  @media (min-width: theme("screens.md")) {
    bottom: theme("spacing.6");
    left: var(--ui-action-bar-offset-left, 0px);
    padding-inline: theme("spacing.4");
  }
}

.action-bar--contained {
  position: absolute;
  right: 0;
  bottom: theme("spacing.4");
  left: 0;
  z-index: 10;
  padding-inline: theme("spacing.4");
}

.modal-content:has(> .modal-footer) > .action-bar--contained {
  bottom: 4.5rem;
}

.modal-content:has(> .action-bar--contained) .modal-body-content {
  padding-bottom: 5rem;
}

.action-bar__surface {
  @apply bg-surface-elevated/95 text-foreground pointer-events-auto flex max-w-full flex-wrap items-center gap-1 rounded-full border py-1.5 pr-2 pl-3 backdrop-blur-md;

  border-color: color-mix(
    in oklab,
    var(--ui-color-border-strong) 82%,
    transparent
  );
  box-shadow:
    var(--ui-shadow-xl),
    0 0 0 1px color-mix(in oklab, var(--ui-color-foreground) 4%, transparent);
}

[data-theme="dark"] .action-bar__surface {
  border-color: color-mix(
    in oklab,
    var(--ui-color-border-strong) 85%,
    transparent
  );
  box-shadow:
    var(--ui-shadow-xl),
    inset 0 1px 0
      color-mix(in oklab, var(--ui-color-foreground) 10%, transparent);
}

.action-bar__summary {
  @apply flex shrink-0 items-center gap-1.5 pr-1;
}

.action-bar__status {
  @apply flex shrink-0 items-center gap-1.5;
}

.action-bar__count {
  @apply bg-surface-muted text-foreground inline-flex h-[1.375rem] min-w-[1.375rem] items-center justify-center rounded-full px-1.5 text-xs font-semibold tabular-nums;
}

.action-bar__text {
  @apply text-foreground-secondary text-[0.8125rem] whitespace-nowrap;
}

.action-bar__select-all {
  @apply text-foreground-muted hover:bg-surface-hover hover:text-foreground active:bg-surface-pressed focus-visible:outline-ring inline-flex h-6 cursor-pointer items-center rounded-full px-2 text-xs font-medium whitespace-nowrap transition-colors focus-visible:outline-2 focus-visible:outline-offset-2;
}

.action-bar__actions {
  @apply flex min-w-0 flex-wrap items-center gap-1;
}

.action-bar__actions .btn {
  --btn-height: var(--ui-control-height-md);
  --btn-padding-x: 0.625rem;
  --btn-gap: 0.375rem;
  --btn-font-size: 0.8125rem;
  --btn-icon-size: 0.9375rem;

  border-radius: 9999px;
}

.action-bar__separator {
  @apply bg-border mx-1 h-4 w-px shrink-0;
}

.action-bar__close {
  --btn-height: 1.875rem;
  --btn-padding-x: 0.5rem;
  --btn-color: var(--ui-color-foreground-muted);
}

.action-bar__close:hover {
  --btn-color: var(--ui-color-foreground);
}

.action-bar__close-inner {
  @apply inline-flex items-center gap-1.5;
}

.action-bar__close-icon {
  @apply h-[0.9375rem] w-[0.9375rem];
}

.action-bar__kbd {
  @apply bg-surface-subtle text-foreground-muted inline-flex items-center justify-center rounded-[5px] border px-1.5 font-mono text-[10.5px] leading-[1.45];

  border-color: var(--ui-color-border-strong);
}

@container (max-width: 680px) {
  .action-bar__surface {
    display: grid;
    grid-template-areas:
      "summary close"
      "actions actions";
    grid-template-columns: minmax(0, 1fr) auto;
    row-gap: 0.625rem;
    width: min(100%, 24rem);
    border-radius: 1.125rem;
    padding: 0.625rem 0.75rem 0.75rem;
  }

  .action-bar__surface--summaryless {
    grid-template-areas: "actions close";
    grid-template-columns: minmax(0, 1fr) auto;
  }

  .action-bar__summary {
    grid-area: summary;
    padding-right: 0;
  }

  .action-bar__separator,
  .action-bar__kbd {
    display: none;
  }

  .action-bar__close {
    grid-area: close;
    width: var(--btn-height);
    padding-inline: 0;
  }

  .action-bar__actions {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    grid-area: actions;
    gap: 0.4375rem;
    width: 100%;
  }

  .action-bar__actions .btn {
    --btn-height: 2.375rem;

    width: 100%;
  }

  .action-bar__actions > .btn:last-child:nth-child(odd),
  .action-bar__actions > .v-dropdown-root:last-child:nth-child(odd) > .btn {
    grid-column: 1 / -1;
  }

  .action-bar__actions .btn.btn-ghost.btn-neutral {
    background-color: var(--ui-color-surface-muted) !important;
  }

  .action-bar__actions .btn.btn-ghost.btn-neutral:hover {
    background-color: var(--ui-color-surface-hover) !important;
  }

  .action-bar__actions .btn.btn-ghost.btn-neutral:active {
    background-color: var(--ui-color-surface-pressed) !important;
  }

  .action-bar__actions .btn.btn-ghost.btn-danger {
    background-color: color-mix(
      in oklab,
      var(--ui-color-danger) 12%,
      transparent
    ) !important;
  }

  .action-bar__actions .btn.btn-ghost.btn-danger:hover {
    background-color: color-mix(
      in oklab,
      var(--ui-color-danger) 18%,
      transparent
    ) !important;
  }
}
</style>
