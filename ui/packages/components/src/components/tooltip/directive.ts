import {
  createApp,
  h,
  markRaw,
  reactive,
  type App,
  type Directive,
  type DirectiveBinding,
} from "vue";
import TooltipDirectiveHost from "./TooltipDirectiveHost.vue";
import type {
  TooltipDirectiveEntry,
  TooltipOptions,
  TooltipTrigger,
} from "./types";
import {
  hasTooltipContent,
  resolveDelay,
  resolveHideTriggers,
  resolvePlacement,
  resolveShowTriggers,
  triggerSignature,
} from "./utils";

type TooltipValue = string | number | TooltipOptions | null | undefined | false;

interface TooltipPopperInstance {
  show(): void;
  hide(): void;
  readonly options: TooltipOptions;
}

type TooltipElement = Element & {
  __vTooltipEntry?: TooltipDirectiveEntry;
  $_popper?: TooltipPopperInstance;
};

type Listener = [
  event: string,
  listener: EventListener,
  options: AddEventListenerOptions | undefined,
];

const SHOW_EVENT_MAP: Record<TooltipTrigger, string> = {
  hover: "mouseenter",
  focus: "focus",
  click: "click",
  touch: "touchstart",
  pointer: "pointerdown",
};

const HIDE_EVENT_MAP: Record<TooltipTrigger, string> = {
  hover: "mouseleave",
  focus: "blur",
  click: "click",
  touch: "touchend",
  pointer: "pointerup",
};

const entries = reactive<TooltipDirectiveEntry[]>([]);
const eventCleanup = new Map<number, () => void>();
const timerStates = new Map<
  number,
  {
    show?: ReturnType<typeof setTimeout>;
    hide?: ReturnType<typeof setTimeout>;
  }
>();

let directiveApp: App<Element> | null = null;
let mountTarget: HTMLElement | null = null;
let uid = 0;

function ensureDirectiveApp() {
  if (!directiveApp) {
    mountTarget = document.createElement("div");
    mountTarget.setAttribute("data-v-tooltip-directive", "");

    directiveApp = createApp({
      name: "VTooltipDirectiveApp",
      setup() {
        return () =>
          entries.map((entry) =>
            h(TooltipDirectiveHost, {
              key: entry.id,
              entry,
              "onUpdate:shown": (value: boolean) => {
                if (value) {
                  showTooltip(entry);
                } else {
                  hideTooltip(entry);
                }
              },
            })
          );
      },
    });
    directiveApp.mount(mountTarget);
  }
}

function getTimerState(id: number) {
  let state = timerStates.get(id);

  if (!state) {
    state = {};
    timerStates.set(id, state);
  }

  return state;
}

function clearTimer(id: number, type: "show" | "hide") {
  const state = timerStates.get(id);
  const timer = state?.[type];

  if (timer === undefined) {
    return;
  }

  clearTimeout(timer);

  if (state) {
    state[type] = undefined;
  }
}

function clearTimers(id: number) {
  const state = timerStates.get(id);

  if (!state) {
    return;
  }

  if (state.show !== undefined) {
    clearTimeout(state.show);
  }

  if (state.hide !== undefined) {
    clearTimeout(state.hide);
  }

  timerStates.delete(id);
}

function showTooltip(entry: TooltipDirectiveEntry) {
  clearTimers(entry.id);

  if (!entry.options.disabled) {
    entry.shown = true;
  }
}

function hideTooltip(entry: TooltipDirectiveEntry) {
  clearTimers(entry.id);
  entry.shown = false;
}

function scheduleShow(entry: TooltipDirectiveEntry) {
  if (entry.options.disabled) {
    return;
  }

  clearTimer(entry.id, "hide");
  clearTimer(entry.id, "show");

  const { show } = resolveDelay(entry.options.delay, entry.options.theme);

  if (show <= 0) {
    entry.shown = true;
    return;
  }

  getTimerState(entry.id).show = setTimeout(() => {
    const state = timerStates.get(entry.id);

    if (state) {
      state.show = undefined;
    }

    entry.shown = true;
  }, show);
}

function scheduleHide(entry: TooltipDirectiveEntry) {
  clearTimer(entry.id, "show");
  clearTimer(entry.id, "hide");

  const { hide } = resolveDelay(entry.options.delay, entry.options.theme);

  if (hide <= 0) {
    entry.shown = false;
    return;
  }

  getTimerState(entry.id).hide = setTimeout(() => {
    const state = timerStates.get(entry.id);

    if (state) {
      state.hide = undefined;
    }

    entry.shown = false;
  }, hide);
}

