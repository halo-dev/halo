import { useLocalStorage } from "@vueuse/core";

const storageKey = "halo:sidebar-collapsed";

export function useSidebarCollapse() {
  const isCollapsed = useLocalStorage(storageKey, false);

  function toggleSidebar() {
    isCollapsed.value = !isCollapsed.value;
  }

  return {
    isCollapsed,
    toggleSidebar,
  };
}
