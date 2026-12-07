import { inject, onBeforeUnmount, onMounted } from "vue";
import { filterBarKey, type FilterBarEntry } from "./bar";

/**
 * Registers a custom filter entry into the nearest `VFilterBar`.
 *
 * The entry object is registered once on mount. Its callbacks should read
 * reactive state, so the filter bar always receives the latest label, summary
 * and active state.
 */
export function useFilterBarEntry(entry: FilterBarEntry): void {
  const bar = inject(filterBarKey, null);
  const id = Symbol("filter-bar-entry");

  onMounted(() => {
    bar?.register(id, entry);
  });

  onBeforeUnmount(() => {
    bar?.unregister(id);
  });
}
