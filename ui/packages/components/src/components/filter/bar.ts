import type { InjectionKey } from "vue";
import type {
  FilterDropdownItem,
  FilterDropdownOptionSlotProps,
  FilterDropdownValue,
} from "./types";

export interface FilterBarEntry {
  getLabel: () => string;
  isActive: () => boolean;
  getSummary: () => string | undefined;
  clear: () => void;
  getTrigger: () => HTMLElement | undefined;
  getOptions: () => FilterDropdownItem[];
  getValue: () => FilterDropdownValue | undefined;
  getShowClearOption: () => boolean;
  getClearLabel: () => string | undefined;
  isSearchable: () => boolean;
  isRemoteSearch: () => boolean;
  getSearchPlaceholder: () => string | undefined;
  getEmptyText: () => string | undefined;
  getLoading: () => boolean;
  getHasMore: () => boolean;
  getSearchDelay: () => number;
  getOptionSlot: () => FilterBarOptionSlot | undefined;
  select: (value: FilterDropdownValue | undefined) => void;
  search: (keyword: string) => void;
  loadMore: () => void;
}

export type FilterBarOptionSlot = (
  props: FilterDropdownOptionSlotProps
) => unknown;

export interface FilterBarContext {
  register: (id: symbol, entry: FilterBarEntry) => void;
  unregister: (id: symbol) => void;
  isOverflowed: (id: symbol) => boolean;
  requestMeasure: () => void;
  openEntry: (id: symbol) => void;
}

export const filterBarKey: InjectionKey<FilterBarContext> = Symbol("FilterBar");
