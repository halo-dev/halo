import { PluginStatusPhaseEnum, type Plugin } from "@halo-dev/api-client";
import { describe, expect, it } from "vite-plus/test";
import {
  getPluginListRefetchInterval,
  getPluginStatusRefetchInterval,
} from "../use-plugin";

describe("getPluginStatusRefetchInterval", () => {
  it.each([
    [1000, true, PluginStatusPhaseEnum.Pending],
    [1000, true, PluginStatusPhaseEnum.Starting],
    [false, true, PluginStatusPhaseEnum.Started],
    [false, true, PluginStatusPhaseEnum.Failed],
    [false, false, PluginStatusPhaseEnum.Starting],
  ])(
    "returns %s when enabled is %s and phase is %s",
    (expected, enabled, phase) => {
      expect(getPluginStatusRefetchInterval(enabled, phase)).toBe(expected);
    }
  );
});

function plugin(
  phase: PluginStatusPhaseEnum,
  deletionTimestamp?: string
): Plugin {
  return {
    apiVersion: "plugin.halo.run/v1alpha1",
    kind: "Plugin",
    metadata: {
      name: `plugin-${phase}`,
      deletionTimestamp,
    },
    spec: {
      version: "1.0.0",
      displayName: phase,
      enabled: true,
    },
    status: {
      phase,
    },
  };
}

describe("getPluginListRefetchInterval", () => {
  it.each([
    [false, "a started plugin", [plugin(PluginStatusPhaseEnum.Started)]],
    [false, "a failed plugin", [plugin(PluginStatusPhaseEnum.Failed)]],
    [3000, "a starting plugin", [plugin(PluginStatusPhaseEnum.Starting)]],
    [
      1000,
      "a deleting plugin",
      [plugin(PluginStatusPhaseEnum.Started, "2024-01-01T00:00:00Z")],
    ],
  ])("returns %s for %s", (expected, _state, plugins) => {
    expect(getPluginListRefetchInterval(plugins)).toBe(expected);
  });
});
