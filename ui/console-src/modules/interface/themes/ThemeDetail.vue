<script lang="ts" setup>
import type { Theme } from "@halo-dev/api-client";
import { consoleApiClient } from "@halo-dev/api-client";
import {
  Dialog,
  IconMore,
  IconPages,
  Toast,
  VAvatar,
  VButton,
  VDescription,
  VDescriptionItem,
  VDropdown,
  VDropdownDivider,
  VDropdownItem,
  VStatusDot,
  VTag,
} from "@halo-dev/components";
import type { Ref } from "vue";
import { computed, inject, ref } from "vue";
import { useI18n } from "vue-i18n";
import { useRoute, useRouter } from "vue-router";
import { useThemeConfigFile, useThemeLifeCycle } from "./composables/use-theme";
import {
  getPageLayout,
  getPageLayoutDescriptionKey,
  getPageLayoutDiagnostic,
  getPageLayoutDotColor,
  getPageLayoutLabelKey,
} from "./utils/page-layout";
import { useThemeVisualDetail } from "./visual/use-theme-visual-detail";

const { t } = useI18n();
const route = useRoute();
const router = useRouter();

const selectedTheme = inject<Ref<Theme | undefined>>("selectedTheme", ref());
const themesModal = inject<Ref<boolean>>("themesModal");

const {
  isActivated,
  isActivationKnown,
  getFailedMessage,
  handleResetSettingConfig,
} = useThemeLifeCycle(selectedTheme);

const pageLayout = computed(() => getPageLayout(selectedTheme.value));
const pageLayoutLabelKey = computed(() =>
  getPageLayoutLabelKey(pageLayout.value?.state)
);
const pageLayoutDescriptionKey = computed(() =>
  getPageLayoutDescriptionKey(pageLayout.value?.state)
);
const pageLayoutDotColor = computed(() =>
  getPageLayoutDotColor(pageLayout.value?.state)
);
const pageLayoutDiagnostic = computed(() =>
  getPageLayoutDiagnostic(pageLayout.value)
);
const { hasVisual } = useThemeVisualDetail(
  computed(() => selectedTheme?.value?.metadata.name)
);

async function handleClearCache() {
  Dialog.warning({
    title: t("core.theme.operations.clear_templates_cache.title"),
    description: t("core.theme.operations.clear_templates_cache.description"),
    async onConfirm() {
      if (!selectedTheme.value) {
        console.error("No selected or activated theme");
        return;
      }

      await consoleApiClient.theme.theme.invalidateCache({
        name: selectedTheme.value?.metadata.name,
      });

      Toast.success(t("core.common.toast.operation_success"));
    },
  });
}

const handleReloadTheme = async () => {
  Dialog.warning({
    title: t("core.theme.operations.reload.title"),
    description: t("core.theme.operations.reload.description"),
    onConfirm: async () => {
      try {
        if (!selectedTheme?.value) {
          return;
        }

        await consoleApiClient.theme.theme.reload({
          name: selectedTheme.value.metadata.name as string,
        });

        Toast.success(t("core.theme.operations.reload.toast_success"));

        window.location.reload();
      } catch (e) {
        console.error("Failed to reload theme setting", e);
      }
    },
  });
};

const { handleExportThemeConfiguration, openSelectImportFileDialog } =
  useThemeConfigFile(selectedTheme);
</script>

