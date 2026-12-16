import type { InjectionKey } from "vue";
import type {
  FilterDropdownItem,
  FilterDropdownOptionSlotProps,
  FilterDropdownValue,
} from "./types";

export interface FilterBarEntry {
  getLabel: () => string;
  isActive: () => boolean;
  isDisabled?: () => boolean;
  getSummary?: () => string | undefined;
  clear: () => void;
  getCanClear?: () => boolean;
  getOptions?: () => FilterDropdownItem[];
  getValue?: () => FilterDropdownValue | undefined;
  getShowClearOption?: () => boolean;
  getClearLabel?: () => string | undefined;
  isSearchable?: () => boolean;
  isRemoteSearch?: () => boolean;
  getSearchPlaceholder?: () => string | undefined;
  getEmptyText?: () => string | undefined;
  getLoading?: () => boolean;
  getHasMore?: () => boolean;
  getSearchDelay?: () => number;
  getDeselectable?: () => boolean;
  getOptionSlot?: () => FilterBarOptionSlot | undefined;
  getPanelWidth?: () => string | undefined;
  select?: (value: FilterDropdownValue | undefined) => void;
  search?: (keyword: string) => void;
  loadMore?: () => void;
  renderPanel?: FilterBarPanelRenderer;
}

export type FilterBarOptionSlot = (
  props: FilterDropdownOptionSlotProps
) => unknown;

export interface FilterBarPanelContext {
  close: () => void;
}

export type FilterBarPanelRenderer = (
  context: FilterBarPanelContext
) => unknown;

export interface FilterBarContext {
  register: (id: symbol, entry: FilterBarEntry) => void;
  unregister: (id: symbol) => void;
}

export const filterBarKey: InjectionKey<FilterBarContext> = Symbol("FilterBar");
