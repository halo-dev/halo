<script lang="ts" setup>
import { useActivatedTheme } from "@console/composables/use-activated-theme";
import type {
  Plugin,
  PluginV1alpha1ConsoleApiListPluginsRequest,
} from "@halo-dev/api-client";
import { consoleApiClient, paginate } from "@halo-dev/api-client";
import {
  IconClipboardLine,
  IconTerminalBoxLine,
  Toast,
  VButton,
  VCard,
  VDescription,
  VDescriptionItem,
  VLoading,
  VPageShell,
  VPageHeader,
  VTag,
} from "@halo-dev/components";
import type { Info, Startup } from "@halo-dev/ui-shared";
import { stores, utils } from "@halo-dev/ui-shared";
import { useQuery } from "@tanstack/vue-query";
import { useClipboard } from "@vueuse/core";
import axios from "axios";
import { storeToRefs } from "pinia";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import H2WarningAlert from "@/components/alerts/H2WarningAlert.vue";
import ExternalUrlItem from "./components/ExternalUrlItem.vue";

const { t } = useI18n();
const {
  data: activatedTheme,
  isInitialLoading: themeLoading,
  isError: themeError,
  refetch: refetchTheme,
} = useActivatedTheme();

const { data: info } = useQuery<Info>({
  queryKey: ["system-info"],
  queryFn: async () => {
    const { data } = await axios.get<Info>(`/actuator/info`, {
      withCredentials: true,
    });
    return data;
  },
  retry: 0,
});

const { globalInfo } = storeToRefs(stores.globalInfo());

const { data: startup } = useQuery<Startup>({
  queryKey: ["system-startup-info"],
  queryFn: async () => {
    const { data } = await axios.get<Startup>(`/actuator/startup`, {
      withCredentials: true,
    });
    return data;
  },
  retry: 0,
});

const { data: plugins, isLoading: isPluginsLoading } = useQuery<Plugin[]>({
  queryKey: ["enabled-plugins"],
  queryFn: async () => {
    return await paginate<PluginV1alpha1ConsoleApiListPluginsRequest, Plugin>(
      (params) => consoleApiClient.plugin.plugin.listPlugins(params),
      {
        size: 1000,
        enabled: true,
      }
    );
  },
  enabled: computed(() => utils.permission.has(["system:plugins:view"])),
});

// copy system information to clipboard
const { copy, isSupported } = useClipboard({ legacy: true });

interface CopyItem {
  label: string;
  value?: string;
  href?: string;
  children?: CopyItem[];
}

const handleCopy = () => {
  if (!isSupported.value) {
    Toast.warning(t("core.overview.actions.copy.toast_browser_not_supported"));
    return;
  }

  const copyItems: CopyItem[] = [
    {
      label: t("core.overview.fields.external_url"),
      value: globalInfo.value?.externalUrl || "",
    },
    {
      label: t("core.overview.fields.start_time"),
      value: utils.date.format(startup.value?.timeline.startTime) || "",
    },
    {
      label: t("core.overview.fields.version"),
      value: info.value?.build?.version || "",
    },
    {
      label: t("core.overview.fields.build_time"),
      value: utils.date.format(info.value?.build?.time) || "",
    },
    {
      label: "Git Commit",
      value: info.value?.git?.commit.id || "",
    },
    {
      label: "Java",
      value:
        [info.value?.java.runtime.name, info.value?.java.runtime.version]
          .filter(Boolean)
          .join(" / ")
          .trim() || "",
    },
    {
      label: t("core.overview.fields.database"),
      value:
        [info.value?.database.name, info.value?.database.version]
          .filter(Boolean)
          .join(" / ") || "",
    },
    {
      label: t("core.overview.fields.os"),
      value:
        [info.value?.os.name, info.value?.os.version]
          .filter(Boolean)
          .join(" / ") || "",
    },
    {
      label: t("core.overview.fields.activated_theme"),
      value: [
        activatedTheme.value?.spec.displayName,
        activatedTheme.value?.spec.version,
      ]
        .filter(Boolean)
        .join(" "),
      href:
        activatedTheme.value?.spec.repo || activatedTheme.value?.spec.homepage,
    },
    {
      label: t("core.overview.fields.enabled_plugins"),
      children: plugins.value?.map((plugin) => ({
        value: `${plugin.spec.displayName} ${plugin.spec.version}`,
        href: plugin.spec.repo || plugin.spec.homepage,
      })) as CopyItem[],
    },
  ];

  const text = copyItems
    .map((item) => {
      if (item.children?.length) {
        const childrenText = item.children
          .map(
            (child) =>
              `  - ${
                child.href ? `[${child.value}](${child.href})` : child.value
              }`
          )
          .filter(Boolean)
          .join("\n");
        return `- ${item.label}:\n${childrenText}`;
      } else {
        return `- ${item.label}: ${
          item.href ? `[${item.value}](${item.href})` : item.value || ""
        }`;
      }
    })
    .join("\n");

  copy(text);

  Toast.success(t("core.common.toast.copy_success"));
};

const handleDownloadLogfile = () => {
  axios
    .get(`/actuator/logfile`)
    .then((response) => {
      const blob = new Blob([response.data]);
      const downloadElement = document.createElement("a");
      const href = window.URL.createObjectURL(blob);
      downloadElement.href = href;
      downloadElement.download = `halo-log-${utils.date.format(new Date())}.log`;
      document.body.appendChild(downloadElement);
      downloadElement.click();
      document.body.removeChild(downloadElement);
      window.URL.revokeObjectURL(href);

      Toast.success(t("core.common.toast.download_success"));
    })
    .catch((e) => {
      Toast.error(t("core.common.toast.download_failed"));
      console.log("Failed to download log file.", e);
    });
};
</script>

