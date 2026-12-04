<script lang="ts" setup>
import type { TotpRequest } from "@halo-dev/api-client";
import { ucApiClient } from "@halo-dev/api-client";
import {
  Toast,
  VAccordion,
  VAccordionItem,
  VAlert,
  VButton,
  VModal,
  VSpace,
} from "@halo-dev/components";
import { useMutation, useQuery, useQueryClient } from "@tanstack/vue-query";
import { useQRCode } from "@vueuse/integrations/useQRCode";
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";

const props = defineProps<{
  totpConfigured?: boolean;
}>();

const queryClient = useQueryClient();
const { t } = useI18n();

const emit = defineEmits<{
  (event: "close"): void;
}>();

const modal = ref<InstanceType<typeof VModal> | null>(null);

const { data } = useQuery({
  queryKey: ["totp-auth-link"],
  queryFn: async () => {
    const { data } = await ucApiClient.security.twoFactor.getTotpAuthLink();
    return data;
  },
});

const qrcode = useQRCode(computed(() => data.value?.authLink || ""));

const { mutate, isLoading } = useMutation({
  mutationKey: ["configure-totp"],
  mutationFn: async ({ totpRequest }: { totpRequest: TotpRequest }) => {
    await ucApiClient.security.twoFactor.configurerTotp({
      totpRequest: totpRequest,
    });
  },
  onSuccess() {
    Toast.success(t("core.common.toast.save_success"));
    queryClient.invalidateQueries({ queryKey: ["two-factor-settings"] });
    modal.value?.close();
  },
});

function onSubmit(data: TotpRequest) {
  mutate({ totpRequest: data });
}
</script>

<template>
  <VModal
    ref="modal"
    :width="500"
    :centered="false"
    :title="$t('core.uc_profile.2fa.methods.totp.operations.configure.title')"
    @close="emit('close')"
  >
    <div>
      <VAlert
        :title="$t('core.common.text.tip')"
        :description="
          $t('core.uc_profile.2fa.methods.totp.operations.configure.tips')
        "
        color="warning"
        :closable="false"
      ></VAlert>
      <div class="border-border text-foreground my-4 space-y-3 border-b pb-4">
        <div class="text-sm font-semibold">
          {{
            $t(
              "core.uc_profile.2fa.methods.totp.operations.configure.fields.qrcode.label"
            )
          }}
        </div>
        <img :src="qrcode" class="rounded-base border-border border" />
        <VAccordion type="single" collapsible variant="plain">
          <VAccordionItem
            value="manual"
            header-as="div"
            :title="
              $t(
                'core.uc_profile.2fa.methods.totp.operations.configure.fields.manual.label'
              )
            "
            trigger-class="select-none !py-0"
            content-class="!pb-0"
          >
            <div class="rounded-base border-border mt-3 border p-2">
              <span class="text-foreground-secondary text-sm">
                {{
                  $t(
                    "core.uc_profile.2fa.methods.totp.operations.configure.fields.manual.help"
                  )
                }}
              </span>
              <div class="mt-2">
                <code
                  class="bg-surface-muted text-foreground rounded-sm p-1 text-xs select-all"
                >
                  {{ data?.rawSecret }}
                </code>
              </div>
            </div>
          </VAccordionItem>
        </VAccordion>
      </div>
      <FormKit id="totp-form" type="form" name="totp-form" @submit="onSubmit">
        <FormKit
          v-if="props.totpConfigured"
          type="number"
          name="currentTotpCode"
          :label="
            $t(
              'core.uc_profile.2fa.methods.totp.operations.configure.fields.current_code.label'
            )
          "
          validation="required"
          :help="
            $t(
              'core.uc_profile.2fa.methods.totp.operations.configure.fields.current_code.help'
            )
          "
        ></FormKit>
        <FormKit
          type="number"
          name="code"
          :label="
            $t(
              'core.uc_profile.2fa.methods.totp.operations.configure.fields.code.label'
            )
          "
          validation="required"
          :help="
            $t(
              'core.uc_profile.2fa.methods.totp.operations.configure.fields.code.help'
            )
          "
        ></FormKit>
        <FormKit
          type="password"
          :label="
            $t(
              'core.uc_profile.2fa.methods.totp.operations.configure.fields.password.label'
            )
          "
          validation="required"
          name="password"
          :help="
            $t(
              'core.uc_profile.2fa.methods.totp.operations.configure.fields.password.help'
            )
          "
          autocomplete="current-password"
        ></FormKit>
        <FormKit
          :model-value="data?.rawSecret"
          type="hidden"
          name="secret"
        ></FormKit>
      </FormKit>
    </div>
    <template #footer>
      <VSpace>
        <VButton
          :loading="isLoading"
          color="primary"
          @click="$formkit.submit('totp-form')"
        >
          {{ $t("core.common.buttons.save") }}
        </VButton>
        <VButton @click="modal?.close()">
          {{ $t("core.common.buttons.close") }}
        </VButton>
      </VSpace>
    </template>
  </VModal>
</template>
