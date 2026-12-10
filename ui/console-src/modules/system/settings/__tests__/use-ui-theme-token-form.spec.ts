import type { UITheme, UIThemeOverride } from "@halo-dev/api-client";
import { describe, expect, it } from "vite-plus/test";
import { computed } from "vue";
import { mergeThemeTokenGroups } from "@/utils/ui-theme";
import { useUIThemeTokenForm } from "../composables/use-ui-theme-token-form";
import type { UIThemeEntry } from "../composables/use-ui-themes";

function entry(): UIThemeEntry {
  const theme: UITheme = {
    apiVersion: "ui.halo.run/v1alpha1",
    kind: "UITheme",
    metadata: { name: "default" },
    spec: {
      displayName: "Default",
      tokens: {
        shared: { "--ui-radius": "6px" },
        light: { "--ui-color-background": "#ffffff" },
        dark: { "--ui-color-background": "#000000" },
      },
    },
  };
  const override: UIThemeOverride = {
    apiVersion: "ui.halo.run/v1alpha1",
    kind: "UIThemeOverride",
    metadata: { name: "default" },
    spec: {
      tokens: {
        shared: { "--ui-font-sans": "Inter" },
      },
    },
  };
  return {
    theme,
    override,
    tokens: mergeThemeTokenGroups(theme.spec?.tokens, override.spec?.tokens),
  };
}

function form(isOverride = false) {
  const fallbackEntry = computed(() => entry());
  return useUIThemeTokenForm({
    isOverride: computed(() => isOverride),
    activeModes: computed(() => ["shared", "light", "dark"]),
    fallbackEntry,
  });
}

describe("useUIThemeTokenForm", () => {
  it("splits catalog and custom tokens", () => {
    const tokenForm = form();
    tokenForm.resetValueState({
      shared: { "--ui-radius": "8px", "--ui-custom": "value" },
      light: { "--ui-color-background": "#fff" },
    });

    expect(tokenForm.values.shared["--ui-radius"]).toBe("8px");
    expect(tokenForm.customRows.shared).toHaveLength(1);
    expect(tokenForm.customRows.shared[0]?.key).toBe("--ui-custom");
  });

  it("collects only active appearance tokens", () => {
    const tokenForm = form();
    tokenForm.resetValueState({
      shared: { "--ui-radius": "8px" },
      light: { "--ui-color-background": "#fff" },
      dark: { "--ui-color-background": "#000" },
    });

    const tokens = tokenForm.collectTokens();

    expect(tokens.shared["--ui-radius"]).toBe("8px");
    expect(tokens.light["--ui-color-background"]).toBe("#fff");
    expect(tokens.dark["--ui-color-background"]).toBe("#000");
  });

  it("rejects incomplete custom tokens", () => {
    const tokenForm = form();
    tokenForm.resetValueState();
    tokenForm.customRows.shared.push({
      id: 1,
      key: "--ui-custom",
      value: "",
    });

    expect(() => tokenForm.collectTokens()).toThrow();
  });

  it("tracks differences against the initial tokens", () => {
    const tokenForm = form();
    tokenForm.setBaseTokens({
      shared: { "--ui-radius": "8px" },
      light: {},
      dark: {},
    });

    tokenForm.values.shared["--ui-radius"] = "10px";

    expect(tokenForm.isChanged("shared", "--ui-radius")).toBe(true);
    tokenForm.revertToken("shared", "--ui-radius");
    expect(tokenForm.values.shared["--ui-radius"]).toBe("8px");
  });
});
