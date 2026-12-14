<script lang="ts" setup>
import { Sketch, type Payload } from "@ckpack/vue-color";
import {
  getContrastRatio,
  IconAddCircle,
  IconDeleteBin,
  IconRefreshLine,
  VButton,
  VPopover,
  VTabbar,
} from "@halo-dev/components";
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";
import type { UIThemeTokenMode } from "@/utils/ui-theme";
import type {
  CustomTokenRow,
  UIThemeTokenGroup,
} from "../composables/use-ui-theme-token-form";
import { resolveColorToHex } from "../ui-theme-color";

const props = defineProps<{
  groups: UIThemeTokenGroup[];
  customRows: CustomTokenRow[];
  tokenMode: UIThemeTokenMode;
  tokenModeOptions: { id: string; label: string }[];
  values: Record<UIThemeTokenMode, Record<string, string>>;
  currentModeVariables: Record<string, string>;
  search: string;
  changedCount: number;
  isGroupOpen: (id: string) => boolean;
  isChanged: (mode: UIThemeTokenMode, token: string) => boolean;
}>();

const emit = defineEmits<{
  (event: "update:search", value: string): void;
  (event: "update:token-mode", value: UIThemeTokenMode): void;
  (event: "toggle-group", id: string): void;
  (
    event: "update-value",
    mode: UIThemeTokenMode,
    token: string,
    value: string
  ): void;
  (event: "revert", mode: UIThemeTokenMode, token: string): void;
  (event: "add-custom"): void;
  (event: "remove-custom", id: number): void;
  (
    event: "update-custom",
    id: number,
    field: "key" | "value",
    value: string
  ): void;
  (event: "color-change", token: string, payload: Payload): void;
}>();

const { t } = useI18n();
const showAdvanced = ref(false);

const visibleGroups = computed(() => {
  const searching = props.search.trim().length > 0;

  return props.groups
    .map((group) => ({
      ...group,
      tokens: group.tokens.filter(
        (definition) =>
          showAdvanced.value ||
          searching ||
          definition.visibility !== "advanced"
      ),
    }))
    .filter((group) => group.tokens.length > 0);
});

const contrastPairs = computed(() => {
  if (props.tokenMode === "shared") {
    return [];
  }

  const appearance = props.tokenMode === "dark" ? "dark" : "light";
  const resolve = (token: string) =>
    resolveColorToHex(`var(${token})`, props.currentModeVariables, appearance);

  return [
    {
      id: "primary",
      label: t("core.setting.ui_theme.editor.tokens.contrast.primary"),
      background: resolve("--ui-color-primary"),
      foreground: resolve("--ui-color-primary-foreground"),
      minimum: 4.5,
    },
    {
      id: "danger",
      label: t("core.setting.ui_theme.editor.tokens.contrast.danger"),
      background: resolve("--ui-color-danger"),
      foreground: resolve("--ui-color-danger-foreground"),
      minimum: 4.5,
    },
    {
      id: "ring",
      label: t("core.setting.ui_theme.editor.tokens.contrast.ring"),
      background: resolve("--ui-color-surface"),
      foreground: resolve("--ui-color-ring"),
      minimum: 3,
    },
  ].map((pair) => ({
    ...pair,
    ratio: getContrastRatio(pair.background, pair.foreground),
  }));
});

function contrastLevel(ratio: number | undefined, minimum: number) {
  if (ratio === undefined) {
    return "unknown";
  }
  if (ratio < minimum) {
    return "fail";
  }
  if (minimum === 4.5 && ratio >= 7) {
    return "aaa";
  }
  return "aa";
}
</script>