<template>
  <div class="rounded-b-base overflow-hidden">
    <div class="bg-surface px-4 py-4">
      <div class="flex items-center justify-between">
        <div class="flex flex-row items-center gap-3">
          <VAvatar
            :key="selectedTheme?.metadata.name"
            :alt="selectedTheme?.spec.displayName"
            :src="selectedTheme?.spec.logo"
            size="lg"
          />
          <div>
            <h3 class="text-foreground text-lg leading-6 font-medium">
              {{ selectedTheme?.spec.displayName }}
            </h3>
            <p class="mt-1 flex max-w-2xl items-center gap-2">
              <span class="text-foreground-muted text-sm">
                {{ selectedTheme?.spec.version }}
              </span>
              <VTag v-if="isActivationKnown">
                {{
                  isActivated
                    ? t("core.common.status.activated")
                    : t("core.common.status.not_activated")
                }}
              </VTag>
              <VStatusDot
                v-if="getFailedMessage()"
                :label="getFailedMessage()"
                color="warning"
                animate
              />
            </p>
          </div>
        </div>
        <div class="flex items-center gap-1">
          <VButton
            v-if="hasVisual"
            v-permission="['system:themes:view']"
            size="sm"
            @click="
              router.push({
                name: 'ThemeVisualEditor',
                query: route.query,
              })
            "
          >
            <template #icon>
              <IconPages />
            </template>
            {{ $t("core.theme.visual.open") }}
          </VButton>
          <VDropdown>
            <VButton
              v-permission="['system:themes:manage']"
              :label="$t('core.common.buttons.more')"
              size="sm"
              variant="ghost"
            >
              <template #icon>
                <IconMore />
              </template>
            </VButton>
            <template #popper>
              <VDropdownItem @click="themesModal = true">
                {{ $t("core.common.buttons.upgrade") }}
              </VDropdownItem>
              <VDropdownItem @click="handleExportThemeConfiguration">
                {{ $t("core.theme.operations.export_configuration.button") }}
              </VDropdownItem>
              <VDropdownItem @click="openSelectImportFileDialog()">
                {{ $t("core.theme.operations.import_configuration.button") }}
              </VDropdownItem>
              <VDropdownDivider />
              <VDropdownItem type="danger" @click="handleReloadTheme">
                {{ $t("core.theme.operations.reload.button") }}
              </VDropdownItem>
              <VDropdownItem type="danger" @click="handleClearCache">
                {{ $t("core.theme.operations.clear_templates_cache.button") }}
              </VDropdownItem>
              <VDropdownItem type="danger" @click="handleResetSettingConfig">
                {{ $t("core.common.buttons.reset") }}
              </VDropdownItem>
            </template>
          </VDropdown>
        </div>
      </div>
    </div>
    <div class="border-border border-t">
      <VDescription>
        <VDescriptionItem label="ID" :content="selectedTheme?.metadata.name" />
        <VDescriptionItem
          :label="$t('core.theme.detail.fields.description')"
          :content="
            selectedTheme?.spec.description || $t('core.common.text.none')
          "
        ></VDescriptionItem>
        <VDescriptionItem :label="$t('core.theme.detail.fields.author')">
          <a
            v-if="selectedTheme?.spec.author"
            :href="selectedTheme.spec.author.website || '#'"
            class="hover:text-foreground-secondary rounded-xs"
            target="_blank"
          >
            {{ selectedTheme.spec.author.name }}
          </a>
          <span v-else>
            {{ $t("core.common.text.none") }}
          </span>
        </VDescriptionItem>
        <VDescriptionItem
          :label="$t('core.theme.detail.fields.version')"
          :content="selectedTheme?.spec.version"
        />
        <VDescriptionItem
          :label="$t('core.theme.detail.fields.requires')"
          :content="selectedTheme?.spec.requires"
        />
        <VDescriptionItem :label="$t('core.theme.detail.fields.homepage')">
          <a
            v-if="selectedTheme?.spec.homepage"
            :href="selectedTheme.spec.homepage"
            class="hover:text-foreground-secondary rounded-xs"
            target="_blank"
          >
            {{ selectedTheme.spec.homepage }}
          </a>
          <span v-else>
            {{ $t("core.common.text.none") }}
          </span>
        </VDescriptionItem>
        <VDescriptionItem :label="$t('core.theme.detail.fields.repo')">
          <a
            v-if="selectedTheme?.spec.repo"
            :href="selectedTheme.spec.repo"
            class="hover:text-foreground-secondary rounded-xs"
            target="_blank"
          >
            {{ selectedTheme.spec.repo }}
          </a>
          <span v-else>
            {{ $t("core.common.text.none") }}
          </span>
        </VDescriptionItem>
        <VDescriptionItem :label="$t('core.theme.detail.fields.issues')">
          <a
            v-if="selectedTheme?.spec.issues"
            :href="selectedTheme.spec.issues"
            class="hover:text-foreground-secondary rounded-xs"
            target="_blank"
          >
            {{ selectedTheme.spec.issues }}
          </a>
          <span v-else>
            {{ $t("core.common.text.none") }}
          </span>
        </VDescriptionItem>
        <VDescriptionItem :label="$t('core.theme.detail.fields.license')">
          <ul
            v-if="
              selectedTheme?.spec.license && selectedTheme?.spec.license.length
            "
            class="list-inside"
            :class="{ 'list-disc': selectedTheme?.spec.license.length > 1 }"
          >
            <li
              v-for="(license, index) in selectedTheme.spec.license"
              :key="index"
            >
              <a
                v-if="license.url"
                :href="license.url"
                class="rounded-xs"
                target="_blank"
              >
                {{ license.name }}
              </a>
              <span v-else>
                {{ license.name }}
              </span>
            </li>
          </ul>
          <span v-else>
            {{ $t("core.common.text.none") }}
          </span>
        </VDescriptionItem>
        <VDescriptionItem
          :label="$t('core.theme.detail.fields.storage_location')"
          :content="selectedTheme?.status?.location"
        />
        <VDescriptionItem :label="$t('core.theme.detail.fields.page_layout')">
          <div v-if="pageLayout?.state" class="space-y-1">
            <div class="flex items-center gap-2">
              <VStatusDot :color="pageLayoutDotColor" />
              <span>{{ $t(pageLayoutLabelKey) }}</span>
            </div>
            <p class="text-foreground-muted text-xs">
              {{ $t(pageLayoutDescriptionKey) }}
            </p>
            <p
              v-if="pageLayoutDiagnostic"
              class="text-foreground-muted text-xs break-all"
            >
              {{ pageLayoutDiagnostic }}
            </p>
          </div>
          <span v-else>
            {{ $t("core.common.text.none") }}
          </span>
        </VDescriptionItem>
      </VDescription>
    </div>
  </div>
</template>
