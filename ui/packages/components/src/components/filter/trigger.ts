import type { FilterDropdownVariant } from "./types";

export const filterTriggerValueClasses =
  "bg-surface-muted text-foreground ring-border-strong max-w-40 truncate rounded-full px-2 py-0.5 leading-4 font-medium ring-1";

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
      "inline-flex h-[var(--ui-control-height-sm)] cursor-pointer select-none items-center gap-1 whitespace-nowrap rounded-base px-1.5 text-xs leading-none transition-colors focus:outline-hidden focus-visible:ring-2 focus-visible:ring-ring disabled:cursor-not-allowed disabled:opacity-disabled",
      state.selected
        ? "bg-primary/8 text-foreground font-medium active:bg-primary/16"
        : state.open
          ? "bg-surface-selected text-foreground active:bg-surface-pressed"
          : "text-foreground-secondary hover:bg-surface-hover hover:text-foreground active:bg-surface-pressed",
    ];
  }

  if (state.variant === "plain") {
    return [
      "inline-flex h-[var(--ui-control-height-sm)] cursor-pointer select-none items-center whitespace-nowrap rounded-base px-[var(--ui-control-padding-x-xs)] leading-[var(--ui-control-line-height-md)] transition-colors focus:outline-hidden focus-visible:ring-2 focus-visible:ring-ring disabled:cursor-not-allowed disabled:opacity-disabled",
      highlighted ? "text-foreground" : "text-foreground-secondary",
      "active:bg-surface-pressed",
      state.open
        ? "bg-surface-selected"
        : "hover:bg-surface-hover hover:text-foreground",
    ];
  }

  return [
    "inline-flex h-[var(--ui-control-height-sm)] cursor-pointer select-none items-center whitespace-nowrap rounded-base text-[length:var(--ui-control-font-size-md)] leading-[var(--ui-control-line-height-md)] transition-colors focus:outline-hidden focus-visible:ring-2 focus-visible:ring-ring disabled:cursor-not-allowed disabled:opacity-disabled",
    highlighted ? "text-foreground" : "text-foreground-secondary",
    state.selected ? "font-semibold" : "",
    state.variant === "outline"
      ? [
          "border border-input bg-surface px-[var(--ui-control-padding-x-md)]",
          "active:bg-surface-pressed",
          state.open
            ? "border-ring"
            : "hover:bg-surface-hover hover:text-foreground",
        ]
      : [
          "px-[var(--ui-control-padding-x-xs)] active:bg-surface-pressed",
          state.open
            ? "bg-surface-selected"
            : "hover:bg-surface-hover hover:text-foreground",
        ],
  ];
}
