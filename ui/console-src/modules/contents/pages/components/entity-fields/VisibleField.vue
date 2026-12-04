<script lang="ts" setup>
import type { ListedSinglePage, SinglePage } from "@halo-dev/api-client";
import { coreApiClient } from "@halo-dev/api-client";
import {
  IconEye,
  IconEyeOff,
  Toast,
  VButton,
  VEntityField,
} from "@halo-dev/components";
import { useMutation, useQueryClient } from "@tanstack/vue-query";
import { useI18n } from "vue-i18n";

const queryClient = useQueryClient();
const { t } = useI18n();

withDefaults(
  defineProps<{
    singlePage: ListedSinglePage;
  }>(),
  {}
);

const { mutate: changeVisibleMutation } = useMutation({
  mutationFn: async (singlePage: SinglePage) => {
    return await coreApiClient.content.singlePage.patchSinglePage({
      name: singlePage.metadata.name,
      jsonPatchInner: [
        {
          op: "add",
          path: "/spec/visible",
          value: singlePage.spec.visible === "PRIVATE" ? "PUBLIC" : "PRIVATE",
        },
      ],
    });
  },
  retry: 3,
  onSuccess: () => {
    Toast.success(t("core.common.toast.operation_success"));
    queryClient.invalidateQueries({ queryKey: ["singlePages"] });
  },
  onError: () => {
    Toast.error(t("core.common.toast.operation_failed"));
  },
});
</script>

<template>
  <VEntityField>
    <template #description>
      <VButton
        :label="
          singlePage.page.spec.visible === 'PUBLIC'
            ? $t('core.common.buttons.make_private')
            : $t('core.common.buttons.make_public')
        "
        size="xs"
        variant="ghost"
        shape="circle"
        @click="changeVisibleMutation(singlePage.page)"
      >
        <template #icon>
          <IconEye v-if="singlePage.page.spec.visible === 'PUBLIC'" />
          <IconEyeOff v-else />
        </template>
      </VButton>
    </template>
  </VEntityField>
</template>
