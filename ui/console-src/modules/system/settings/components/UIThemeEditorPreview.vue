<script lang="ts" setup>
import { IconCheck, VButton } from "@halo-dev/components";
import { useI18n } from "vue-i18n";
import UIThemePreview from "@/components/UIThemePreview.vue";
import type { UIThemeAppearance } from "@/utils/ui-theme";

const props = defineProps<{
  activeModes: string[];
  appearance: UIThemeAppearance;
  previewTokens: (appearance: "light" | "dark") => Record<string, string>;
  isOverride: boolean;
  entryName: string;
  hasOverride: boolean;
}>();

const emit = defineEmits<{
  (event: "preview", appearance: "light" | "dark"): void;
  (event: "clear"): void;
  (event: "reset-all"): void;
  (event: "delete-override"): void;
}>();

const { t } = useI18n();
</script>

<template>
  <aside class="space-y-4 self-start lg:sticky lg:top-0">
    <div>
      <h3 class="text-foreground text-sm font-medium">
        {{ t("core.setting.ui_theme.editor.preview.title") }}
      </h3>
      <p class="text-foreground-muted mt-1 text-xs">
        {{
          props.appearance === "light"
            ? t("core.setting.ui_theme.editor.preview.help_light_only")
            : props.appearance === "dark"
              ? t("core.setting.ui_theme.editor.preview.help_dark_only")
              : t("core.setting.ui_theme.editor.preview.help")
        }}
      </p>
    </div>
    <UIThemePreview
      v-if="activeModes.includes('light')"
      :tokens="previewTokens('light')"
      appearance="light"
      :label="t('core.setting.ui_theme.light_preview')"
      previewable
      :preview-label="t('core.common.buttons.preview')"
      @preview="emit('preview', 'light')"
      @clear="emit('clear')"
    />
    <UIThemePreview
      v-if="activeModes.includes('dark')"
      :tokens="previewTokens('dark')"
      appearance="dark"
      :label="t('core.setting.ui_theme.dark_preview')"
      previewable
      :preview-label="t('core.common.buttons.preview')"
      @preview="emit('preview', 'dark')"
      @clear="emit('clear')"
    />

    <div class="border-border border-t pt-3">
      <div class="flex items-center gap-2 text-xs">
        <IconCheck class="text-success size-3.5" />
        <span class="text-foreground-secondary">
          {{ t("core.setting.ui_theme.editor.preview.instant") }}
        </span>
      </div>
      <p
        v-if="isOverride"
        class="text-foreground-muted mt-2 text-[11px] leading-relaxed"
      >
        {{
          t("core.setting.ui_theme.editor.override.help", {
            name: entryName,
          })
        }}
      </p>
    </div>

    <div class="border-border space-y-2 border-t pt-3">
      <VButton size="sm" class="w-full" @click="emit('reset-all')">
        {{ t("core.setting.ui_theme.editor.actions.reset_all") }}
      </VButton>
      <VButton
        v-if="isOverride && hasOverride"
        size="sm"
        color="danger"
        variant="ghost"
        class="w-full"
        @click="emit('delete-override')"
      >
        {{ t("core.setting.ui_theme.editor.actions.delete_override") }}
      </VButton>
    </div>
  </aside>
</template>
