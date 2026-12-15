<script lang="ts" setup>
import { useActivatedTheme } from "@console/composables/use-activated-theme";
import type { FormKitSchemaCondition, FormKitSchemaNode } from "@formkit/core";
import type {
  Setting,
  SettingForm,
  Theme,
  ThemeV1alpha1ConsoleApiListThemesRequest,
} from "@halo-dev/api-client";
import { consoleApiClient, paginate } from "@halo-dev/api-client";
import {
  IconComputer,
  IconLink,
  IconPalette,
  IconPhone,
  IconRefreshLine,
  IconSettings,
  IconTablet,
  Toast,
  VButton,
  VEntityContainer,
  VEmpty,
  VLoading,
  VModal,
  VScrollArea,
  VSegmentedControl,
  VTabbar,
  type SegmentedControlOption,
} from "@halo-dev/components";
import { useQuery, useQueryClient } from "@tanstack/vue-query";
import { cloneDeep } from "es-toolkit";
import { set } from "es-toolkit/compat";
import { computed, markRaw, watch, ref, toRaw } from "vue";
import { useI18n } from "vue-i18n";
import StickyBlock from "@/components/sticky-block/StickyBlock.vue";
import ThemePreviewListItem from "./ThemePreviewListItem.vue";

const props = withDefaults(
  defineProps<{
    title?: string;
    theme?: Theme;
  }>(),
  {
    title: undefined,
    theme: undefined,
  }
);

const emit = defineEmits<{
  (event: "close"): void;
}>();

const queryClient = useQueryClient();
const { t } = useI18n();

interface SettingTab {
  id: string;
  label: string;
}

const selectedTheme = ref<Theme | undefined>(props.theme);

const {
  data: activatedTheme,
  isInitialLoading: activeThemeLoading,
  isError: activeThemeError,
  refetch: refetchActiveTheme,
} = useActivatedTheme(() => !props.theme && !selectedTheme.value);

const previewFrame = ref<HTMLIFrameElement | null>(null);
const themesVisible = ref(false);
const switching = ref(false);

const { data: themes } = useQuery<Theme[]>({
  queryKey: ["themes"],
  queryFn: async () => {
    return await paginate<ThemeV1alpha1ConsoleApiListThemesRequest, Theme>(
      (params) => consoleApiClient.theme.theme.listThemes(params),
      {
        size: 1000,
      }
    );
  },
});

watch(
  activatedTheme,
  (theme) => {
    if (!selectedTheme.value && theme) selectedTheme.value = toRaw(theme);
  },
  { immediate: true }
);

const handleOpenThemes = () => {
  settingsVisible.value = false;
  themesVisible.value = !themesVisible.value;
};

const handleSelect = (theme: Theme) => {
  selectedTheme.value = theme;
};

const previewUrl = computed(() => {
  if (!selectedTheme.value) {
    return undefined;
  }
  return `/?preview-theme=${selectedTheme.value.metadata.name}`;
});

const modalTitle = computed(() => {
  if (props.title) {
    return props.title;
  }
  return t("core.theme.preview_model.title", {
    display_name: selectedTheme.value?.spec.displayName,
  });
});

// theme settings
const saving = ref(false);
const settingTabs = ref<SettingTab[]>([] as SettingTab[]);
const activeSettingTab = ref("");
const settingFormId = computed(
  () => `theme-preview-setting-form-${activeSettingTab.value}`
);
const settingsVisible = ref(false);

const { data: setting } = useQuery<Setting>({
  queryKey: [
    "theme-setting",
    computed(() => selectedTheme.value?.metadata.name),
    computed(() => selectedTheme.value?.spec.settingName),
  ],
  queryFn: async () => {
    const { data } = await consoleApiClient.theme.theme.fetchThemeSetting({
      name: selectedTheme?.value?.metadata.name as string,
    });

    return data;
  },
  onSuccess(data) {
    if (data) {
      const { forms } = data.spec;
      settingTabs.value = forms.map((item: SettingForm) => {
        return {
          id: item.group,
          label: item.label || "",
        };
      });
    }

    activeSettingTab.value = settingTabs.value[0].id;
  },
  enabled: computed(() => !!selectedTheme.value?.spec.settingName),
});

