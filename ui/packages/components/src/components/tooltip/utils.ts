import type {
  TooltipContent,
  TooltipDelayOptions,
  TooltipOptions,
  TooltipPlacement,
  TooltipTrigger,
} from "./types";

export const SHOW_EVENT_MAP: Record<TooltipTrigger, string> = {
  hover: "mouseenter",
  focus: "focus",
  click: "click",
  touch: "touchstart",
  pointer: "pointerdown",
};

export const HIDE_EVENT_MAP: Record<TooltipTrigger, string> = {
  hover: "mouseleave",
  focus: "blur",
  click: "click",
  touch: "touchend",
  pointer: "pointerup",
};

const PLACEMENTS: TooltipPlacement[] = [
  "auto",
  "auto-start",
  "auto-end",
  "top",
  "top-start",
  "top-end",
  "right",
  "right-start",
  "right-end",
  "bottom",
  "bottom-start",
  "bottom-end",
  "left",
  "left-start",
  "left-end",
];

const DEFAULT_DELAYS: Record<string, TooltipDelayOptions> = {
  tooltip: { show: 200, hide: 0 },
  dropdown: { show: 0, hide: 0 },
};

export function resolveTheme(theme?: string): string {
  return theme || "tooltip";
}

export function toNumber(value: unknown, fallback: number): number {
  if (value === undefined || value === null || value === "") {
    return fallback;
  }

  const number = typeof value === "number" ? value : Number(value);

  return Number.isFinite(number) ? number : fallback;
}

export function resolveDelay(
  delay: TooltipOptions["delay"],
  theme?: string
): TooltipDelayOptions {
  const defaults =
    DEFAULT_DELAYS[resolveTheme(theme)] ?? DEFAULT_DELAYS.tooltip;

  if (delay === undefined || delay === null || delay === "") {
    return { ...defaults };
  }

  if (typeof delay === "object") {
    return {
      show: toNumber(delay.show, 0),
      hide: toNumber(delay.hide, 0),
    };
  }

  const value = toNumber(delay, defaults.show);

  return { show: value, hide: value };
}

export function resolvePlacement(
  placement?: string,
  modifiers?: Partial<Record<string, boolean>>
): TooltipPlacement | undefined {
  if (placement && PLACEMENTS.includes(placement as TooltipPlacement)) {
    return placement as TooltipPlacement;
  }

  const base = ["auto", "top", "bottom", "left", "right"].find(
    (value) => modifiers?.[value]
  );

  if (!base) {
    return undefined;
  }

  const alignment = ["start", "end"].find((value) => modifiers?.[value]);
  const candidate = alignment ? `${base}-${alignment}` : base;

  return PLACEMENTS.includes(candidate as TooltipPlacement)
    ? (candidate as TooltipPlacement)
    : undefined;
}

export function splitPlacement(placement: TooltipPlacement = "top"): {
  side: "top" | "right" | "bottom" | "left";
  align: "start" | "center" | "end";
} {
  const normalized = placement.startsWith("auto")
    ? placement.replace("auto", "top")
    : placement;
  const [side, align = "center"] = normalized.split("-");

  return {
    side: side as "top" | "right" | "bottom" | "left",
    align: (align || "center") as "start" | "center" | "end",
  };
}

export function resolveTriggers(
  triggers: TooltipTrigger[] | undefined,
  theme?: string
): TooltipTrigger[] {
  if (triggers) {
    return triggers;
  }

  return resolveTheme(theme) === "dropdown"
    ? ["click"]
    : ["hover", "focus", "touch"];
}

export function resolveShowTriggers(
  options: Pick<TooltipOptions, "triggers" | "showTriggers" | "theme">
): TooltipTrigger[] {
  const triggers = resolveTriggers(options.triggers, options.theme);

  if (typeof options.showTriggers === "function") {
    return options.showTriggers(triggers);
  }

  return options.showTriggers ?? triggers;
}

export function resolveHideTriggers(
  options: Pick<TooltipOptions, "triggers" | "hideTriggers" | "theme">
): TooltipTrigger[] {
  const triggers = resolveTriggers(options.triggers, options.theme);

  if (typeof options.hideTriggers === "function") {
    return options.hideTriggers(triggers);
  }

  if (options.hideTriggers) {
    return options.hideTriggers;
  }

  return resolveTheme(options.theme) === "dropdown"
    ? triggers
    : Array.from(new Set([...triggers, "click"]));
}

export interface ResolvedTriggerEvents {
  show: string[];
  hide: string[];
  toggle: string[];
}

export function resolveTriggerEvents(
  options: Pick<
    TooltipOptions,
    "triggers" | "showTriggers" | "hideTriggers" | "theme"
  >
): ResolvedTriggerEvents {
  const showEvents = new Set<string>();
  const hideEvents = new Set<string>();

  for (const trigger of resolveShowTriggers(options)) {
    const event = SHOW_EVENT_MAP[trigger];

    if (event) {
      showEvents.add(event);
    }
  }

  for (const trigger of resolveHideTriggers(options)) {
    const event = HIDE_EVENT_MAP[trigger];

    if (event) {
      hideEvents.add(event);
    }
  }

  return {
    show: Array.from(showEvents).filter((event) => !hideEvents.has(event)),
    hide: Array.from(hideEvents).filter((event) => !showEvents.has(event)),
    toggle: Array.from(showEvents).filter((event) => hideEvents.has(event)),
  };
}

export function hasTooltipContent(content: TooltipContent): boolean {
  return (
    content !== null &&
    content !== undefined &&
    content !== false &&
    content !== ""
  );
}

export function triggerSignature(options: TooltipOptions): string {
  return JSON.stringify({
    show: resolveShowTriggers(options),
    hide: resolveHideTriggers(options),
  });
}