<template>
  <div>
    <div class="mb-2.5 flex flex-wrap items-center gap-2">
      <h3 class="text-foreground text-sm font-medium">
        {{ t("core.setting.ui_theme.editor.tokens.title") }}
      </h3>
      <span
        class="bg-surface-muted text-foreground-muted rounded-full px-1.5 py-0.5 text-[10px]"
      >
        {{
          t("core.setting.ui_theme.editor.tokens.changed", {
            count: props.changedCount,
          })
        }}
      </span>
      <span class="text-foreground-muted w-full text-xs sm:ml-auto sm:w-auto">
        {{ t("core.setting.ui_theme.editor.tokens.help") }}
      </span>
      <button
        type="button"
        class="text-foreground-muted hover:text-foreground text-[10px] underline underline-offset-2"
        @click="showAdvanced = !showAdvanced"
      >
        {{
          showAdvanced
            ? t("core.setting.ui_theme.editor.tokens.hide_advanced")
            : t("core.setting.ui_theme.editor.tokens.show_advanced")
        }}
      </button>
    </div>

    <div class="mb-3 flex flex-wrap items-center gap-2">
      <VTabbar
        :active-id="tokenMode"
        :items="tokenModeOptions"
        variant="outline"
        @update:active-id="
          emit('update:token-mode', $event as UIThemeTokenMode)
        "
      />
      <div class="w-full sm:ml-auto sm:w-52">
        <SearchInput
          :model-value="search"
          sync
          :placeholder="t('core.setting.ui_theme.editor.tokens.search')"
          @update:model-value="emit('update:search', $event)"
        />
      </div>
    </div>

    <div class="border-border rounded-base overflow-hidden border">
      <div
        v-if="contrastPairs.length"
        class="border-border bg-surface-subtle/60 flex flex-wrap items-center gap-x-3 gap-y-1 border-b px-3 py-2"
      >
        <span class="text-foreground-muted text-[10px] font-medium">
          {{ t("core.setting.ui_theme.editor.tokens.contrast.title") }}
        </span>
        <span
          v-for="pair in contrastPairs"
          :key="pair.id"
          class="inline-flex items-center gap-1 text-[10px]"
        >
          <span class="text-foreground-subtle">{{ pair.label }}</span>
          <span class="text-foreground font-mono">
            {{ pair.ratio === undefined ? "—" : pair.ratio.toFixed(2) }}
          </span>
          <span
            class="rounded-full px-1 py-0.5 font-medium"
            :class="
              contrastLevel(pair.ratio, pair.minimum) === 'fail'
                ? 'bg-danger/10 text-danger'
                : 'bg-success/10 text-success'
            "
          >
            {{
              pair.ratio === undefined
                ? "—"
                : t(
                    `core.setting.ui_theme.editor.tokens.contrast.${contrastLevel(
                      pair.ratio,
                      pair.minimum
                    )}`
                  )
            }}
          </span>
        </span>
      </div>
      <div
        v-for="group in visibleGroups"
        :key="group.id"
        class="border-border border-b last:border-b-0"
      >
        <button
          type="button"
          class="bg-surface-subtle/60 flex w-full items-center gap-2 px-3 py-2 text-left transition-colors"
          @click="emit('toggle-group', group.id)"
        >
          <span class="text-foreground text-xs font-semibold">
            {{ t(group.labelKey) }}
          </span>
          <span class="text-foreground-subtle text-[10px]">
            {{ group.tokens.length }}
          </span>
          <span class="text-foreground-subtle ml-auto text-xs">
            {{ isGroupOpen(group.id) ? "−" : "+" }}
          </span>
        </button>
        <div v-if="isGroupOpen(group.id)" class="bg-surface">
          <div class="px-3 pb-2">
            <div
              v-for="definition in group.tokens"
              :key="definition.token"
              class="border-border/70 grid grid-cols-[minmax(0,1fr)_28px_24px] items-center gap-x-2 gap-y-1.5 border-b py-1.5 last:border-b-0 sm:grid-cols-[minmax(0,1fr)_28px_minmax(0,1.15fr)_24px]"
            >
              <div class="col-start-1 row-start-1 min-w-0">
                <div class="text-foreground truncate text-xs">
                  {{ t(definition.labelKey) }}
                </div>
                <code class="text-foreground-subtle block truncate text-[10px]">
                  {{ definition.token }}
                </code>
              </div>
              <VPopover
                v-if="definition.type === 'color'"
                :offset="4"
                content-class="!p-0"
              >
                <button
                  type="button"
                  class="border-border relative h-6 w-6 overflow-hidden rounded-sm border"
                  :aria-label="t(definition.labelKey)"
                  :title="t('core.setting.ui_theme.editor.tokens.pick_color')"
                >
                  <span
                    class="absolute inset-0"
                    :style="[
                      currentModeVariables,
                      {
                        backgroundColor: `var(${definition.token})`,
                      },
                    ]"
                  />
                </button>
                <template #content>
                  <Sketch
                    :model-value="
                      resolveColorToHex(
                        values[tokenMode][definition.token] ?? '',
                        currentModeVariables,
                        tokenMode === 'dark' ? 'dark' : 'light'
                      )
                    "
                    @update:model-value="
                      emit('color-change', definition.token, $event)
                    "
                  />
                </template>
              </VPopover>
              <span v-else class="col-start-2 row-start-1" />
              <input
                :value="values[tokenMode][definition.token]"
                type="text"
                class="bg-surface border-border text-foreground focus:border-ring focus:ring-ring/30 col-span-3 row-start-2 h-7 w-full rounded-sm border border-solid px-2 font-mono text-[11px] outline-none focus:ring-2 sm:col-span-1 sm:col-start-3 sm:row-start-1"
                :aria-label="t(definition.labelKey)"
                @input="
                  emit(
                    'update-value',
                    tokenMode,
                    definition.token,
                    ($event.target as HTMLInputElement).value
                  )
                "
              />
              <button
                v-if="isChanged(tokenMode, definition.token)"
                type="button"
                class="text-foreground-subtle hover:text-foreground col-start-3 row-start-1 grid h-6 w-6 place-items-center rounded-sm sm:col-start-4"
                :title="t('core.setting.ui_theme.editor.tokens.revert')"
                @click="emit('revert', tokenMode, definition.token)"
              >
                <IconRefreshLine class="size-3.5" />
              </button>
              <span
                v-else
                class="col-start-3 row-start-1 m-auto h-1.5 w-1.5 rounded-full bg-transparent sm:col-start-4"
              />
            </div>
          </div>
        </div>
      </div>

      <div class="border-border border-b last:border-b-0">
        <div class="bg-surface-subtle/60 flex items-center gap-2 px-3 py-2">
          <span class="text-foreground text-xs font-semibold">
            {{ t("core.setting.ui_theme.token_groups.custom") }}
          </span>
          <VButton size="sm" variant="ghost" @click="emit('add-custom')">
            <template #icon>
              <IconAddCircle />
            </template>
            {{ t("core.setting.ui_theme.editor.tokens.add") }}
          </VButton>
        </div>
        <div v-if="customRows.length" class="bg-surface px-3 pt-1 pb-2">
          <div
            v-for="row in customRows"
            :key="row.id"
            class="grid grid-cols-[minmax(0,1fr)_24px] items-center gap-x-2 gap-y-1.5 py-1.5 sm:grid-cols-[minmax(0,1fr)_minmax(0,1.15fr)_24px]"
          >
            <input
              :value="row.key"
              type="text"
              class="bg-surface border-border text-foreground focus:border-ring focus:ring-ring/30 col-start-1 row-start-1 h-7 w-full rounded-sm border border-solid px-2 font-mono text-[11px] outline-none focus:ring-2"
              :aria-label="t('core.setting.ui_theme.editor.tokens.fields.key')"
              placeholder="--ui-*"
              @input="
                emit(
                  'update-custom',
                  row.id,
                  'key',
                  ($event.target as HTMLInputElement).value
                )
              "
            />
            <input
              :value="row.value"
              type="text"
              class="bg-surface border-border text-foreground focus:border-ring focus:ring-ring/30 col-span-2 row-start-2 h-7 w-full rounded-sm border border-solid px-2 font-mono text-[11px] outline-none focus:ring-2 sm:col-span-1 sm:col-start-2 sm:row-start-1"
              :aria-label="
                t('core.setting.ui_theme.editor.tokens.fields.value')
              "
              :placeholder="
                t('core.setting.ui_theme.editor.tokens.fields.value')
              "
              @input="
                emit(
                  'update-custom',
                  row.id,
                  'value',
                  ($event.target as HTMLInputElement).value
                )
              "
            />
            <button
              type="button"
              class="text-foreground-subtle hover:text-danger col-start-2 row-start-1 grid h-6 w-6 place-items-center rounded-sm sm:col-start-3"
              :aria-label="t('core.setting.ui_theme.editor.tokens.remove')"
              :title="t('core.setting.ui_theme.editor.tokens.remove')"
              @click="emit('remove-custom', row.id)"
            >
              <IconDeleteBin class="size-3.5" />
            </button>
          </div>
        </div>
        <p
          v-else
          class="text-foreground-muted bg-surface px-3 py-4 text-center text-xs"
        >
          {{ t("core.setting.ui_theme.editor.tokens.custom_empty") }}
        </p>
      </div>
    </div>
  </div>
</template>
