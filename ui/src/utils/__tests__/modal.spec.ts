import { afterEach, describe, expect, it, vi } from "vite-plus/test";
import { h, nextTick } from "vue";
import { createHTMLContentModal } from "../modal";

afterEach(() => {
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
});

describe("createHTMLContentModal", () => {
  it("does not add body padding when the page reserves a scrollbar gutter", async () => {
    const getComputedStyle = window.getComputedStyle.bind(window);

    vi.spyOn(window, "getComputedStyle").mockImplementation((element) => {
      if (element === document.documentElement) {
        return { scrollbarGutter: "stable" } as CSSStyleDeclaration;
      }

      return getComputedStyle(element);
    });
    vi.stubGlobal("innerWidth", 1280);
    Object.defineProperty(document.documentElement, "clientWidth", {
      configurable: true,
      value: 1270,
    });

    const modal = createHTMLContentModal({
      content: h("div", "Content"),
    });

    try {
      await nextTick();
      await nextTick();

      expect(document.body.style.paddingRight).toBe("");
    } finally {
      modal.close();
      delete (document.documentElement as { clientWidth?: number }).clientWidth;
    }
  });
});
