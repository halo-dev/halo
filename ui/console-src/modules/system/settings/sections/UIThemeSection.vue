<script lang="ts" setup>
import type { Surface } from "@halo-dev/api-client";
import {
  IconCheck,
  Toast,
  VButton,
  VLoading,
  VModal,
  VSegmentedControl,
  VSwitch,
} from "@halo-dev/components";
import { isEqual } from "es-toolkit";
import { computed, onBeforeUnmount, reactive, ref, useId, watch } from "vue";
import { useI18n } from "vue-i18n";
import { useRouter } from "vue-router";
import RiComputerLine from "~icons/ri/computer-line";
import RiMoonLine from "~icons/ri/moon-line";
import RiSunLine from "~icons/ri/sun-line";
import UIThemePreviewCanvas from "@/components/UIThemePreviewCanvas.vue";
import UIThemePreviewTrigger from "@/components/UIThemePreviewTrigger.vue";
import { useThemeStore } from "@/stores/theme";
import {
  getThemePluginName,
  isBuiltinTheme,
  mergeThemeTokens,
  supportsAppearance,
  type Appearance,
  type AppearanceMode,
  type UISurface,
} from "@/utils/ui-theme";
import SettingSectionCard from "../components/SettingSectionCard.vue";
import { useSettingsDirtyState } from "../composables/use-settings-dirty-state";
import { useSystemConfigGroup } from "../composables/use-system-config";
import { useUIThemes, type UIThemeEntry } from "../composables/use-ui-themes";
import type { SettingSection } from "./types";

const props = defineProps<{
  section: SettingSection;
  searchHits?: string[];
}>();

type SurfaceDraft = Required<
  Pick<
    Surface,
    | "appearance"
    | "lightTheme"
    | "darkTheme"
    | "allowUserAppearance"
    | "allowUserTheme"
  >
>;

const { t } = useI18n();
const router = useRouter();
const themeStore = useThemeStore();
const dirtyState = useSettingsDirtyState();
const { data, isLoading, save, isSaving } = useSystemConfigGroup("uiTheme");
const { data: entries, isLoading: themesLoading } = useUIThemes();
const idPrefix = `setting-ui-theme-${useId()}`;

const defaultSurface: SurfaceDraft = {
  appearance: "light",
  lightTheme: "default",
  darkTheme: "default",
  allowUserAppearance: true,
  allowUserTheme: true,
};

function normalizeSurface(value: unknown): SurfaceDraft {
  const surface = value && typeof value === "object" ? value : {};
  return {
    ...defaultSurface,
    ...surface,
  } as SurfaceDraft;
}

const draft = reactive<Record<UISurface, SurfaceDraft>>({
  console: { ...defaultSurface },
  uc: { ...defaultSurface },
});

const hydrated = ref(false);

const themes = computed(() => entries.value ?? []);

const appearanceOptions = computed(() => [
  {
    value: "auto" as AppearanceMode,
    label: t("core.setting.ui_theme.appearance_auto"),
    icon: RiComputerLine,
  },
  {
    value: "light" as AppearanceMode,
    label: t("core.setting.ui_theme.appearance_light"),
    icon: RiSunLine,
  },
  {
    value: "dark" as AppearanceMode,
    label: t("core.setting.ui_theme.appearance_dark"),
    icon: RiMoonLine,
  },
]);

function appearanceOptionsFor() {
  return appearanceOptions.value.map((option) => ({
    ...option,
    ariaLabel: option.label,
  }));
}

const surfaces = computed(() => [
  { id: "console" as const, label: t("core.setting.ui_theme.console") },
  { id: "uc" as const, label: t("core.setting.ui_theme.uc") },
]);

const themeKinds = computed(() => [
  {
    id: "lightTheme" as const,
    appearance: "light" as const,
    label: t("core.setting.ui_theme.light_preview"),
    pickerTitle: t("core.setting.ui_theme.picker.light_title"),
  },
  {
    id: "darkTheme" as const,
    appearance: "dark" as const,
    label: t("core.setting.ui_theme.dark_preview"),
    pickerTitle: t("core.setting.ui_theme.picker.dark_title"),
  },
]);

