import {
  PluginStatusPhaseEnum,
  consoleApiClient,
  coreApiClient,
  type Plugin,
  type SettingForm,
} from "@halo-dev/api-client";
import { Dialog, Toast, VLoading } from "@halo-dev/components";
import { utils, type PluginTab } from "@halo-dev/ui-shared";
import { useMutation, useQuery, useQueryClient } from "@tanstack/vue-query";
import { useRouteQuery } from "@vueuse/router";
import type { Ref } from "vue";
import { computed, defineAsyncComponent, ref, shallowRef } from "vue";
import { useI18n } from "vue-i18n";
import { usePluginModuleStore } from "@/stores/plugin";

export function isPluginStarting(
  enabled: boolean | undefined,
  phase: PluginStatusPhaseEnum | undefined
) {
  return Boolean(
    enabled &&
    phase !== PluginStatusPhaseEnum.Started &&
    phase !== PluginStatusPhaseEnum.Failed
  );
}

export function getPluginStatusRefetchInterval(
  enabled: boolean | undefined,
  phase: PluginStatusPhaseEnum | undefined
) {
  return isPluginStarting(enabled, phase) ? 1000 : false;
}

export function getPluginListRefetchInterval(plugins?: Plugin[]) {
  if (plugins?.some((plugin) => plugin.metadata.deletionTimestamp)) {
    return 1000;
  }

  if (
    plugins?.some((plugin) =>
      isPluginStarting(plugin.spec.enabled, plugin.status?.phase)
    )
  ) {
    return 3000;
  }

  return false;
}

export async function uninstallPlugin(name: string, deleteExtensions: boolean) {
  const { data: plugin } = await coreApiClient.plugin.plugin.getPlugin({
    name,
  });

  if (plugin.spec.enabled) {
    await consoleApiClient.plugin.plugin.changePluginRunningState({
      name,
      pluginRunningStateRequest: {
        enable: false,
      },
    });
  }

  await coreApiClient.plugin.plugin.deletePlugin({
    name,
  });

  if (!deleteExtensions) {
    return;
  }

  const { settingName, configMapName } = plugin.spec;

  if (settingName) {
    await coreApiClient.setting.deleteSetting(
      {
        name: settingName,
      },
      {
        mute: true,
      }
    );
  }

  if (configMapName) {
    await coreApiClient.configMap.deleteConfigMap(
      {
        name: configMapName,
      },
      {
        mute: true,
      }
    );
  }
}