const { data: configMapData } = useQuery({
  queryKey: [
    "core:theme:configMap:data",
    computed(() => selectedTheme?.value?.metadata.name),
    computed(() => selectedTheme?.value?.spec.configMapName),
  ],
  queryFn: async () => {
    const { data } = await consoleApiClient.theme.theme.fetchThemeJsonConfig({
      name: selectedTheme?.value?.metadata.name as string,
    });
    return data || {};
  },
  enabled: computed(
    () => !!setting.value && !!selectedTheme.value?.spec.configMapName
  ),
});

const currentConfigMapGroupData = computed(() => {
  return configMapData.value?.[activeSettingTab.value];
});

const formSchema = computed(() => {
  if (!setting.value) {
    return;
  }
  const { forms } = setting.value.spec;
  return forms.find((item) => item.group === activeSettingTab.value)
    ?.formSchema as (FormKitSchemaCondition | FormKitSchemaNode)[];
});

const handleRefresh = () => {
  previewFrame.value?.contentWindow?.location.reload();
};

const handleSaveConfigMap = async (data: object) => {
  saving.value = true;

  if (!selectedTheme?.value) {
    saving.value = false;
    return;
  }

  await consoleApiClient.theme.theme.updateThemeJsonConfig({
    name: selectedTheme?.value?.metadata.name,
    body: set(
      cloneDeep(configMapData.value) || {},
      activeSettingTab.value,
      data
    ),
  });

  Toast.success(t("core.common.toast.save_success"));

  queryClient.invalidateQueries({ queryKey: ["core:theme:configMap:data"] });

  saving.value = false;

  handleRefresh();
};

const handleOpenSettings = (theme?: Theme) => {
  if (theme) {
    selectedTheme.value = theme;
  }
  themesVisible.value = false;
  settingsVisible.value = !settingsVisible.value;
};

// mock devices
const mockDevices = computed<SegmentedControlOption<string>[]>(() => [
  {
    value: "desktop",
    icon: markRaw(IconComputer),
    ariaLabel: t("core.common.devices.desktop"),
  },
  {
    value: "tablet",
    icon: markRaw(IconTablet),
    ariaLabel: t("core.common.devices.tablet"),
  },
  {
    value: "phone",
    icon: markRaw(IconPhone),
    ariaLabel: t("core.common.devices.phone"),
  },
]);

const deviceActiveId = ref("desktop");