function setAppearance(surface: UISurface, value: string | number) {
  draft[surface].appearance = value as AppearanceMode;
}

const isDirty = computed(() => {
  const settings = (data.value ?? {}) as Record<string, unknown>;
  return (
    !isEqual(normalizeSurface(settings.console), draft.console) ||
    !isEqual(normalizeSurface(settings.uc), draft.uc)
  );
});

watch(isDirty, (dirty) => dirtyState?.setDirty(props.section.id, dirty), {
  immediate: true,
});

watch(
  data,
  (value) => {
    if (!value) {
      return;
    }
    if (hydrated.value && isDirty.value) {
      return;
    }
    const settings = (value ?? {}) as Record<string, unknown>;
    draft.console = normalizeSurface(settings.console);
    draft.uc = normalizeSurface(settings.uc);
    hydrated.value = true;
  },
  { immediate: true, deep: true }
);

const picker = reactive<{
  visible: boolean;
  surface: UISurface;
  kind: "lightTheme" | "darkTheme";
}>({
  visible: false,
  surface: "console",
  kind: "lightTheme",
});

const pickerAppearance = computed<Appearance>(() =>
  picker.kind === "darkTheme" ? "dark" : "light"
);

const pickerTitle = computed(() =>
  picker.kind === "darkTheme"
    ? t("core.setting.ui_theme.picker.dark_title")
    : t("core.setting.ui_theme.picker.light_title")
);

const pickerThemes = computed(() =>
  themes.value.filter((entry) =>
    supportsAppearance(entry.theme, pickerAppearance.value)
  )
);

function openPicker(surface: UISurface, kind: "lightTheme" | "darkTheme") {
  themeStore.clearPreview();
  picker.surface = surface;
  picker.kind = kind;
  picker.visible = true;
}

function selectedTheme(surface: UISurface, kind: "lightTheme" | "darkTheme") {
  return themes.value.find(
    (entry) => entry.theme.metadata.name === draft[surface][kind]
  );
}

function fallbackTheme(kind: "lightTheme" | "darkTheme") {
  const appearance = kind === "darkTheme" ? "dark" : "light";
  return (
    themes.value.find(
      (entry) =>
        entry.theme.metadata.name === "default" &&
        supportsAppearance(entry.theme, appearance)
    ) ??
    themes.value.find((entry) => supportsAppearance(entry.theme, appearance))
  );
}

function resolvedTheme(surface: UISurface, kind: "lightTheme" | "darkTheme") {
  const selected = selectedTheme(surface, kind);
  const appearance = kind === "darkTheme" ? "dark" : "light";
  return selected && supportsAppearance(selected.theme, appearance)
    ? selected
    : fallbackTheme(kind);
}

function selectTheme(entry: UIThemeEntry) {
  themeStore.clearPreview();
  draft[picker.surface][picker.kind] = entry.theme.metadata.name;
  picker.visible = false;
}

function sourceLabel(entry: UIThemeEntry) {
  if (isBuiltinTheme(entry.theme)) {
    return t("core.setting.ui_theme.source.builtin");
  }
  const pluginName = getThemePluginName(entry.theme);
  if (pluginName) {
    return t("core.setting.ui_theme.source.plugin", { name: pluginName });
  }
  return t("core.setting.ui_theme.source.custom");
}

function previewTokens(entry: UIThemeEntry, appearance: Appearance) {
  return mergeThemeTokens({ tokens: entry.tokens }, appearance);
}

function previewTheme(entry: UIThemeEntry) {
  themeStore.previewTheme({
    appearance: pickerAppearance.value,
    themeName: entry.theme.metadata.name,
    tokens: previewTokens(entry, pickerAppearance.value),
  });
}

watch(
  () => picker.visible,
  (visible) => {
    if (!visible) {
      themeStore.clearPreview();
    }
  }
);

onBeforeUnmount(() => {
  themeStore.clearPreview();
});

