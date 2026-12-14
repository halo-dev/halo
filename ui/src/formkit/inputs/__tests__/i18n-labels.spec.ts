import { afterEach, describe, expect, it, vi } from "vite-plus/test";

describe("FormKit list input i18n", () => {
  afterEach(() => {
    vi.restoreAllMocks();
    vi.resetModules();
  });

  it("does not translate the add button label before locale messages load", async () => {
    const warn = vi.spyOn(console, "warn").mockImplementation(() => undefined);

    await import("../list");
    await import("../repeater");

    const warnings = warn.mock.calls.flat().join("\n");
    expect(warnings).not.toContain("core.common.buttons.add");
  });
});
