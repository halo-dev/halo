// @vitest-environment jsdom

import { enableAutoUnmount, mount } from "@vue/test-utils";
import { afterEach, describe, expect, it, vi } from "vite-plus/test";
import { markRaw, nextTick } from "vue";
import {
  registerHaloKeyboardShortcuts,
  requestHaloKeyboardShortcutHelp,
} from "@/keyboard-shortcuts";
import type { VueEditor } from "@/tiptap";
import KeyboardShortcutHelp from "../keyboard-shortcuts/KeyboardShortcutHelp.vue";

enableAutoUnmount(afterEach);

function createEditor() {
  return {
    commands: {
      focus: vi.fn(),
    },
  } as unknown as VueEditor;
}

async function settle() {
  await nextTick();
  await nextTick();
  await new Promise((resolve) => setTimeout(resolve, 0));
  await nextTick();
}

function getPanel() {
  return document.body.querySelector<HTMLElement>(".shortcut-panel");
}

describe("KeyboardShortcutHelp", () => {
  it("opens as a drawer and filters registered shortcuts", async () => {
    const editor = markRaw(createEditor());

    registerHaloKeyboardShortcuts(editor, "test", [
      {
        id: "bold",
        keys: ["Mod-b"],
        label: "Bold",
        category: "formatting",
      },
      {
        id: "undo",
        keys: ["Mod-z"],
        label: "Undo",
        category: "general",
      },
    ]);

    mount(KeyboardShortcutHelp, {
      attachTo: document.body,
      props: { editor },
    });

    await settle();
    expect(getPanel()).toBeNull();

    requestHaloKeyboardShortcutHelp(editor);
    await settle();

    const panel = getPanel();

    expect(panel?.getAttribute("role")).toBe("dialog");
    expect(panel?.textContent).toContain("Bold");
    expect(panel?.textContent).toContain("Undo");
    expect(document.body.querySelector(".drawer-overlay")).toBeNull();

    const searchInput = panel?.querySelector<HTMLInputElement>(
      "input[role='searchbox']"
    );

    expect(searchInput).not.toBeNull();
    searchInput!.value = "bold";
    searchInput!.dispatchEvent(new Event("input", { bubbles: true }));
    await nextTick();

    expect(panel?.textContent).toContain("Bold");
    expect(panel?.textContent).not.toContain("Undo");
  });

  it("closes on Escape", async () => {
    const editor = markRaw(createEditor());

    mount(KeyboardShortcutHelp, {
      attachTo: document.body,
      props: { editor },
    });

    requestHaloKeyboardShortcutHelp(editor);
    await settle();

    expect(getPanel()).not.toBeNull();

    window.dispatchEvent(
      new KeyboardEvent("keydown", {
        key: "Escape",
        bubbles: true,
        cancelable: true,
      })
    );

    await vi.waitFor(() => {
      expect(getPanel()).toBeNull();
    });
  });
});