function cleanupEvents(id: number) {
  eventCleanup.get(id)?.();
  eventCleanup.delete(id);
}

function bindEvents(entry: TooltipDirectiveEntry) {
  cleanupEvents(entry.id);

  const element = entry.reference;
  const listeners: Listener[] = [];
  const shownEvents = new WeakSet<Event>();

  const add = (
    event: string,
    listener: EventListener,
    options?: AddEventListenerOptions
  ) => {
    element.addEventListener(event, listener, options);
    listeners.push([event, listener, options]);
  };

  const onShow = (event: Event) => {
    shownEvents.add(event);
    scheduleShow(entry);
  };
  const onHide = (event: Event) => {
    if (shownEvents.has(event)) {
      return;
    }

    scheduleHide(entry);
  };

  for (const trigger of resolveShowTriggers(entry.options)) {
    add(
      SHOW_EVENT_MAP[trigger],
      onShow,
      trigger === "touch" ? { passive: true } : undefined
    );
  }

  for (const trigger of resolveHideTriggers(entry.options)) {
    add(HIDE_EVENT_MAP[trigger], onHide);
  }

  add("keydown", (event) => {
    if ((event as KeyboardEvent).key === "Escape") {
      hideTooltip(entry);
    }
  });

  eventCleanup.set(entry.id, () => {
    for (const [event, listener, options] of listeners) {
      element.removeEventListener(event, listener, options);
    }

    listeners.length = 0;
  });
}

function getOptions(binding: DirectiveBinding<TooltipValue>): TooltipOptions {
  const value = binding.value;
  let options: TooltipOptions;

  if (typeof value === "string" || typeof value === "number") {
    options = { content: value };
  } else if (value && typeof value === "object") {
    options = { ...value };
  } else {
    options = { content: false };
  }

  const placement = resolvePlacement(options.placement, binding.modifiers);

  if (placement) {
    options.placement = placement;
  } else {
    delete options.placement;
  }

  return options;
}

function createTooltip(
  element: TooltipElement,
  options: TooltipOptions
): TooltipDirectiveEntry {
  ensureDirectiveApp();

  const entry: TooltipDirectiveEntry = {
    id: uid++,
    reference: markRaw(element),
    options,
    shown: Boolean(options.shown) && !options.disabled,
  };

  entries.push(entry);

  const reactiveEntry = entries[entries.length - 1] as TooltipDirectiveEntry;

  element.__vTooltipEntry = reactiveEntry;
  element.classList.add("v-popper--has-tooltip");
  element.$_popper = {
    show: () => showTooltip(reactiveEntry),
    hide: () => hideTooltip(reactiveEntry),
    get options() {
      return reactiveEntry.options;
    },
  };

  bindEvents(reactiveEntry);

  return reactiveEntry;
}

function updateTooltip(element: TooltipElement, options: TooltipOptions) {
  const entry = element.__vTooltipEntry;

  if (!entry) {
    createTooltip(element, options);
    return;
  }

  const previous = entry.options;
  const previousSignature = triggerSignature(previous);

  entry.options = options;

  if (previousSignature !== triggerSignature(options)) {
    cleanupEvents(entry.id);
    bindEvents(entry);
  }

  if (options.disabled) {
    hideTooltip(entry);
    return;
  }

  if (options.shown !== undefined && options.shown !== previous.shown) {
    if (options.shown) {
      showTooltip(entry);
    } else {
      hideTooltip(entry);
    }
  }
}

function destroyTooltip(element: TooltipElement) {
  const entry = element.__vTooltipEntry;

  if (entry) {
    hideTooltip(entry);
    cleanupEvents(entry.id);

    const index = entries.indexOf(entry);

    if (index !== -1) {
      entries.splice(index, 1);
    }

    delete element.__vTooltipEntry;
  }

  delete element.$_popper;
  element.classList.remove("v-popper--has-tooltip");
}

function bind(
  element: TooltipElement,
  binding: DirectiveBinding<TooltipValue>
) {
  const options = getOptions(binding);

  if (!hasTooltipContent(options.content)) {
    destroyTooltip(element);
    return;
  }

  if (!element.__vTooltipEntry) {
    createTooltip(element, options);
    return;
  }

  updateTooltip(element, options);
}

export const vTooltip: Directive<TooltipElement, TooltipValue> = {
  mounted(element, binding) {
    bind(element, binding);
  },
  updated(element, binding) {
    bind(element, binding);
  },
  beforeUnmount(element) {
    destroyTooltip(element);
  },
};
