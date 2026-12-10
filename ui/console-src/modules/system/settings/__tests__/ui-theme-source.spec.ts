import { describe, expect, it } from "vite-plus/test";
import {
  isValidThemeName,
  parseUIThemeOverrideSource,
  parseUIThemeSource,
  serializeUIThemeOverrideSource,
  serializeUIThemeSource,
  uniqueThemeName,
} from "../ui-theme-source";

describe("ui theme source", () => {
  it("parses a complete theme configuration", () => {
    const result = parseUIThemeSource(
      JSON.stringify({
        name: "ocean",
        displayName: "Ocean",
        appearance: "dark",
        userSelectable: false,
        tokens: {
          shared: {
            "--ui-radius": "8px",
          },
          dark: {
            "--ui-color-background": "#001122",
          },
        },
      })
    );

    expect(result.ok).toBe(true);
    if (!result.ok) {
      return;
    }
    expect(result.data.name).toBe("ocean");
    expect(result.data.displayName).toBe("Ocean");
    expect(result.data.appearance).toBe("dark");
    expect(result.data.userSelectable).toBe(false);
    expect(result.data.tokens.shared["--ui-radius"]).toBe("8px");
    expect(result.data.tokens.dark["--ui-color-background"]).toBe("#001122");
  });

  it("defaults optional fields and round-trips serialized themes", () => {
    const result = parseUIThemeSource(
      JSON.stringify({
        displayName: "Minimal",
        tokens: {
          shared: {
            "--ui-radius": "6px",
          },
        },
      })
    );

    expect(result.ok).toBe(true);
    if (!result.ok) {
      return;
    }
    expect(result.data.appearance).toBe("both");
    expect(result.data.userSelectable).toBe(true);

    const serialized = serializeUIThemeSource({
      name: "minimal",
      ...result.data,
    });
    const reparsed = parseUIThemeSource(serialized);
    expect(reparsed.ok).toBe(true);
    if (reparsed.ok) {
      expect(reparsed.data.tokens.shared).toEqual({ "--ui-radius": "6px" });
    }
  });

  it("accepts an empty name while the theme is being drafted", () => {
    const result = parseUIThemeSource(
      JSON.stringify({
        name: "",
        displayName: "Draft",
        tokens: {},
      })
    );

    expect(result.ok).toBe(true);
    if (result.ok) {
      expect(result.data.name).toBeUndefined();
    }
  });

  it("allows an empty display name only in draft mode", () => {
    const source = JSON.stringify({
      displayName: "",
      tokens: {},
    });

    expect(parseUIThemeSource(source, { draft: true }).ok).toBe(true);
    expect(parseUIThemeSource(source)).toMatchObject({
      ok: false,
      messageKey:
        "core.setting.ui_theme.editor.source.errors.display_name_invalid",
    });
  });

  it("rejects tokens for an unsupported appearance", () => {
    const result = parseUIThemeSource(
      JSON.stringify({
        displayName: "Light only",
        appearance: "light",
        tokens: {
          dark: {
            "--ui-color-background": "#000000",
          },
        },
      })
    );

    expect(result).toMatchObject({
      ok: false,
      messageKey:
        "core.setting.ui_theme.editor.source.errors.appearance_light_mismatch",
    });
  });

  it("rejects unknown fields and unsafe token values", () => {
    expect(
      parseUIThemeSource(
        JSON.stringify({
          displayName: "Theme",
          foo: "bar",
        })
      )
    ).toMatchObject({
      ok: false,
      messageKey: "core.setting.ui_theme.editor.source.errors.unknown_field",
    });

    expect(
      parseUIThemeSource(
        JSON.stringify({
          displayName: "Theme",
          tokens: {
            shared: {
              "--ui-font-sans": "url(https://example.com/font.woff2)",
            },
          },
        })
      )
    ).toMatchObject({
      ok: false,
      messageKey:
        "core.setting.ui_theme.editor.source.errors.token_value_invalid",
    });
  });

  it("parses and serializes override diffs", () => {
    const parsed = parseUIThemeOverrideSource(
      JSON.stringify({
        tokens: {
          light: {
            "--ui-color-primary": "#0058fc",
          },
        },
      })
    );
    expect(parsed.ok).toBe(true);
    if (!parsed.ok) {
      return;
    }
    expect(parsed.data.tokens.light["--ui-color-primary"]).toBe("#0058fc");

    const serialized = serializeUIThemeOverrideSource(parsed.data.tokens);
    const reparsed = parseUIThemeOverrideSource(serialized);
    expect(reparsed.ok).toBe(true);
    if (reparsed.ok) {
      expect(reparsed.data.tokens).toEqual(parsed.data.tokens);
    }
  });

  it("rejects theme-only fields in override source", () => {
    expect(
      parseUIThemeOverrideSource(
        JSON.stringify({
          displayName: "Not allowed",
          tokens: {},
        })
      )
    ).toMatchObject({
      ok: false,
      messageKey: "core.setting.ui_theme.editor.source.errors.unknown_field",
    });
  });

  it("rejects override tokens for an unsupported appearance", () => {
    expect(
      parseUIThemeOverrideSource(
        JSON.stringify({
          tokens: {
            dark: {
              "--ui-color-background": "#000000",
            },
          },
        }),
        "light"
      )
    ).toMatchObject({
      ok: false,
      messageKey:
        "core.setting.ui_theme.editor.source.errors.appearance_light_mismatch",
    });

    expect(
      parseUIThemeOverrideSource(
        JSON.stringify({
          tokens: {
            light: {
              "--ui-color-background": "#ffffff",
            },
          },
        }),
        "dark"
      )
    ).toMatchObject({
      ok: false,
      messageKey:
        "core.setting.ui_theme.editor.source.errors.appearance_dark_mismatch",
    });
  });

  it("keeps generated theme names within the identifier limit", () => {
    const name = "a".repeat(63);
    const generated = uniqueThemeName(name, [name]);

    expect(generated).toHaveLength(63);
    expect(generated.endsWith("-imported")).toBe(true);
    expect(isValidThemeName(generated)).toBe(true);

    const numbered = uniqueThemeName(name, [name, generated]);
    expect(numbered.length).toBeLessThanOrEqual(63);
    expect(numbered.endsWith("-imported-2")).toBe(true);
    expect(isValidThemeName(numbered)).toBe(true);
  });

  it("keeps copied theme names valid when truncating", () => {
    const name = `${"a".repeat(57)}.${"b".repeat(5)}`;
    const copied = uniqueThemeName(name, [name], {
      suffix: "-copy",
      force: true,
    });

    expect(copied.length).toBeLessThanOrEqual(63);
    expect(copied.endsWith("-copy")).toBe(true);
    expect(copied).not.toContain(".-copy");
    expect(isValidThemeName(copied)).toBe(true);

    expect(uniqueThemeName("ocean", [], { suffix: "-copy", force: true })).toBe(
      "ocean-copy"
    );
  });

  it("validates theme identifiers", () => {
    expect(isValidThemeName("ocean-copy")).toBe(true);
    expect(isValidThemeName("ocean.copy")).toBe(true);
    expect(isValidThemeName("Ocean")).toBe(false);
    expect(isValidThemeName("-ocean")).toBe(false);
    expect(isValidThemeName("")).toBe(false);
  });
});