<template>
  <VPageShell>
    <template #header>
      <VPageHeader :title="$t('core.overview.title')">
        <template #icon>
          <IconTerminalBoxLine />
        </template>
        <template #actions>
          <VButton size="sm" @click="handleCopy">
            <template #icon>
              <IconClipboardLine />
            </template>
            {{ $t("core.common.buttons.copy") }}
          </VButton>
        </template>
      </VPageHeader>
    </template>

    <div class="flex flex-col gap-4">
      <VCard flush>
        <div class="bg-surface">
          <div
            class="bg-surface flex items-center justify-between px-4 py-4 sm:px-6"
          >
            <div>
              <h3 class="text-foreground text-lg leading-6 font-medium">
                {{ $t("core.overview.header.titles.general") }}
              </h3>
            </div>
          </div>
          <div class="border-border border-t">
            <VDescription>
              <ExternalUrlItem />
              <VDescriptionItem
                v-if="startup?.timeline.startTime"
                :label="$t('core.overview.fields.start_time')"
                :content="utils.date.format(startup?.timeline.startTime)"
              />
              <VDescriptionItem
                v-if="activatedTheme || themeLoading || themeError"
                :label="$t('core.overview.fields.activated_theme')"
              >
                <VLoading v-if="themeLoading" />
                <VButton v-else-if="themeError" @click="refetchTheme()">{{
                  $t("core.common.buttons.retry")
                }}</VButton>
                <VTag
                  v-else-if="activatedTheme"
                  clickable
                  @click="$router.push({ name: 'ThemeDetail' })"
                >
                  <template v-if="activatedTheme.spec.logo" #leftIcon>
                    <img
                      class="rounded-xs"
                      :src="activatedTheme.spec.logo"
                      :alt="activatedTheme.spec.displayName"
                    />
                  </template>
                  {{ activatedTheme.spec.displayName }}
                </VTag>
              </VDescriptionItem>
              <VDescriptionItem
                v-permission="['system:plugins:view']"
                :label="$t('core.overview.fields.enabled_plugins')"
              >
                <VLoading v-if="isPluginsLoading" />
                <span v-else-if="!plugins?.length">
                  {{ $t("core.common.text.none") }}
                </span>
                <div v-else class="flex flex-wrap gap-1.5">
                  <VTag
                    v-for="plugin in plugins"
                    :key="plugin.metadata.name"
                    clickable
                    @click="
                      $router.push({
                        name: 'PluginDetail',
                        params: { name: plugin.metadata.name },
                      })
                    "
                  >
                    <template v-if="plugin.status?.logo" #leftIcon>
                      <img
                        class="rounded-xs"
                        :src="plugin.status?.logo"
                        :alt="plugin.spec.displayName"
                      />
                    </template>
                    {{ plugin.spec.displayName }}
                  </VTag>
                </div>
              </VDescriptionItem>
            </VDescription>
          </div>
        </div>
      </VCard>
      <VCard v-if="info" flush>
        <div class="bg-surface">
          <div
            class="bg-surface flex items-center justify-between px-4 py-4 sm:px-6"
          >
            <div>
              <h3 class="text-foreground text-lg leading-6 font-medium">
                {{ $t("core.overview.header.titles.environment") }}
              </h3>
            </div>
          </div>
          <div class="border-border border-t">
            <VDescription>
              <VDescriptionItem
                v-if="info.build"
                :label="$t('core.overview.fields.version')"
              >
                <a
                  :href="`https://github.com/halo-dev/halo/releases/tag/v${info.build.version}`"
                  class="hover:text-foreground-secondary"
                  target="_blank"
                >
                  {{ info.build.version }}
                </a>
              </VDescriptionItem>
              <VDescriptionItem
                v-if="info.build"
                :label="$t('core.overview.fields.build_time')"
                :content="utils.date.format(info.build.time)"
              />
              <VDescriptionItem v-if="info.git" label="Git Commit">
                <a
                  :href="`https://github.com/halo-dev/halo/commit/${info.git.commit.id}`"
                  class="hover:text-foreground-secondary"
                  target="_blank"
                >
                  {{ info.git.commit.id }}
                </a>
              </VDescriptionItem>
              <VDescriptionItem
                label="Java"
                :content="
                  [info.java.runtime.name, info.java.runtime.version].join(
                    ' / '
                  )
                "
              />
              <VDescriptionItem :label="$t('core.overview.fields.database')">
                <span>
                  {{ [info.database.name, info.database.version].join(" / ") }}
                </span>
                <H2WarningAlert class="mt-3 max-w-lg" />
              </VDescriptionItem>
              <VDescriptionItem :label="$t('core.overview.fields.os')">
                {{ info.os.name }} {{ info.os.version }} / {{ info.os.arch }}
              </VDescriptionItem>
              <VDescriptionItem
                :label="$t('core.overview.fields.timezone')"
                :content="globalInfo?.timeZone"
              />
              <VDescriptionItem
                :label="$t('core.overview.fields.locale')"
                :content="globalInfo?.locale"
              />
              <VDescriptionItem
                :label="$t('core.overview.fields.log')"
                vertical-center
              >
                <VButton size="sm" @click="handleDownloadLogfile()">
                  {{ $t("core.common.buttons.download") }}
                </VButton>
              </VDescriptionItem>
            </VDescription>
          </div>
        </div>
      </VCard>
    </div>
  </VPageShell>
</template>
