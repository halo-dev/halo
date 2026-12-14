import { createPinia, setActivePinia } from "pinia";
import { beforeEach, describe, expect, it } from "vite-plus/test";
import { useUIThemeEditorStore } from "../ui-theme-editor";

describe("useUIThemeEditorStore", () => {
  beforeEach(() => {
    setActivePinia(createPinia());
  });

  it("opens the editor in the requested mode", () => {
    const store = useUIThemeEditorStore();

    store.open({ mode: "edit", entryName: "default" });

    expect(store.mounted).toBe(true);
    expect(store.active).toBe(true);
    expect(store.collapsed).toBe(false);
    expect(store.mode).toBe("edit");
    expect(store.entryName).toBe("default");
  });

  it("expands again when reopened", () => {
    const store = useUIThemeEditorStore();

    store.open({ mode: "create" });
    store.toggleCollapsed();
    expect(store.collapsed).toBe(true);

    store.open({ mode: "clone", entryName: "default" });

    expect(store.collapsed).toBe(false);
    expect(store.mode).toBe("clone");
  });

  it("keeps the host mounted after closing", () => {
    const store = useUIThemeEditorStore();

    store.open({ mode: "override", entryName: "default" });
    store.close();

    expect(store.active).toBe(false);
    expect(store.mounted).toBe(true);
  });
});