export function usePluginLifeCycle(plugin?: Ref<Plugin | undefined>) {
  const { t } = useI18n();
  const queryClient = useQueryClient();

  const isStarted = computed(() => {
    return (
      plugin?.value?.status?.phase === PluginStatusPhaseEnum.Started &&
      plugin.value?.spec.enabled
    );
  });

  const getStatusDotState = () => {
    const { phase } = plugin?.value?.status || {};
    const { enabled } = plugin?.value?.spec || {};

    if (enabled && phase === PluginStatusPhaseEnum.Failed) {
      return "error";
    }

    if (phase === PluginStatusPhaseEnum.Disabling) {
      return "warning";
    }

    return "default";
  };

  const getStatusMessage = () => {
    if (!plugin?.value) return;

    const { phase } = plugin.value.status || {};

    if (
      phase === PluginStatusPhaseEnum.Failed ||
      phase === PluginStatusPhaseEnum.Disabling
    ) {
      const lastCondition = plugin.value.status?.conditions?.[0];

      return (
        [lastCondition?.reason, lastCondition?.message]
          .filter(Boolean)
          .join(": ") || "Unknown"
      );
    }

    // Starting up
    if (
      phase !== (PluginStatusPhaseEnum.Started || PluginStatusPhaseEnum.Failed)
    ) {
      return t("core.common.status.starting_up");
    }
  };

  const { isLoading: changingStatus, mutate: changeStatus } = useMutation({
    mutationKey: ["change-plugin-status"],
    mutationFn: async () => {
      if (!plugin?.value) return;

      const { enabled } = plugin.value.spec;

      return await consoleApiClient.plugin.plugin.changePluginRunningState({
        name: plugin.value.metadata.name,
        pluginRunningStateRequest: {
          enable: !enabled,
        },
      });
    },
    retry: 3,
    retryDelay: 1000,
    onSuccess() {
      window.location.reload();
    },
  });

  function reload() {
    Dialog.warning({
      title: t("core.plugin.operations.reload.title"),
      description: t("core.plugin.operations.reload.description"),
      confirmType: "danger",
      confirmText: t("core.common.buttons.confirm"),
      cancelText: t("core.common.buttons.cancel"),
      onConfirm: async () => {
        if (!plugin?.value) {
          return;
        }

        await consoleApiClient.plugin.plugin.reloadPlugin({
          name: plugin.value.metadata.name,
        });

        Toast.success(t("core.plugin.operations.reload.toast_success"));

        await queryClient.invalidateQueries({
          queryKey: ["plugins"],
        });
        await queryClient.invalidateQueries({
          queryKey: ["plugin", plugin.value.metadata.name],
        });
      },
    });
  }

  function resetPluginConfig() {
    Dialog.warning({
      title: t("core.plugin.operations.reset.title"),
      description: t("core.plugin.operations.reset.description"),
      confirmType: "danger",
      confirmText: t("core.common.buttons.confirm"),
      cancelText: t("core.common.buttons.cancel"),
      onConfirm: async () => {
        if (!plugin?.value) {
          return;
        }

        await consoleApiClient.plugin.plugin.resetPluginConfig({
          name: plugin.value.metadata.name,
        });

        await queryClient.invalidateQueries({
          queryKey: ["core:plugin:configMap:data"],
        });

        Toast.success(t("core.plugin.operations.reset.toast_success"));
      },
    });
  }

  const uninstall = ({
    deleteExtensions,
    onSuccess,
  }: { deleteExtensions?: boolean; onSuccess?: () => void } = {}) => {
    if (!plugin?.value) return;

    const { enabled } = plugin.value.spec;

    Dialog.warning({
      title: `${
        deleteExtensions
          ? t("core.plugin.operations.uninstall_and_delete_config.title")
          : t("core.plugin.operations.uninstall.title")
      }`,
      description: `${
        enabled
          ? t("core.plugin.operations.uninstall_when_enabled.description")
          : t("core.common.dialog.descriptions.cannot_be_recovered")
      }`,
      confirmType: "danger",
      confirmText: `${
        enabled
          ? t("core.plugin.operations.uninstall_when_enabled.confirm_text")
          : t("core.common.buttons.uninstall")
      }`,
      cancelText: t("core.common.buttons.cancel"),
      onConfirm: async () => {
        if (!plugin.value) return;

        await uninstallPlugin(plugin.value.metadata.name, !!deleteExtensions);

        Toast.success(t("core.common.toast.uninstall_success"));

        onSuccess?.();
      },
    });
  };

  return {
    isStarted,
    getStatusDotState,
    getStatusMessage,
    changeStatus,
    changingStatus,
    reload,
    uninstall,
    resetPluginConfig,
  };
}