async function handleSave() {
  try {
    for (const surface of ["console", "uc"] as const) {
      for (const kind of ["lightTheme", "darkTheme"] as const) {
        const selected = selectedTheme(surface, kind);
        const appearance = kind === "darkTheme" ? "dark" : "light";
        if (!selected || !supportsAppearance(selected.theme, appearance)) {
          draft[surface][kind] =
            fallbackTheme(kind)?.theme.metadata.name ?? "default";
        }
      }
    }
    await save({
      console: { ...draft.console },
      uc: { ...draft.uc },
    });
    await themeStore.applyConfig({
      console: { ...draft.console },
      uc: { ...draft.uc },
    });
    Toast.success(t("core.common.toast.save_success"));
  } catch (error) {
    console.error(error);
    Toast.error(t("core.common.toast.save_failed_and_retry"));
  }
}
</script>

<template>
  <SettingSectionCard
    :title="section.title"
    :icon="section.icon"
    :search-hits="searchHits"
    flush
  >
    <template #actions>
      <VButton
        size="sm"
        @click="router.push({ name: 'SystemSettingUIThemes' })"
      >
        {{ t("core.setting.ui_theme.manage") }}
      </VButton>
      <VButton
        v-if="isDirty"
        size="sm"
        color="primary"
        :loading="isSaving"
        @click="handleSave"
      >
        {{ t("core.common.buttons.save") }}
      </VButton>
    </template>

    <VLoading v-if="isLoading || themesLoading" />

    <div v-else class="divide-border divide-y">
      <template v-for="surface in surfaces" :key="surface.id">
        <div
          class="bg-surface-subtle text-foreground-muted px-4 py-1.5 text-xs font-semibold"
        >
          {{ surface.label }}
        </div>

        <div
          class="flex flex-col gap-1.5 px-4 py-3 sm:min-h-[46px] sm:flex-row! sm:items-center! sm:justify-between! sm:gap-6!"
        >
          <div class="min-w-0 flex-1">
            <div class="text-foreground-secondary text-sm font-normal">
              {{ t("core.setting.ui_theme.appearance") }}
            </div>
          </div>
          <div class="flex min-w-0 items-center sm:max-w-[62%]! sm:justify-end">
            <VSegmentedControl
              :model-value="draft[surface.id].appearance"
              :options="appearanceOptionsFor()"
              size="sm"
              :aria-label="t('core.setting.ui_theme.appearance')"
              @update:model-value="setAppearance(surface.id, $event)"
            />
          </div>
        </div>

        <div
          class="flex flex-col gap-1.5 px-4 py-3 sm:min-h-[46px] sm:flex-row! sm:items-center! sm:justify-between! sm:gap-6!"
        >
          <div class="min-w-0 flex-1">
            <div class="text-foreground-secondary text-sm font-normal">
              {{ t("core.setting.ui_theme.theme") }}
            </div>
          </div>
          <div
            class="flex min-w-0 flex-wrap items-center gap-2 sm:max-w-[62%]! sm:justify-end"
          >
            <button
              v-for="kind in themeKinds"
              :key="kind.id"
              type="button"
              :aria-label="kind.pickerTitle"
              class="border-border bg-surface hover:border-border-strong rounded-base inline-flex items-center gap-2 border py-1 pr-2.5 pl-1 text-left transition-colors"
              @click="openPicker(surface.id, kind.id)"
            >
              <span
                class="border-border relative block h-6 w-9 flex-none overflow-hidden rounded-sm border"
              >
                <div
                  v-if="resolvedTheme(surface.id, kind.id)"
                  class="absolute top-0 left-0 h-16 w-24 origin-top-left scale-[0.375]"
                >
                  <UIThemePreviewCanvas
                    :tokens="
                      previewTokens(
                        resolvedTheme(surface.id, kind.id)!,
                        kind.appearance
                      )
                    "
                    :appearance="kind.appearance"
                  />
                </div>
              </span>
              <span class="min-w-0">
                <span
                  class="text-foreground-muted block text-[11px] leading-tight"
                >
                  {{ kind.label }}
                </span>
                <span
                  class="text-foreground block truncate text-xs leading-tight font-medium"
                >
                  {{
                    resolvedTheme(surface.id, kind.id)?.theme.spec
                      ?.displayName || draft[surface.id][kind.id]
                  }}
                </span>
              </span>
            </button>
          </div>
        </div>

        <div class="flex items-center gap-4 px-4 py-3 sm:min-h-[46px]">
          <div class="min-w-0 flex-1">
            <label
              :for="`${idPrefix}-${surface.id}-appearance`"
              class="text-foreground-secondary block text-sm font-normal"
            >
              {{ t("core.setting.ui_theme.allow_user_appearance") }}
            </label>
            <p class="text-foreground-muted mt-0.5 text-xs">
              {{ t("core.setting.ui_theme.allow_user_appearance_help") }}
            </p>
          </div>
          <VSwitch
            :id="`${idPrefix}-${surface.id}-appearance`"
            v-model="draft[surface.id].allowUserAppearance"
          />
        </div>

        <div class="flex items-center gap-4 px-4 py-3 sm:min-h-[46px]">
          <div class="min-w-0 flex-1">
            <label
              :for="`${idPrefix}-${surface.id}-theme`"
              class="text-foreground-secondary block text-sm font-normal"
            >
              {{ t("core.setting.ui_theme.allow_user_theme") }}
            </label>
            <p class="text-foreground-muted mt-0.5 text-xs">
              {{ t("core.setting.ui_theme.allow_user_theme_help") }}
            </p>
          </div>
          <VSwitch
            :id="`${idPrefix}-${surface.id}-theme`"
            v-model="draft[surface.id].allowUserTheme"
          />
        </div>
      </template>
    </div>
  </SettingSectionCard>

  <VModal
    v-model:visible="picker.visible"
    :title="pickerTitle"
    :width="760"
    layer-closable
  >
    <div class="text-foreground-muted -mt-1 mb-4 text-xs">
      {{
        t("core.setting.ui_theme.picker.subtitle", {
          surface:
            picker.surface === "console"
              ? t("core.setting.ui_theme.console")
              : t("core.setting.ui_theme.uc"),
          appearance:
            pickerAppearance === "dark"
              ? t("core.setting.ui_theme.appearance_dark")
              : t("core.setting.ui_theme.appearance_light"),
        })
      }}
    </div>

    <div class="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
      <div
        v-for="entry in pickerThemes"
        :key="entry.theme.metadata.name"
        class="group relative"
      >
        <button
          type="button"
          class="rounded-base bg-surface border-border w-full overflow-hidden border text-left transition-colors"
          :class="
            draft[picker.surface][picker.kind] === entry.theme.metadata.name
              ? 'border-primary ring-primary ring-1'
              : 'hover:border-border-strong'
          "
          @click="selectTheme(entry)"
        >
          <div class="relative aspect-[3/2] overflow-hidden">
            <UIThemePreviewCanvas
              :tokens="previewTokens(entry, pickerAppearance)"
              :appearance="pickerAppearance"
            />
            <span
              v-if="
                draft[picker.surface][picker.kind] === entry.theme.metadata.name
              "
              class="bg-primary text-primary-foreground absolute top-1.5 left-1.5 grid h-4 w-4 place-items-center rounded-full"
            >
              <IconCheck class="size-2.5" />
            </span>
          </div>
          <div class="flex items-center gap-1.5 px-2 pt-1.5 pb-1.5">
            <span class="text-foreground truncate text-xs font-medium">
              {{ entry.theme.spec?.displayName || entry.theme.metadata.name }}
            </span>
            <span class="text-foreground-subtle ml-auto shrink-0 text-[10px]">
              {{ sourceLabel(entry) }}
            </span>
          </div>
        </button>
        <UIThemePreviewTrigger
          :label="t('core.common.buttons.preview')"
          @preview="previewTheme(entry)"
          @clear="themeStore.clearPreview()"
        />
      </div>
    </div>

    <p
      v-if="!pickerThemes.length"
      class="text-foreground-muted py-10 text-center text-sm"
    >
      {{ t("core.setting.ui_theme.empty.title") }}
    </p>

    <template #footer>
      <VButton @click="picker.visible = false">
        {{ t("core.common.buttons.close") }}
      </VButton>
    </template>
  </VModal>
</template>
