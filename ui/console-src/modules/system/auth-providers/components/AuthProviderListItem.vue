<script lang="ts" setup>
import type { ListedAuthProvider } from "@halo-dev/api-client";
import { consoleApiClient } from "@halo-dev/api-client";
import {
  Dialog,
  IconList,
  IconSettings,
  Toast,
  VAvatar,
  VButton,
  VEntity,
  VEntityField,
  VSwitch,
} from "@halo-dev/components";
import { useI18n } from "vue-i18n";

const { t } = useI18n();

const props = defineProps<{
  authProvider: ListedAuthProvider;
}>();

const emit = defineEmits<{
  (event: "reload"): void;
}>();

const handleChangeStatus = async () => {
  Dialog.info({
    title: props.authProvider.enabled
      ? t("core.identity_authentication.operations.disable.title")
      : t("core.identity_authentication.operations.enable.title"),
    onConfirm: async () => {
      try {
        if (props.authProvider.enabled) {
          await consoleApiClient.auth.authProvider.disableAuthProvider({
            name: props.authProvider.name,
          });

          Toast.success(t("core.common.toast.inactive_success"));
        } else {
          await consoleApiClient.auth.authProvider.enableAuthProvider({
            name: props.authProvider.name,
          });
          Toast.success(t("core.common.toast.active_success"));
        }

        emit("reload");
      } catch (e) {
        console.error(e);
      }
    },
  });
};
</script>

<template>
  <VEntity>
    <template #prepend>
      <div
        class="drag-element bg-surface-muted hover:bg-surface-hover-strong absolute inset-y-0 left-0 hidden w-3.5 cursor-move items-center transition-all group-hover:flex! [@media(hover:none)]:flex!"
      >
        <IconList class="h-3.5 w-3.5" />
      </div>
    </template>
    <template #start>
      <VEntityField>
        <template #description>
          <VAvatar
            :alt="authProvider.displayName"
            :src="authProvider.logo"
            size="md"
          ></VAvatar>
        </template>
      </VEntityField>
      <VEntityField
        :title="
          $t(
            `core.identity_authentication.fields.display_name.${authProvider.name}`,
            authProvider.displayName
          )
        "
        :description="
          $t(
            `core.identity_authentication.fields.description.${authProvider.name}`,
            authProvider.description || ''
          )
        "
        :route="{
          name: 'AuthProviderDetail',
          params: { name: authProvider.name },
        }"
        width="27rem"
      >
      </VEntityField>
    </template>
    <template #end>
      <VEntityField>
        <template #description>
          <div class="flex items-center">
            <VSwitch
              v-tooltip="{
                disabled: !authProvider.privileged,
                content: $t(
                  'core.identity_authentication.operations.disable_privileged.tooltip'
                ),
              }"
              :model-value="authProvider.enabled"
              :disabled="authProvider.privileged"
              @click="handleChangeStatus"
            />
          </div>
        </template>
      </VEntityField>
      <VEntityField>
        <template #description>
          <VButton
            size="sm"
            variant="ghost"
            :label="$t('core.common.buttons.setting')"
            :route="{
              name: 'AuthProviderDetail',
              params: { name: authProvider.name },
            }"
          >
            <template #icon>
              <IconSettings />
            </template>
          </VButton>
        </template>
      </VEntityField>
    </template>
  </VEntity>
</template>
