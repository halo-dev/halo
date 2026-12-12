import { describe, expect, it } from "vite-plus/test";
import {
  cssColorToHex,
  hexToCssColor,
  resolveColorToHex,
} from "../ui-theme-color";

describe("ui-theme-color", () => {
  it("keeps the hex value when no alpha is provided", () => {
    expect(hexToCssColor("#0058fc")).toBe("#0058fc");
  });

  it("converts hex and alpha to a css rgb color", () => {
    expect(hexToCssColor("#0058fc", "50%")).toBe("rgb(0 88 252 / 50%)");
  });

  it("falls back to black for an empty color", () => {
    expect(resolveColorToHex("", {})).toBe("#000000");
  });

  it("converts opaque oklch colors to a six-digit hex value", () => {
    expect(cssColorToHex("oklch(0.7 0.1 160)")).toBe("#62b289");
  });

  it("keeps the alpha channel for translucent oklch colors", () => {
    expect(cssColorToHex("oklch(0.7 0.1 160 / 0.5)")).toBe("#62b28980");
  });

  it("returns undefined for an invalid color", () => {
    expect(cssColorToHex("not-a-color")).toBeUndefined();
  });
});
