import { beforeEach, describe, expect, it } from "vite-plus/test";
import { nextTick } from "vue";
import { useSidebarGroupCollapse } from "../use-sidebar-group-collapse";

const storageKey = "halo:sidebar-collapsed-groups";

describe("useSidebarGroupCollapse", () => {
  beforeEach(() => {
    localStorage.clear();
  });

  it("toggles group collapse state and persists it", async () => {
    const { isGroupCollapsed, toggleGroup } = useSidebarGroupCollapse();

    expect(isGroupCollapsed("content")).toBe(false);

    toggleGroup("content");
    await nextTick();
    expect(isGroupCollapsed("content")).toBe(true);
    expect(JSON.parse(localStorage.getItem(storageKey) ?? "[]")).toEqual([
      "content",
    ]);

    toggleGroup("content");
    await nextTick();
    expect(isGroupCollapsed("content")).toBe(false);
    expect(JSON.parse(localStorage.getItem(storageKey) ?? "[]")).toEqual([]);
  });

  it("expands a collapsed group", () => {
    const { isGroupCollapsed, setGroupCollapsed, expandGroup } =
      useSidebarGroupCollapse();

    setGroupCollapsed("system", true);
    expect(isGroupCollapsed("system")).toBe(true);

    expandGroup("system");
    expect(isGroupCollapsed("system")).toBe(false);
  });

  it("ignores invalid stored values", () => {
    localStorage.setItem(storageKey, JSON.stringify({ content: true }));

    const { isGroupCollapsed } = useSidebarGroupCollapse();

    expect(isGroupCollapsed("content")).toBe(false);
  });
});
