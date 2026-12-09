import { describe, expect, it } from "vite-plus/test";
import {
  isValidThemeName,
  parseUIThemeOverrideYaml,
  parseUIThemeYaml,
  serializeUIThemeOverrideYaml,
  serializeUIThemeYaml,
} from "../ui-theme-yaml";

describe("ui theme YAML", () => {
  it("parses a complete theme configuration", () => {
    const result = parseUIThemeYaml(`
name: ocean
displayName: Ocean
appearance: dark
userSelectable: false
tokens:
  shared:
    --ui-radius: 8px
  dark:
    --ui-color-background: "#001122"
`);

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
    const result = parseUIThemeYaml(`
displayName: Minimal
tokens:
  shared:
    --ui-radius: 6px
`);

    expect(result.ok).toBe(true);
    if (!result.ok) {
      return;
    }
    expect(result.data.appearance).toBe("both");
    expect(result.data.userSelectable).toBe(true);

    const serialized = serializeUIThemeYaml({
      name: "minimal",
      ...result.data,
    });
    const reparsed = parseUIThemeYaml(serialized);
    expect(reparsed.ok).toBe(true);
    if (reparsed.ok) {
      expect(reparsed.data.tokens.shared).toEqual({ "--ui-radius": "6px" });
    }
  });

  it("accepts an empty name while the theme is being drafted", () => {
    const result = parseUIThemeYaml(`
name: ""
displayName: Draft
tokens: {}
`);

    expect(result.ok).toBe(true);
    if (result.ok) {
      expect(result.data.name).toBeUndefined();
    }
  });

  it("rejects tokens for an unsupported appearance", () => {
    const result = parseUIThemeYaml(`
displayName: Light only
appearance: light
tokens:
  dark:
    --ui-color-background: "#000000"
`);

    expect(result).toMatchObject({
      ok: false,
      messageKey:
        "core.setting.ui_theme.editor.yaml.errors.appearance_light_mismatch",
    });
  });

  it("rejects unknown fields and unsafe token values", () => {
    expect(
      parseUIThemeYaml(`
displayName: Theme
foo: bar
`)
    ).toMatchObject({
      ok: false,
      messageKey: "core.setting.ui_theme.editor.yaml.errors.unknown_field",
    });

    expect(
      parseUIThemeYaml(`
displayName: Theme
tokens:
  shared:
    --ui-font-sans: "url(https://example.com/font.woff2)"
`)
    ).toMatchObject({
      ok: false,
      messageKey:
        "core.setting.ui_theme.editor.yaml.errors.token_value_invalid",
    });
  });

  it("parses and serializes override diffs", () => {
    const parsed = parseUIThemeOverrideYaml(`
tokens:
  light:
    --ui-color-primary: "#0058fc"
`);
    expect(parsed.ok).toBe(true);
    if (!parsed.ok) {
      return;
    }
    expect(parsed.data.tokens.light["--ui-color-primary"]).toBe("#0058fc");

    const serialized = serializeUIThemeOverrideYaml(parsed.data.tokens);
    const reparsed = parseUIThemeOverrideYaml(serialized);
    expect(reparsed.ok).toBe(true);
    if (reparsed.ok) {
      expect(reparsed.data.tokens).toEqual(parsed.data.tokens);
    }
  });

  it("rejects theme-only fields in override YAML", () => {
    expect(
      parseUIThemeOverrideYaml(`
displayName: Not allowed
tokens: {}
`)
    ).toMatchObject({
      ok: false,
      messageKey: "core.setting.ui_theme.editor.yaml.errors.unknown_field",
    });
  });

  it("validates theme identifiers", () => {
    expect(isValidThemeName("ocean-copy")).toBe(true);
    expect(isValidThemeName("ocean.copy")).toBe(true);
    expect(isValidThemeName("Ocean")).toBe(false);
    expect(isValidThemeName("-ocean")).toBe(false);
    expect(isValidThemeName("")).toBe(false);
  });
});
