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

  return [
    "inline-flex h-8 cursor-pointer select-none items-center whitespace-nowrap rounded-md text-sm transition-colors focus:outline-hidden focus-visible:ring-2 focus-visible:ring-primary disabled:cursor-not-allowed disabled:opacity-60",
    highlighted ? "text-gray-900" : "text-gray-700",
    state.selected ? "font-semibold" : "",
    state.variant === "outline"
      ? [
          "border border-input bg-surface px-3",
          state.open
            ? "border-ring"
            : "hover:border-foreground-muted hover:text-foreground",
        ]
      : [
          "px-2 active:bg-gray-200",
          state.open ? "bg-gray-100" : "hover:bg-gray-100 hover:text-gray-900",
        ],
  ];
}
