import { useLocalStorage } from "@vueuse/core";

const storageKeys = {
  console: "halo:console:sidebar-collapsed",
  uc: "halo:uc:sidebar-collapsed",
} as const;

export function useSidebarCollapse(platform: "console" | "uc") {
  const isCollapsed = useLocalStorage(storageKeys[platform], false);

  function toggleSidebar() {
    isCollapsed.value = !isCollapsed.value;
  }

  return {
    isCollapsed,
    toggleSidebar,
  };
}
