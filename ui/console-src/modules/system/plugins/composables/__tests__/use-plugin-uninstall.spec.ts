import {
  consoleApiClient,
  coreApiClient,
  type Plugin,
} from "@halo-dev/api-client";
import { Dialog, Toast } from "@halo-dev/components";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
import { ref } from "vue";
import { uninstallPlugin, usePluginBatchOperations } from "../use-plugin";

vi.mock("vue-i18n", () => ({
  useI18n: () => ({
    t: (key: string, params?: Record<string, number>) =>
      params ? `${key} ${JSON.stringify(params)}` : key,
  }),
}));

vi.mock("@halo-dev/components", () => ({
  Dialog: { warning: vi.fn(), info: vi.fn() },
  Toast: { success: vi.fn(), warning: vi.fn(), error: vi.fn() },
  VLoading: {},
}));

function plugin(
  name: string,
  {
    enabled = true,
    settingName,
    configMapName,
  }: {
    enabled?: boolean;
    settingName?: string;
    configMapName?: string;
  } = {}
): Plugin {
  return {
    apiVersion: "plugin.halo.run/v1alpha1",
    kind: "Plugin",
    metadata: { name },
    spec: {
      version: "1.0.0",
      displayName: name,
      enabled,
      settingName,
      configMapName,
    },
  };
}

const getPlugin = () => vi.spyOn(coreApiClient.plugin.plugin, "getPlugin");
const deletePlugin = () =>
  vi.spyOn(coreApiClient.plugin.plugin, "deletePlugin");
const changePluginRunningState = () =>
  vi.spyOn(consoleApiClient.plugin.plugin, "changePluginRunningState");
const deleteSetting = () => vi.spyOn(coreApiClient.setting, "deleteSetting");
const deleteConfigMap = () =>
  vi.spyOn(coreApiClient.configMap, "deleteConfigMap");

beforeEach(() => {
  getPlugin().mockResolvedValue({ data: plugin("plugin") } as never);
  deletePlugin().mockResolvedValue({} as never);
  changePluginRunningState().mockResolvedValue({} as never);
  deleteSetting().mockResolvedValue({} as never);
  deleteConfigMap().mockResolvedValue({} as never);
});

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  vi.clearAllMocks();
});

describe("uninstallPlugin", () => {
  it("reads the plugin, disables it if needed, then deletes the plugin and its extensions", async () => {
    const calls: string[] = [];
    const get = getPlugin();
    const disable = changePluginRunningState();
    const remove = deletePlugin();
    const removeSetting = deleteSetting();
    const removeConfigMap = deleteConfigMap();

    get.mockImplementation(async ({ name }) => {
      calls.push(`get:${name}`);
      return {
        data: plugin("alpha", {
          settingName: "alpha-setting",
          configMapName: "alpha-configmap",
        }),
      } as never;
    });
    disable.mockImplementation(async ({ name }) => {
      calls.push(`disable:${name}`);
      return {} as never;
    });
    remove.mockImplementation(async ({ name }) => {
      calls.push(`delete:${name}`);
      return {} as never;
    });
    removeSetting.mockImplementation(async ({ name }) => {
      calls.push(`setting:${name}`);
      return {} as never;
    });
    removeConfigMap.mockImplementation(async ({ name }) => {
      calls.push(`configMap:${name}`);
      return {} as never;
    });

    await uninstallPlugin("alpha", true);

    expect(calls).toEqual([
      "get:alpha",
      "disable:alpha",
      "delete:alpha",
      "setting:alpha-setting",
      "configMap:alpha-configmap",
    ]);
  });

  it("does not disable an already disabled plugin", async () => {
    const get = getPlugin();
    const disable = changePluginRunningState();
    const remove = deletePlugin();
    get.mockResolvedValue({
      data: plugin("alpha", { enabled: false }),
    } as never);

    await uninstallPlugin("alpha", false);

    expect(disable).not.toHaveBeenCalled();
    expect(remove).toHaveBeenCalledWith({ name: "alpha" });
  });
});

describe("usePluginBatchOperations uninstall", () => {
  it("continues after a failed plugin and reports a partial failure", async () => {
    const reload = vi.fn();
    vi.stubGlobal("window", { location: { reload } });
    const names = ref(["broken", "healthy"]);
    const get = getPlugin();
    const remove = deletePlugin();
    const removeSetting = deleteSetting();
    const removeConfigMap = deleteConfigMap();

    get.mockImplementation(async ({ name }) => {
      if (name === "broken") {
        throw new Error("failed to get plugin");
      }
      return {
        data: plugin("healthy", {
          settingName: "healthy-setting",
          configMapName: "healthy-configmap",
        }),
      } as never;
    });
    vi.spyOn(console, "error").mockImplementation(() => {});

    const { handleUninstallInBatch } = usePluginBatchOperations(names);
    handleUninstallInBatch(true);
    await vi.mocked(Dialog.warning).mock.calls[0][0].onConfirm?.();

    expect(remove).toHaveBeenCalledTimes(1);
    expect(remove).toHaveBeenCalledWith({ name: "healthy" });
    expect(removeSetting).toHaveBeenCalledWith(
      { name: "healthy-setting" },
      { mute: true }
    );
    expect(removeConfigMap).toHaveBeenCalledWith(
      { name: "healthy-configmap" },
      { mute: true }
    );
    expect(Toast.warning).toHaveBeenCalledWith(
      'core.plugin.operations.uninstall_in_batch.toast_partial_failure {"success":1,"failed":1}'
    );
    expect(names.value).toEqual([]);
    expect(reload).toHaveBeenCalledTimes(1);
  });
});
