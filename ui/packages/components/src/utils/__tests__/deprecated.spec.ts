import { describe, expect, it, vi } from "vite-plus/test";
import { warnDeprecatedProp } from "../deprecated";

describe("warnDeprecatedProp", () => {
  it("should warn once for the same component usage", () => {
    const warn = vi.spyOn(console, "warn").mockImplementation(() => {});

    warnDeprecatedProp("VTest", 'the "type" prop', 'Use "color" instead.');
    warnDeprecatedProp("VTest", 'the "type" prop', 'Use "color" instead.');

    expect(warn).toHaveBeenCalledOnce();
    expect(warn).toHaveBeenCalledWith(
      '[VTest] the "type" prop is deprecated and will be removed in 2.31. Use "color" instead.'
    );

    warn.mockRestore();
  });
});
