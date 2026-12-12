<script lang="ts" setup>
import type { Theme } from "@halo-dev/api-client";
import { consoleApiClient } from "@halo-dev/api-client";
import {
  Dialog,
  IconExternalLinkLine,
  IconMore,
  Toast,
  VAvatar,
  VButton,
  VCard,
  VDropdown,
  VDropdownDivider,
  VDropdownItem,
  VStatusDot,
  VTag,
} from "@halo-dev/components";
import type { Ref } from "vue";
import { computed, inject, ref } from "vue";
import { useI18n } from "vue-i18n";
import ThemeCapabilitiesCard from "./components/detail/ThemeCapabilitiesCard.vue";
import { useThemeConfigFile, useThemeLifeCycle } from "./composables/use-theme";

const { t } = useI18n();

const selectedTheme = inject<Ref<Theme | undefined>>("selectedTheme", ref());
const themesModal = inject<Ref<boolean>>("themesModal");

const {
  isActivated,
  isActivationKnown,
  getFailedMessage,
  handleResetSettingConfig,
} = useThemeLifeCycle(selectedTheme);

const failedMessage = computed(() => getFailedMessage());

const licenses = computed(() => selectedTheme.value?.spec.license ?? []);

const externalLinks = computed(() => {
  const spec = selectedTheme.value?.spec;
  if (!spec) {
    return [];
  }

  const links: { key: string; labelKey: string; href: string }[] = [];

  if (spec.homepage) {
    links.push({
      key: "homepage",
      labelKey: /* @x18n-key */ "core.theme.detail.fields.homepage",
      href: spec.homepage,
    });
  }
  if (spec.repo) {
    links.push({
      key: "repo",
      labelKey: /* @x18n-key */ "core.theme.detail.fields.repo",
      href: spec.repo,
    });
  }
  if (spec.issues) {
    links.push({
      key: "issues",
      labelKey: /* @x18n-key */ "core.theme.detail.fields.issues",
      href: spec.issues,
    });
  }

  return links;
});

