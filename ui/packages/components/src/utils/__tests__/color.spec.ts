import { describe, expect, it } from "vite-plus/test";
import { getContrastColor, getContrastRatio } from "../color";

describe("color contrast", () => {
  it("chooses the foreground with the higher contrast", () => {
    expect(getContrastColor("#FDE68A")).toBe("#0e1731");
    expect(getContrastColor("#312E81")).toBe("#ffffff");
    expect(getContrastColor("#4ccba0")).toBe("#0e1731");
    expect(getContrastColor("#0e7a5f")).toBe("#ffffff");
  });

  it("supports short hex colors", () => {
    expect(getContrastColor("#fff")).toBe("#0e1731");
    expect(getContrastColor("#000")).toBe("#ffffff");
  });

  it("supports OKLCH colors", () => {
    expect(getContrastColor("oklch(0.7603 0.1288 167.1)")).toBe("#0e1731");
    expect(getContrastColor("oklch(0.517 0.0991 169.79)")).toBe("#ffffff");
    expect(getContrastColor("oklch(51.7% 0.0991 169.79deg)")).toBe("#ffffff");
    expect(
      getContrastRatio("oklch(0.517 0.0991 169.79)", "oklch(1 0 0)")
    ).toBeCloseTo(5.29, 1);
  });

  it("returns undefined for unsupported colors", () => {
    expect(getContrastColor("rgb(0, 0, 0)")).toBeUndefined();
    expect(getContrastColor("not-a-color")).toBeUndefined();
  });

  it("returns undefined for translucent colors", () => {
    expect(
      getContrastRatio("oklch(0.517 0.0991 169.79 / 0.5)", "#ffffff")
    ).toBeUndefined();
  });

  it("computes WCAG contrast ratios", () => {
    expect(getContrastRatio("#000000", "#ffffff")).toBeCloseTo(21, 5);
    expect(getContrastRatio("#fff", "#000")).toBeCloseTo(21, 5);
    expect(getContrastRatio("#4ccba0", "#ffffff")).toBeCloseTo(2.03, 2);
    expect(getContrastRatio("#0e7a5f", "#ffffff")).toBeCloseTo(5.29, 2);
  });

  it("returns undefined when a ratio cannot be computed", () => {
    expect(getContrastRatio("rgb(0, 0, 0)", "#ffffff")).toBeUndefined();
    expect(getContrastRatio("#000000", "not-a-color")).toBeUndefined();
  });
});
