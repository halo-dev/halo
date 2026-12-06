import type { FilterDropdownVariant } from "./types";

export interface FilterTriggerState {
  selected: boolean;
  open: boolean;
  variant: FilterDropdownVariant;
}

/**
 * Shared trigger classes for filter style dropdowns. Kept in a plain module so
 * every class is a static string that Tailwind can detect.
 */
export function getFilterTriggerClasses(state: FilterTriggerState) {
  const highlighted = state.selected || state.open;

  if (state.variant === "inline") {
    return [
      "inline-flex h-7 cursor-pointer select-none items-center gap-1 whitespace-nowrap rounded-md px-1.5 text-xs leading-none transition-colors focus:outline-hidden focus-visible:ring-2 focus-visible:ring-ring disabled:cursor-not-allowed disabled:opacity-60",
      state.selected
        ? "bg-primary/8 text-foreground font-medium"
        : "text-foreground-secondary hover:bg-surface-muted hover:text-foreground",
    ];
  }

  if (state.variant === "plain") {
    return [
      "inline-flex h-[var(--ui-control-height-md)] cursor-pointer select-none items-center whitespace-nowrap rounded-md px-[var(--ui-control-padding-x-xs)] leading-[var(--ui-control-line-height-md)] transition-colors focus:outline-hidden focus-visible:ring-2 focus-visible:ring-ring disabled:cursor-not-allowed disabled:opacity-60",
      highlighted ? "text-foreground" : "text-foreground-secondary",
      state.open
        ? "bg-surface-muted"
        : "hover:bg-surface-muted hover:text-foreground",
    ];
  }

  return [
    "inline-flex h-[var(--ui-control-height-md)] cursor-pointer select-none items-center whitespace-nowrap rounded-md text-[length:var(--ui-control-font-size-md)] leading-[var(--ui-control-line-height-md)] transition-colors focus:outline-hidden focus-visible:ring-2 focus-visible:ring-ring disabled:cursor-not-allowed disabled:opacity-60",
    highlighted ? "text-foreground" : "text-foreground-secondary",
    state.selected ? "font-semibold" : "",
    state.variant === "outline"
      ? [
          "border border-input bg-surface px-[var(--ui-control-padding-x-md)]",
          state.open
            ? "border-ring"
            : "hover:border-foreground-muted hover:text-foreground",
        ]
      : [
          "px-[var(--ui-control-padding-x-xs)] active:bg-surface-muted",
          state.open
            ? "bg-surface-muted"
            : "hover:bg-surface-muted hover:text-foreground",
        ],
  ];
}
