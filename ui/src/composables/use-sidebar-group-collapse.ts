import { useLocalStorage } from "@vueuse/core";

const storageKey = "halo:sidebar-collapsed-groups";

export function useSidebarGroupCollapse() {
  const collapsedGroupIds = useLocalStorage<string[]>(storageKey, []);

  function getCollapsedGroupIds() {
    const value = collapsedGroupIds.value;
    return Array.isArray(value) ? value : [];
  }

  function isGroupCollapsed(groupId: string) {
    return getCollapsedGroupIds().includes(groupId);
  }

  function setGroupCollapsed(groupId: string, collapsed: boolean) {
    const current = getCollapsedGroupIds();
    if (current.includes(groupId) === collapsed) {
      return;
    }

    const next = new Set(current);
    if (collapsed) {
      next.add(groupId);
    } else {
      next.delete(groupId);
    }
    collapsedGroupIds.value = Array.from(next);
  }

  function toggleGroup(groupId: string) {
    setGroupCollapsed(groupId, !isGroupCollapsed(groupId));
  }

  function expandGroup(groupId: string) {
    setGroupCollapsed(groupId, false);
  }

  return {
    isGroupCollapsed,
    setGroupCollapsed,
    toggleGroup,
    expandGroup,
  };
}
