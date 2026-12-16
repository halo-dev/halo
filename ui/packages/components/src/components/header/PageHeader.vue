<script lang="ts" setup>
import { onBeforeUnmount, onMounted, ref, watch } from "vue";
import { useComponentsI18n } from "../../locales";
import { VSkeleton } from "../skeleton";

const props = withDefaults(
  defineProps<{
    /**
     * Page title. Ignored when the `title` slot is used.
     */
    title?: string;
    /**
     * Secondary line below the title, e.g. counts, versions or timestamps.
     * Ignored when the `subtitle` slot is used.
     */
    subtitle?: string;
    /**
     * Sticks the header to the top of the viewport while scrolling.
     * Implies `bordered` and adds a shadow once the header is stuck.
     */
    sticky?: boolean;
    /**
     * Draws a bottom border. Enabled by default, and always enabled when
     * `sticky` is set.
     */
    bordered?: boolean;
    /**
     * Replaces the title and subtitle with skeletons and makes the actions inert.
     */
    loading?: boolean;
    /**
     * Truncates the title and subtitle to a single line. Set to `false` to wrap.
     */
    truncate?: boolean;
  }>(),
  {
    title: undefined,
    subtitle: undefined,
    sticky: false,
    bordered: true,
    loading: false,
    truncate: true,
  }
);

const { t } = useComponentsI18n();

const root = ref<HTMLElement | null>(null);
const isStuck = ref(false);

const SCROLLABLE_OVERFLOW_Y = new Set(["auto", "scroll", "overlay", "hidden"]);

let listeningWindow: Window | null = null;

function findScrollContainer(
  element: HTMLElement,
  view: Window
): HTMLElement | null {
  const doc = element.ownerDocument;
  let ancestor = element.parentElement;

  while (ancestor && ancestor !== doc.documentElement) {
    const { overflowY } = view.getComputedStyle(ancestor);

    if (SCROLLABLE_OVERFLOW_Y.has(overflowY)) {
      if (ancestor !== doc.body || isBodyScrollContainer(doc, view)) {
        return ancestor;
      }
      return null;
    }

    ancestor = ancestor.parentElement;
  }

  return null;
}

function isBodyScrollContainer(doc: Document, view: Window) {
  if (doc.scrollingElement === doc.body || !doc.documentElement) {
    return false;
  }

  const { overflowX, overflowY } = view.getComputedStyle(doc.documentElement);
  return overflowX !== "visible" || overflowY !== "visible";
}

function getWindowScrollTop(view: Window, doc: Document) {
  return (
    view.scrollY || view.pageYOffset || doc.scrollingElement?.scrollTop || 0
  );
}

function updateStuck() {
  const element = root.value;
  const view = element?.ownerDocument.defaultView;

  if (!props.sticky || !element || !view) {
    isStuck.value = false;
    return;
  }

  const container = findScrollContainer(element, view);

  if (container) {
    if (container.scrollTop <= 0) {
      isStuck.value = false;
      return;
    }

    isStuck.value =
      element.getBoundingClientRect().top <=
      container.getBoundingClientRect().top + container.clientTop;
    return;
  }

  if (getWindowScrollTop(view, element.ownerDocument) <= 0) {
    isStuck.value = false;
    return;
  }

  isStuck.value = element.getBoundingClientRect().top <= 0;
}

function stopTracking() {
  if (!listeningWindow) {
    return;
  }

  listeningWindow.removeEventListener("scroll", updateStuck, true);
  listeningWindow.removeEventListener("resize", updateStuck);
  listeningWindow = null;
}

function startTracking() {
  const element = root.value;
  const view = element?.ownerDocument.defaultView;

  if (!props.sticky || !element || !view) {
    return;
  }

  if (listeningWindow !== view) {
    stopTracking();
    listeningWindow = view;
    view.addEventListener("scroll", updateStuck, {
      capture: true,
      passive: true,
    });
    view.addEventListener("resize", updateStuck, { passive: true });
  }

  updateStuck();
}

watch(
  () => props.sticky,
  (sticky) => {
    if (!sticky) {
      stopTracking();
      isStuck.value = false;
      return;
    }

    startTracking();
  },
  { flush: "post" }
);
onMounted(startTracking);
onBeforeUnmount(stopTracking);
</script>