const hasHeroMeta = computed(() => {
  const hasAuthor = Boolean(selectedTheme.value?.spec.author?.name);
  const hasLicenses = licenses.value.length > 0;
  const hasLinks = externalLinks.value.length > 0;
  return hasAuthor || hasLicenses || hasLinks;
});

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
        name: selectedTheme.value.metadata.name,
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
        if (!selectedTheme.value) {
          return;
        }

        await consoleApiClient.theme.theme.reload({
          name: selectedTheme.value.metadata.name,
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
  <div class="flex flex-col gap-4">
    <VCard flush overflow="visible">
      <div class="bg-surface px-4 py-4 sm:px-5">
        <div class="flex items-start justify-between gap-4">
          <div class="flex min-w-0 flex-row items-start gap-3.5">
            <VAvatar
              :key="selectedTheme?.metadata.name"
              :alt="selectedTheme?.spec.displayName"
              :src="selectedTheme?.spec.logo"
              size="lg"
              class="shrink-0"
            />
            <div class="min-w-0">
              <div class="flex flex-wrap items-center gap-2">
                <h3
                  class="text-foreground text-lg leading-6 font-medium break-words"
                >
                  {{ selectedTheme?.spec.displayName }}
                </h3>
                <span
                  v-if="selectedTheme?.spec.version"
                  :title="$t('core.theme.detail.fields.version')"
                  class="border-border bg-surface-muted text-foreground-secondary rounded-sm border px-1.5 py-0.5 font-mono text-xs"
                >
                  {{ selectedTheme.spec.version }}
                </span>
                <VTag
                  v-if="isActivationKnown"
                  :color="isActivated ? 'primary' : 'neutral'"
                  variant="soft"
                  rounded
                  dot
                  size="sm"
                >
                  {{
                    isActivated
                      ? t("core.common.status.activated")
                      : t("core.common.status.not_activated")
                  }}
                </VTag>
                <VStatusDot
                  v-if="failedMessage"
                  :label="failedMessage"
                  state="warning"
                  animate
                />
              </div>

              <p
                v-if="selectedTheme?.spec.description"
                class="text-foreground-secondary mt-1.5 max-w-3xl text-sm break-words"
              >
                {{ selectedTheme.spec.description }}
              </p>

              <div
                v-if="hasHeroMeta"
                class="mt-3 flex flex-wrap items-center gap-2"
              >
                <template v-if="selectedTheme?.spec.author?.name">
                  <a
                    v-if="selectedTheme.spec.author.website"
                    :href="selectedTheme.spec.author.website"
                    target="_blank"
                    rel="noopener noreferrer"
                    class="border-border bg-surface-subtle text-foreground-secondary hover:border-border-strong hover:bg-surface-hover hover:text-foreground inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-xs transition-colors"
                  >
                    <span class="text-foreground-muted">
                      {{ $t("core.theme.detail.fields.author") }}
                    </span>
                    <span class="text-foreground font-medium">
                      {{ selectedTheme.spec.author.name }}
                    </span>
                    <IconExternalLinkLine class="size-3" aria-hidden="true" />
                  </a>
                  <span
                    v-else
                    class="border-border bg-surface-subtle text-foreground-secondary inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-xs"
                  >
                    <span class="text-foreground-muted">
                      {{ $t("core.theme.detail.fields.author") }}
                    </span>
                    <span class="text-foreground font-medium">
                      {{ selectedTheme.spec.author.name }}
                    </span>
                  </span>
                </template>

                <template
                  v-for="(license, index) in licenses"
                  :key="`${license.name}-${index}`"
                >
                  <a
                    v-if="license.url"
                    :href="license.url"
                    target="_blank"
                    rel="noopener noreferrer"
                    :title="$t('core.theme.detail.fields.license')"
                    class="border-border bg-surface-subtle text-foreground-secondary hover:border-border-strong hover:bg-surface-hover hover:text-foreground inline-flex items-center gap-1 rounded-full border px-2.5 py-0.5 text-xs transition-colors"
                  >
                    <span>{{ license.name }}</span>
                    <IconExternalLinkLine class="size-3" aria-hidden="true" />
                  </a>
                  <span
                    v-else
                    :title="$t('core.theme.detail.fields.license')"
                    class="border-border bg-surface-subtle text-foreground-secondary inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs"
                  >
                    {{ license.name }}
                  </span>
                </template>

                <a
                  v-for="link in externalLinks"
                  :key="link.key"
                  :href="link.href"
                  target="_blank"
                  rel="noopener noreferrer"
                  class="border-border bg-surface-subtle text-foreground-secondary hover:border-border-strong hover:bg-surface-hover hover:text-foreground inline-flex items-center gap-1 rounded-full border px-2.5 py-0.5 text-xs transition-colors"
                >
                  <span>{{ $t(link.labelKey) }}</span>
                  <IconExternalLinkLine class="size-3" aria-hidden="true" />
                </a>
              </div>
            </div>
          </div>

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
    </VCard>

    <div class="grid items-start gap-4 lg:grid-cols-[minmax(0,1fr)_300px]">
      <ThemeCapabilitiesCard :theme="selectedTheme" />

      <VCard
        flush
        :title="$t('core.theme.detail.metadata.title')"
        class="lg:sticky lg:top-4"
      >
        <dl class="divide-border divide-y">
          <div class="space-y-1 px-4 py-3">
            <dt class="text-foreground-muted text-xs font-medium">ID</dt>
            <dd class="text-foreground font-mono text-xs break-all">
              {{ selectedTheme?.metadata.name || $t("core.common.text.none") }}
            </dd>
          </div>
          <div class="space-y-1 px-4 py-3">
            <dt class="text-foreground-muted text-xs font-medium">
              {{ $t("core.theme.detail.fields.requires") }}
            </dt>
            <dd class="text-foreground font-mono text-xs break-all">
              {{ selectedTheme?.spec.requires || $t("core.common.text.none") }}
            </dd>
          </div>
          <div class="space-y-1 px-4 py-3">
            <dt class="text-foreground-muted text-xs font-medium">
              {{ $t("core.theme.detail.fields.storage_location") }}
            </dt>
            <dd class="text-foreground-secondary font-mono text-xs break-all">
              {{
                selectedTheme?.status?.location || $t("core.common.text.none")
              }}
            </dd>
          </div>
        </dl>
      </VCard>
    </div>
  </div>
</template>
