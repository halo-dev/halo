import { describe, expect, it } from "vite-plus/test";
import { isSafeToken, mergeThemeTokens } from "../ui-theme";

describe("ui theme token safety", () => {
  it("rejects non-string token values without throwing", () => {
    expect(isSafeToken("--ui-color-primary", null as unknown as string)).toBe(
      false
    );
    expect(isSafeToken("--ui-color-primary", 1 as unknown as string)).toBe(
      false
    );
  });

  it("rejects empty and unsafe token values", () => {
    expect(isSafeToken("--ui-color-primary", "   ")).toBe(false);
    expect(isSafeToken("--ui-color-primary", "red\n; display: none")).toBe(
      false
    );
    expect(
      isSafeToken(
        "--ui-color-primary",
        'image-set("https://example.com/a.png" 1x)'
      )
    ).toBe(false);
  });

  it("skips invalid values while merging tokens", () => {
    expect(
      mergeThemeTokens(
        {
          tokens: {
            shared: {
              "--ui-radius": "6px",
              "--ui-color-primary": null as unknown as string,
            },
            light: {
              "--ui-color-background": "#ffffff",
            },
          },
        },
        "light"
      )
    ).toEqual({
      "--ui-radius": "6px",
      "--ui-color-background": "#ffffff",
    });
  });
});
