import { defineStore } from "pinia";
import { ref } from "vue";

export type UIThemeEditorMode = "create" | "clone" | "edit" | "override";

export const useUIThemeEditorStore = defineStore("ui-theme-editor", () => {
  const mounted = ref(false);
  const active = ref(false);
  const collapsed = ref(false);
  const mode = ref<UIThemeEditorMode>("create");
  const entryName = ref<string>();

  function open(options: { mode: UIThemeEditorMode; entryName?: string }) {
    mounted.value = true;
    active.value = true;
    collapsed.value = false;
    mode.value = options.mode;
    entryName.value = options.entryName;
  }

  function toggleCollapsed() {
    collapsed.value = !collapsed.value;
  }

  function close() {
    active.value = false;
  }

  return {
    mounted,
    active,
    collapsed,
    mode,
    entryName,
    open,
    toggleCollapsed,
    close,
  };
});