export function usePluginBatchOperations(names: Ref<string[]>) {
  const { t } = useI18n();

  function handleUninstallInBatch(deleteExtensions: boolean) {
    Dialog.warning({
      title: `${
        deleteExtensions
          ? t(
              "core.plugin.operations.uninstall_and_delete_config_in_batch.title"
            )
          : t("core.plugin.operations.uninstall_in_batch.title")
      }`,
      description: t("core.common.dialog.descriptions.cannot_be_recovered"),
      confirmType: "danger",
      confirmText: t("core.common.buttons.uninstall"),
      cancelText: t("core.common.buttons.cancel"),
      onConfirm: async () => {
        const namesToUninstall = [...names.value];
        const failedNames: string[] = [];

        for (const name of namesToUninstall) {
          try {
            await uninstallPlugin(name, deleteExtensions);
          } catch (e) {
            failedNames.push(name);
            console.error(`Failed to uninstall plugin ${name}`, e);
          }
        }

        const successCount = namesToUninstall.length - failedNames.length;
        const failedCount = failedNames.length;

        if (failedCount === 0) {
          Toast.success(
            t("core.plugin.operations.uninstall_in_batch.toast_success", {
              total: successCount,
            })
          );
        } else if (successCount === 0) {
          Toast.error(
            t("core.plugin.operations.uninstall_in_batch.toast_failure", {
              total: failedCount,
            })
          );
        } else {
          Toast.warning(
            t(
              "core.plugin.operations.uninstall_in_batch.toast_partial_failure",
              {
                success: successCount,
                failed: failedCount,
              }
            )
          );
        }

        names.value.length = 0;
        window.location.reload();
      },
    });
  }

  function handleChangeStatusInBatch(enabled: boolean) {
    Dialog.info({
      title: enabled
        ? t("core.plugin.operations.change_status_in_batch.activate_title")
        : t("core.plugin.operations.change_status_in_batch.inactivate_title"),
      confirmText: t("core.common.buttons.confirm"),
      cancelText: t("core.common.buttons.cancel"),
      onConfirm: async () => {
        try {
          for (let i = 0; i < names.value.length; i++) {
            await consoleApiClient.plugin.plugin.changePluginRunningState({
              name: names.value[i],
              pluginRunningStateRequest: {
                enable: enabled,
              },
            });
          }

          window.location.reload();
        } catch (e) {
          console.error("Failed to change plugin status in batch", e);
        }
      },
    });
  }

  return { handleUninstallInBatch, handleChangeStatusInBatch };
}

export function usePluginDetailTabs(
  pluginName: Ref<string | undefined>,
  recordsActiveTab: boolean
) {
  const { t } = useI18n();

  const initialTabs = [
    {
      id: "detail",
      label: t("core.plugin.tabs.detail"),
      component: defineAsyncComponent({
        loader: () => import("../components/tabs/Detail.vue"),
        loadingComponent: VLoading,
      }),
    },
  ];

  const tabs = shallowRef<PluginTab[]>(initialTabs);
  const activeTab = recordsActiveTab
    ? useRouteQuery<string>("tab", tabs.value[0].id)
    : ref(tabs.value[0].id);

  const { data: plugin } = useQuery({
    queryKey: ["plugin", pluginName],
    queryFn: async () => {
      const { data } = await coreApiClient.plugin.plugin.getPlugin({
        name: pluginName.value as string,
      });
      return data;
    },
    async onSuccess(data) {
      if (
        !data.spec.settingName ||
        !utils.permission.has(["system:plugins:manage"])
      ) {
        tabs.value = [...initialTabs, ...(await getTabsFromExtensions())];
      }
    },
    refetchInterval: (data) =>
      getPluginStatusRefetchInterval(data?.spec.enabled, data?.status?.phase),
  });

  const { data: setting } = useQuery({
    queryKey: ["plugin-setting", plugin],
    queryFn: async () => {
      const { data } = await consoleApiClient.plugin.plugin.fetchPluginSetting({
        name: plugin.value?.metadata.name as string,
      });
      return data;
    },
    enabled: computed(() => {
      return (
        !!plugin.value &&
        !!plugin.value.spec.settingName &&
        utils.permission.has(["system:plugins:manage"])
      );
    }),
    async onSuccess(data) {
      if (data) {
        const { forms } = data.spec;
        tabs.value = [
          ...initialTabs,
          ...(await getTabsFromExtensions()),
          ...forms.map((item: SettingForm) => {
            return {
              id: item.group,
              label: item.label || "",
              component: defineAsyncComponent({
                loader: () => import("../components/tabs/Setting.vue"),
                loadingComponent: VLoading,
              }),
            };
          }),
        ] as PluginTab[];
      }
    },
  });

  async function getTabsFromExtensions() {
    const { pluginModuleMap } = usePluginModuleStore();

    const currentPluginModule = pluginModuleMap[pluginName.value as string];

    if (!currentPluginModule) {
      return [];
    }

    const callbackFunction =
      currentPluginModule?.extensionPoints?.["plugin:self:tabs:create"];

    if (typeof callbackFunction !== "function") {
      return [];
    }

    const pluginTabs = await callbackFunction();

    return pluginTabs.filter((tab) => {
      return utils.permission.has(tab.permissions || []);
    });
  }

  return {
    plugin,
    setting,
    tabs,
    activeTab,
  };
}
