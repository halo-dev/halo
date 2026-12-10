import { describe, expect, it } from "vite-plus/test";
import { formatBadgeCount } from "../count";

describe("formatBadgeCount", () => {
  it("keeps counts below ten thousand exact", () => {
    expect(formatBadgeCount(0, "en")).toEqual({ display: "0" });
    expect(formatBadgeCount(999, "en")).toEqual({ display: "999" });
    expect(formatBadgeCount(1_234, "en")).toEqual({ display: "1,234" });
    expect(formatBadgeCount(9_999, "en")).toEqual({ display: "9,999" });
  });

  it("uses compact notation from ten thousand and keeps the exact value", () => {
    expect(formatBadgeCount(10_000, "en")).toEqual({
      display: "10K",
      label: "10,000",
    });
    expect(formatBadgeCount(12_345, "en")).toEqual({
      display: "12.3K",
      label: "12,345",
    });
    expect(formatBadgeCount(12_345, "zh-CN")).toEqual({
      display: "1.2万",
      label: "12,345",
    });
  });

  it("passes through text badges", () => {
    expect(formatBadgeCount("New", "en")).toEqual({ display: "New" });
  });

  it("ignores empty, missing, and non-finite values", () => {
    expect(formatBadgeCount(undefined, "en")).toBeUndefined();
    expect(formatBadgeCount(null, "en")).toBeUndefined();
    expect(formatBadgeCount("", "en")).toBeUndefined();
    expect(formatBadgeCount(Number.NaN, "en")).toBeUndefined();
  });
});
