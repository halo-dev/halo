import { afterEach, describe, expect, it, vi } from "vite-plus/test";
import {
  CLASSIC_SCROLLBAR_CLASS,
  hasOverlayScrollbars,
  hasStableScrollbarGutter,
  setupScrollbarStyles,
} from "../scrollbar";

const createElement = document.createElement.bind(document);

function mockScrollbarWidth(width: number) {
  vi.spyOn(document, "createElement").mockImplementation((tagName: string) => {
    const element = createElement(tagName);
    Object.defineProperty(element, "offsetWidth", {
      configurable: true,
      value: 100 + width,
    });
    Object.defineProperty(element, "clientWidth", {
      configurable: true,
      value: 100,
    });
    return element;
  });
}

afterEach(() => {
  vi.restoreAllMocks();
  document.documentElement.classList.remove(CLASSIC_SCROLLBAR_CLASS);
});

describe("hasOverlayScrollbars", () => {
  it("detects overlay scrollbars when they consume no layout space", () => {
    mockScrollbarWidth(0);
    expect(hasOverlayScrollbars()).toBe(true);
  });

  it("detects classic scrollbars when they reserve layout space", () => {
    mockScrollbarWidth(15);
    expect(hasOverlayScrollbars()).toBe(false);
  });
});

describe("setupScrollbarStyles", () => {
  it("marks platforms with classic scrollbars", () => {
    mockScrollbarWidth(15);
    setupScrollbarStyles();
    expect(
      document.documentElement.classList.contains(CLASSIC_SCROLLBAR_CLASS)
    ).toBe(true);
  });

  it("leaves platforms with overlay scrollbars untouched", () => {
    mockScrollbarWidth(0);
    setupScrollbarStyles();
    expect(
      document.documentElement.classList.contains(CLASSIC_SCROLLBAR_CLASS)
    ).toBe(false);
  });
});

describe("hasStableScrollbarGutter", () => {
  it("detects a stable scrollbar gutter", () => {
    vi.spyOn(window, "getComputedStyle").mockReturnValue({
      scrollbarGutter: "stable",
    } as CSSStyleDeclaration);

    expect(hasStableScrollbarGutter()).toBe(true);
  });

  it("detects a stable both-edges scrollbar gutter", () => {
    vi.spyOn(window, "getComputedStyle").mockReturnValue({
      scrollbarGutter: "stable both-edges",
    } as CSSStyleDeclaration);

    expect(hasStableScrollbarGutter()).toBe(true);
  });

  it("returns false when no gutter is reserved", () => {
    vi.spyOn(window, "getComputedStyle").mockReturnValue({
      scrollbarGutter: "auto",
    } as CSSStyleDeclaration);

    expect(hasStableScrollbarGutter()).toBe(false);
  });
});
