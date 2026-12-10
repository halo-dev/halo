import { describe, expect, it } from "vite-plus/test";
import { hexToCssColor, resolveColorToHex } from "../ui-theme-color";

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
});
