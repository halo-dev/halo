import { useEventListener } from "@vueuse/core";
import {
  nextTick,
  onBeforeUnmount,
  ref,
  toValue,
  watch,
  type MaybeRefOrGetter,
} from "vue";

const RELEASE_TIMEOUT = 1000;

interface ScrollSpyOptions {
  getElement: (id: string) => HTMLElement | null | undefined;
  /** Distance from the viewport top at which a section becomes active. */
  offset: MaybeRefOrGetter<number>;
}

/**
 * Tracks which section of a window-scrolled page is being read, and scrolls
 * to a section without the indicator jumping across the sections passed on
 * the way.
 */
export function useSectionScrollSpy(
  ids: MaybeRefOrGetter<string[]>,
  { getElement, offset }: ScrollSpyOptions
) {
  const activeId = ref<string>();

  let locked = false;
  let releaseTimer: ReturnType<typeof setTimeout> | undefined;

  function update() {
    if (locked) {
      return;
    }
    const list = toValue(ids);
    if (!list.length) {
      activeId.value = undefined;
      return;
    }

    const { scrollY, innerHeight } = window;
    const atBottom =
      scrollY > 0 &&
      innerHeight + scrollY >= document.documentElement.scrollHeight - 2;
    if (atBottom) {
      activeId.value = list[list.length - 1];
      return;
    }

    const threshold = toValue(offset);
    let current = list[0];
    for (const id of list) {
      const element = getElement(id);
      if (!element) {
        continue;
      }
      if (element.getBoundingClientRect().top > threshold) {
        break;
      }
      current = id;
    }
    activeId.value = current;
  }

  function unlock() {
    locked = false;
    clearTimeout(releaseTimer);
    releaseTimer = undefined;
    window.removeEventListener("scrollend", unlock);
  }

  function scrollTo(id: string, behavior: ScrollBehavior = "smooth") {
    const element = getElement(id);
    if (!element) {
      return;
    }
    unlock();
    activeId.value = id;
    locked = true;
    window.addEventListener("scrollend", unlock, { once: true });
    releaseTimer = setTimeout(unlock, RELEASE_TIMEOUT);
    element.scrollIntoView({ behavior, block: "start" });
  }

  useEventListener(window, "scroll", update, { passive: true });
  useEventListener(window, "resize", update, { passive: true });
  watch(
    () => toValue(ids),
    (list) => {
      // The ids may change while locked (for example when a search filters
      // the clicked section out), so release the lock and re-sync the
      // active id.
      if (locked && (!activeId.value || !list.includes(activeId.value))) {
        unlock();
      }
      nextTick(update);
    },
    { immediate: true }
  );
  onBeforeUnmount(unlock);

  return { activeId, scrollTo };
}