const iframeClasses = computed(() => {
  if (deviceActiveId.value === "desktop") {
    return "w-full h-full";
  }
  if (deviceActiveId.value === "tablet") {
    return "w-2/3 h-2/3 ring-2 rounded-base ring-border";
  }
  return "aspect-[384/800] h-[min(50rem,100%)] ring-2 rounded-base ring-border";
});
</script>
<template>
  <VModal
    :body-class="['!p-0']"
    fullscreen
    :title="modalTitle"
    :mount-to-body="true"
    @close="emit('close')"
  >
    <template #center>
      <VSegmentedControl
        v-model="deviceActiveId"
        :aria-label="$t('core.common.devices.label')"
        :options="mockDevices"
      />
    </template>
    <template #actions>
      <VButton
        v-tooltip="{
          content: $t('core.theme.empty.actions.switch'),
          delay: 300,
        }"
        :aria-label="$t('core.theme.empty.actions.switch')"
        :class="{ '!bg-surface-selected': themesVisible }"
        variant="ghost"
        shape="circle"
        size="sm"
        @click="handleOpenThemes"
      >
        <template #icon>
          <IconPalette />
        </template>
      </VButton>
      <VButton
        v-tooltip="{
          content: $t('core.theme.preview_model.actions.setting'),
          delay: 300,
        }"
        :aria-label="$t('core.theme.preview_model.actions.setting')"
        :class="{ '!bg-surface-selected': settingsVisible }"
        variant="ghost"
        shape="circle"
        size="sm"
        @click="handleOpenSettings(undefined)"
      >
        <template #icon>
          <IconSettings />
        </template>
      </VButton>
      <VButton
        v-tooltip="{
          content: $t('core.common.buttons.refresh'),
          delay: 300,
        }"
        :aria-label="$t('core.common.buttons.refresh')"
        variant="ghost"
        shape="circle"
        size="sm"
        @click="handleRefresh()"
      >
        <template #icon>
          <IconRefreshLine />
        </template>
      </VButton>
      <VButton
        v-tooltip="{
          content: $t('core.theme.preview_model.actions.open'),
          delay: 300,
        }"
        as="a"
        :aria-label="$t('core.theme.preview_model.actions.open')"
        :href="previewUrl"
        variant="ghost"
        shape="circle"
        size="sm"
        target="_blank"
      >
        <template #icon>
          <IconLink />
        </template>
      </VButton>
    </template>
    <div
      class="divide-border flex h-full items-center justify-center divide-x transition-all"
    >
      <transition
        enter-active-class="transform transition ease-in-out duration-300"
        enter-from-class="-translate-x-full"
        enter-to-class="translate-x-0"
        leave-active-class="transform transition ease-in-out duration-300"
        leave-from-class="translate-x-0"
        leave-to-class="-translate-x-full"
        appear
      >
        <VScrollArea
          v-if="themesVisible || settingsVisible"
          class="relative h-full w-96"
          :class="{ '!overflow-hidden': switching }"
        >
          <transition
            enter-active-class="transform transition ease-in-out duration-300 delay-150"
            enter-from-class="translate-x-full"
            enter-to-class="-translate-x-0"
            leave-active-class="transform transition ease-in-out duration-300"
            leave-from-class="-translate-x-0"
            leave-to-class="translate-x-full"
            @before-enter="switching = true"
            @after-enter="switching = false"
            @before-leave="switching = true"
            @after-leave="switching = false"
          >
            <div v-show="settingsVisible" class="mb-20">
              <!-- @vue-skip -->
              <VTabbar
                v-model:active-id="activeSettingTab"
                :items="settingTabs"
                class="w-full !rounded-none"
                variant="outline"
              ></VTabbar>
              <div class="bg-surface p-3">
                <FormKit
                  v-if="activeSettingTab && formSchema && configMapData"
                  :id="settingFormId"
                  :key="activeSettingTab"
                  :value="currentConfigMapGroupData || {}"
                  :name="activeSettingTab"
                  :preserve="true"
                  type="form"
                  @submit="handleSaveConfigMap"
                >
                  <FormKitSchema
                    :schema="toRaw(formSchema)"
                    :data="toRaw(currentConfigMapGroupData || {})"
                  />
                </FormKit>
                <StickyBlock
                  v-permission="['system:themes:manage']"
                  class="rounded-b-base bg-surface -mx-4 -mr-3 -mb-4 rounded-t-lg p-4 pt-5"
                  position="bottom"
                >
                  <VButton
                    :loading="saving"
                    color="primary"
                    @click="$formkit.submit(settingFormId)"
                  >
                    {{ $t("core.common.buttons.save") }}
                  </VButton>
                </StickyBlock>
              </div>
            </div>
          </transition>
          <transition
            enter-active-class="transform transition ease-in-out duration-300 delay-150"
            enter-from-class="-translate-x-full"
            enter-to-class="translate-x-0"
            leave-active-class="transform transition ease-in-out duration-300"
            leave-from-class="translate-x-0"
            leave-to-class="-translate-x-full"
            @before-enter="switching = true"
            @after-enter="switching = false"
            @before-leave="switching = true"
            @after-leave="switching = false"
          >
            <VEntityContainer v-show="themesVisible">
              <ThemePreviewListItem
                v-for="item in themes"
                :key="item.metadata.name"
                :theme="item"
                :is-selected="
                  selectedTheme?.metadata.name === item.metadata.name
                "
                @click="handleSelect(item)"
                @open-settings="handleOpenSettings(item)"
              />
            </VEntityContainer>
          </transition>
        </VScrollArea>
      </transition>
      <div
        class="flex h-full flex-1 items-center justify-center transition-all duration-300"
        :class="{ 'p-4': deviceActiveId === 'phone' }"
      >
        <VLoading v-if="!selectedTheme && activeThemeLoading" />
        <VEmpty
          v-else-if="!selectedTheme"
          :title="
            $t(
              activeThemeError
                ? 'core.common.status.loading_error'
                : 'core.theme.empty.title'
            )
          "
        >
          <template v-if="activeThemeError" #actions>
            <VButton @click="refetchActiveTheme()">{{
              $t("core.common.buttons.retry")
            }}</VButton>
          </template>
        </VEmpty>
        <iframe
          v-else
          ref="previewFrame"
          class="border-none transition-all duration-500"
          :class="iframeClasses"
          :src="previewUrl"
        ></iframe>
      </div>
    </div>
  </VModal>
</template>
