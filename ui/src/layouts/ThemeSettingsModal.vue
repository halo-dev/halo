<script lang="ts" setup>
import type { UIThemeDescriptor } from "@halo-dev/api-client";
import {
  IconCheck,
  VButton,
  VModal,
  VSkeleton,
  VSpace,
} from "@halo-dev/components";
import { computed, onBeforeUnmount, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import RiComputerLine from "~icons/ri/computer-line";
import RiMoonLine from "~icons/ri/moon-line";
import RiSunLine from "~icons/ri/sun-line";
import UIThemePreviewCanvas from "@/components/UIThemePreviewCanvas.vue";
import UIThemePreviewTrigger from "@/components/UIThemePreviewTrigger.vue";
import { useThemeStore } from "@/stores/theme";
import {
  mergeThemeTokens,
  type Appearance,
  type AppearanceMode,
} from "@/utils/ui-theme";

const props = defineProps<{
  visible: boolean;
}>();

const emit = defineEmits<{
  (event: "update:visible", value: boolean): void;
}>();

const { t } = useI18n();
const themeStore = useThemeStore();
const loadingThemes = ref(false);

const appearanceOptions = computed<
  {
    value: AppearanceMode;
    label: string;
    icon: typeof RiSunLine;
  }[]
>(() => [
  {
    value: "auto",
    label: t("core.sidebar.operations.appearance.auto"),
    icon: RiComputerLine,
  },
  {
    value: "light",
    label: t("core.sidebar.operations.appearance.light"),
    icon: RiSunLine,
  },
  {
    value: "dark",
    label: t("core.sidebar.operations.appearance.dark"),
    icon: RiMoonLine,
  },
]);

const lightTheme = computed(
  () => themeStore.lightTheme || themeStore.themes[0]?.name || "default"
);
const darkTheme = computed(
  () => themeStore.darkTheme || themeStore.themes[0]?.name || "default"
);

function appearancePreviewTokens(appearance: Appearance) {
  const name = appearance === "dark" ? darkTheme.value : lightTheme.value;
  const theme = themeStore.themes.find((item) => item.name === name);
  return theme
    ? themeTokens(theme, appearance)
    : themeStore.appearanceTokens(appearance);
}

function themeTokens(
  theme: UIThemeDescriptor | undefined,
  appearance: Appearance
) {
  return mergeThemeTokens(theme, appearance);
}

function sourceLabel(theme: UIThemeDescriptor) {
  if (theme.builtin) {
    return t("core.setting.ui_theme.source.builtin");
  }
  if (theme.pluginName) {
    return t("core.setting.ui_theme.source.plugin", {
      name: theme.pluginName,
    });
  }
  return t("core.setting.ui_theme.source.custom");
}

function themesFor(appearance: Appearance) {
  return themeStore.selectableThemesFor(appearance);
}

const themeColumns = computed(() => {
  const columns = [
    {
      kind: "lightTheme" as const,
      appearance: "light" as const,
      label: t("core.theme_settings.theme.light"),
      icon: RiSunLine,
      current: lightTheme.value,
    },
    {
      kind: "darkTheme" as const,
      appearance: "dark" as const,
      label: t("core.theme_settings.theme.dark"),
      icon: RiMoonLine,
      current: darkTheme.value,
    },
  ];
  if (
    !themeStore.appearanceIsForced ||
    themeStore.configSurface.appearance === "auto"
  ) {
    return columns;
  }
  return columns.filter(
    (column) => column.appearance === themeStore.configSurface.appearance
  );
});

function close() {
  emit("update:visible", false);
}

function previewTheme(theme: UIThemeDescriptor, appearance: Appearance) {
  themeStore.previewTheme({
    appearance,
    themeName: theme.name,
    tokens: mergeThemeTokens(theme, appearance),
  });
}

watch(
  () => props.visible,
  async (nextVisible) => {
    if (!nextVisible) {
      themeStore.clearPreview();
      return;
    }
    if (!themeStore.allowUserTheme) {
      return;
    }
    loadingThemes.value = true;
    try {
      await themeStore.loadThemes();
    } catch (error) {
      console.warn("Failed to load UI themes.", error);
    } finally {
      loadingThemes.value = false;
    }
  }
);

onBeforeUnmount(() => {
  themeStore.clearPreview();
});
</script>

<template>
  <VModal
    :visible="visible"
    :title="t('core.theme_settings.title')"
    :width="720"
    :centered="false"
    mount-to-body
    layer-closable
    @update:visible="emit('update:visible', $event)"
  >
    <section v-if="themeStore.allowUserAppearance">
      <div class="mb-2.5 flex items-center justify-between gap-4">
        <h3 class="text-foreground text-sm font-semibold">
          {{ t("core.theme_settings.appearance.title") }}
        </h3>
        <span class="text-foreground-muted text-xs">
          {{ t("core.theme_settings.appearance.help") }}
        </span>
      </div>
      <div class="grid grid-cols-3 gap-3">
        <button
          v-for="option in appearanceOptions"
          :key="option.value"
          type="button"
          class="rounded-base bg-surface border-border overflow-hidden border text-left transition-colors"
          :class="
            themeStore.appearanceMode === option.value
              ? 'border-primary ring-primary ring-1'
              : 'hover:border-border-strong'
          "
          @click="themeStore.setAppearance(option.value)"
        >
          <div class="relative flex aspect-[3/2] overflow-hidden">
            <template v-if="option.value === 'auto'">
              <div class="flex h-full w-1/2 overflow-hidden">
                <UIThemePreviewCanvas
                  :tokens="appearancePreviewTokens('light')"
                  appearance="light"
                />
              </div>
              <div
                class="border-border flex h-full w-1/2 overflow-hidden border-l"
              >
                <UIThemePreviewCanvas
                  :tokens="appearancePreviewTokens('dark')"
                  appearance="dark"
                />
              </div>
            </template>
            <UIThemePreviewCanvas
              v-else
              :tokens="appearancePreviewTokens(option.value)"
              :appearance="option.value"
            />
            <span
              v-if="themeStore.appearanceMode === option.value"
              class="bg-primary text-primary-foreground absolute top-1.5 right-1.5 grid h-4 w-4 place-items-center rounded-full"
            >
              <IconCheck class="size-2.5" />
            </span>
          </div>
          <div
            class="flex h-8 items-center justify-center gap-1.5 px-2 text-xs"
            :class="
              themeStore.appearanceMode === option.value
                ? 'text-foreground font-medium'
                : 'text-foreground-secondary'
            "
          >
            <component :is="option.icon" class="size-3.5" />
            {{ option.label }}
          </div>
        </button>
      </div>
    </section>

    <p
      v-else
      class="bg-surface-subtle text-foreground-muted rounded-base mb-5 px-3 py-2 text-xs"
    >
      {{ t("core.theme_settings.appearance.forced") }}
    </p>

    <section v-if="themeStore.allowUserTheme" class="mt-6">
      <div class="mb-2.5 flex items-center justify-between gap-4">
        <h3 class="text-foreground text-sm font-semibold">
          {{ t("core.theme_settings.theme.title") }}
        </h3>
        <span class="text-foreground-muted text-xs">
          {{ t("core.theme_settings.theme.help") }}
        </span>
      </div>

      <div v-if="loadingThemes" class="grid gap-4 lg:grid-cols-2">
        <div
          v-for="column in themeColumns"
          :key="column.kind"
          class="bg-surface-subtle/60 border-border rounded-base border p-3"
        >
          <div class="mb-2.5 flex items-center gap-2">
            <VSkeleton shape="circle" class="size-3.5" />
            <VSkeleton width="3.5rem" height="0.75rem" class="rounded-sm" />
            <VSkeleton
              width="4.5rem"
              height="0.6875rem"
              class="ml-auto rounded-sm"
            />
          </div>
          <div class="grid grid-cols-2 gap-2.5">
            <div
              v-for="index in 4"
              :key="index"
              class="bg-surface border-border rounded-base overflow-hidden border"
            >
              <div class="aspect-[3/2]">
                <VSkeleton class="h-full w-full rounded-none" />
              </div>
              <div class="flex items-center gap-1.5 px-2 pt-1.5 pb-1.5">
                <VSkeleton width="55%" height="0.6875rem" class="rounded-sm" />
                <VSkeleton
                  width="1.5rem"
                  height="0.625rem"
                  class="ml-auto rounded-sm"
                />
              </div>
            </div>
          </div>
        </div>
      </div>
      <div v-else class="grid gap-4 lg:grid-cols-2">
        <div
          v-for="column in themeColumns"
          :key="column.kind"
          class="bg-surface-subtle/60 border-border rounded-base border p-3"
        >
          <div class="mb-2.5 flex items-center gap-2">
            <component
              :is="column.icon"
              class="text-foreground-muted size-3.5"
            />
            <span class="text-foreground text-xs font-semibold">
              {{ column.label }}
            </span>
            <span class="text-foreground-muted ml-auto text-[11px]">
              {{
                t("core.theme_settings.theme.current", {
                  name:
                    themeStore.themes.find(
                      (theme) => theme.name === column.current
                    )?.displayName || column.current,
                })
              }}
            </span>
          </div>
          <div class="grid grid-cols-2 gap-2.5">
            <div
              v-for="theme in themesFor(column.appearance)"
              :key="theme.name"
              class="group relative"
            >
              <button
                type="button"
                class="rounded-base bg-surface border-border w-full overflow-hidden border text-left transition-colors"
                :class="
                  column.current === theme.name
                    ? 'border-primary ring-primary ring-1'
                    : 'hover:border-border-strong'
                "
                @click="
                  themeStore.setAppearanceTheme(column.kind, theme.name ?? '')
                "
              >
                <div class="relative aspect-[3/2] overflow-hidden">
                  <UIThemePreviewCanvas
                    :tokens="themeTokens(theme, column.appearance)"
                    :appearance="column.appearance"
                  />
                  <span
                    v-if="column.current === theme.name"
                    class="bg-primary text-primary-foreground absolute top-1.5 left-1.5 grid h-4 w-4 place-items-center rounded-full"
                  >
                    <IconCheck class="size-2.5" />
                  </span>
                </div>
                <div class="flex items-center gap-1.5 px-2 pt-1.5 pb-1.5">
                  <span
                    class="text-foreground truncate text-[11px] font-medium"
                  >
                    {{ theme.displayName || theme.name }}
                  </span>
                  <span
                    class="text-foreground-subtle ml-auto shrink-0 text-[10px]"
                  >
                    {{ sourceLabel(theme) }}
                  </span>
                </div>
              </button>
              <UIThemePreviewTrigger
                :label="t('core.common.buttons.preview')"
                @preview="previewTheme(theme, column.appearance)"
                @clear="themeStore.clearPreview()"
              />
            </div>
          </div>
          <p
            v-if="!themesFor(column.appearance).length"
            class="text-foreground-muted py-8 text-center text-xs"
          >
            {{ t("core.theme_settings.theme.empty") }}
          </p>
        </div>
      </div>
    </section>

    <template #footer>
      <VSpace>
        <VButton color="primary" @click="close">
          {{ t("core.theme_settings.actions.done") }}
        </VButton>
        <VButton
          variant="ghost"
          :disabled="!themeStore.hasPreference"
          @click="themeStore.resetPreference()"
        >
          {{ t("core.theme_settings.actions.reset") }}
        </VButton>
        <span v-if="themeStore.isSaving" class="text-foreground-muted text-xs">
          {{ t("core.theme_settings.saving") }}
        </span>
      </VSpace>
    </template>
  </VModal>
</template>