<template>
  <header
    ref="root"
    class="page-header"
    :class="{
      'page-header--bordered': bordered || sticky,
      'page-header--sticky': sticky,
      'page-header--stuck': isStuck,
      'page-header--wrapped': !truncate,
      'page-header--has-center': $slots.center,
    }"
    :aria-busy="loading ? 'true' : undefined"
  >
    <div class="page-header__leading">
      <div v-if="$slots.icon" class="page-header__icon" aria-hidden="true">
        <slot name="icon" />
      </div>

      <div class="page-header__titles">
        <template v-if="loading">
          <VSkeleton
            class="page-header__skeleton page-header__skeleton--title"
            width="11.25rem"
            height="1.25rem"
            animation="shimmer"
          />
          <VSkeleton
            class="page-header__skeleton page-header__skeleton--subtitle"
            width="7.5rem"
            height="0.625rem"
            animation="shimmer"
          />
        </template>
        <template v-else>
          <div v-if="title || $slots.title" class="page-header__titleline">
            <h1
              class="page-header__title"
              :title="$slots.title ? undefined : title"
            >
              <slot name="title">{{ title }}</slot>
            </h1>
            <div v-if="$slots.tags" class="page-header__tags">
              <slot name="tags" />
            </div>
          </div>
          <p
            v-if="subtitle || $slots.subtitle"
            class="page-header__subtitle"
            :title="$slots.subtitle ? undefined : subtitle"
          >
            <slot name="subtitle">{{ subtitle }}</slot>
          </p>
        </template>
      </div>
    </div>

    <div v-if="$slots.center" class="page-header__center">
      <slot name="center" />
    </div>

    <div
      v-if="$slots.actions"
      class="page-header__actions"
      :class="{ 'page-header__actions--loading': loading }"
      role="group"
      :aria-label="t('page_header.actions')"
      :inert="loading || undefined"
    >
      <slot name="actions" />
    </div>
  </header>
</template>

<style>
@reference "../../styles/tailwind.css";

.page-header {
  --page-header-bg: var(--ui-color-surface);
  --page-header-text: var(--ui-color-foreground);
  --page-header-subtle: var(--ui-color-foreground-muted);
  --page-header-border: color-mix(
    in oklab,
    var(--ui-color-border) 50%,
    var(--ui-color-surface)
  );
  box-sizing: border-box;
  display: flex;
  flex: 0 0 auto;
  flex-wrap: nowrap;
  align-items: center;
  justify-content: space-between;
  gap: theme("spacing.2") theme("spacing.4");
  min-height: 3.5rem;
  padding: theme("spacing.2") theme("spacing.4");
  color: var(--page-header-text);
  background-color: var(--page-header-bg);

  &.page-header--bordered {
    border-bottom: 1px solid var(--page-header-border);
  }

  &.page-header--sticky {
    position: sticky;
    top: 0;
    z-index: 10;
  }

  &.page-header--stuck {
    box-shadow: var(--ui-shadow-md);
  }

  .page-header__leading {
    display: flex;
    align-items: center;
    gap: theme("spacing.2");
    flex: 1 1 auto;
    min-width: 0;
  }

  .page-header__icon {
    display: inline-grid;
    place-items: center;
    flex: none;
    /* Match the title so `1em` icon slots keep their previous size. */
    font-size: 1.25rem;
  }

  .page-header__titles {
    display: flex;
    flex-direction: column;
    gap: 2px;
    flex: 1 1 auto;
    min-width: 0;
  }

  .page-header__titleline {
    display: flex;
    align-items: center;
    gap: theme("spacing.2");
    min-width: 0;
  }

  .page-header__title {
    margin: 0;
    min-width: 0;
    font-size: 1.25rem;
    font-weight: 700;
    line-height: 1.4;
    color: var(--page-header-text);
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }

  .page-header__subtitle {
    margin: 0;
    min-width: 0;
    font-size: 0.75rem;
    line-height: 1.4;
    color: var(--page-header-subtle);
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }

  .page-header__tags {
    display: flex;
    align-items: center;
    gap: theme("spacing.1");
    flex: none;
  }

  .page-header__center {
    display: contents;
  }

  .page-header__actions {
    display: flex;
    align-items: center;
    justify-content: flex-end;
    gap: theme("spacing.2");
    flex: none;
    margin-left: auto;

    &.page-header__actions--loading {
      pointer-events: none;
      opacity: 0.45;
    }
  }

  &.page-header--wrapped {
    .page-header__title,
    .page-header__subtitle {
      white-space: normal;
      overflow: visible;
      text-overflow: clip;
      overflow-wrap: anywhere;
    }

    .page-header__titleline {
      flex-wrap: wrap;
      align-items: flex-start;
    }
  }
}

/* Tailwind's `sm` breakpoint: below it the header wraps when actions do not fit. */
@media (max-width: 639px) {
  .page-header {
    flex-wrap: wrap;
  }

  .page-header__actions {
    flex: 0 1 auto;
    min-width: 0;
    max-width: 100%;
    flex-wrap: wrap;
  }

  .page-header--has-center {
    .page-header__leading {
      flex: 0 1 auto;
    }

    .page-header__actions {
      margin-left: auto;
    }
  }
}

/* Center the middle slot on the header itself instead of spacing it between
   the leading and actions groups, whose widths usually differ. */
@media (min-width: 640px) {
  .page-header--has-center {
    display: grid;
    grid-template-columns: minmax(0, 1fr) auto minmax(0, 1fr);

    .page-header__center {
      display: flex;
      align-items: center;
      justify-content: center;
      min-width: 0;
    }

    .page-header__actions {
      justify-self: end;
      margin-left: 0;
    }
  }
}
</style>
