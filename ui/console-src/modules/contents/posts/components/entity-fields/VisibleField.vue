<script lang="ts" setup>
import type { ListedPost, Post } from "@halo-dev/api-client";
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
    post: ListedPost;
  }>(),
  {}
);

const { mutate: changeVisibleMutation } = useMutation({
  mutationFn: async (post: Post) => {
    return await coreApiClient.content.post.patchPost({
      name: post.metadata.name,
      jsonPatchInner: [
        {
          op: "add",
          path: "/spec/visible",
          value: post.spec.visible === "PRIVATE" ? "PUBLIC" : "PRIVATE",
        },
      ],
    });
  },
  retry: 3,
  onSuccess: () => {
    Toast.success(t("core.common.toast.operation_success"));
    queryClient.invalidateQueries({ queryKey: ["posts"] });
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
          post.post.spec.visible === 'PUBLIC'
            ? $t('core.common.buttons.make_private')
            : $t('core.common.buttons.make_public')
        "
        size="xs"
        variant="ghost"
        shape="circle"
        @click="changeVisibleMutation(post.post)"
      >
        <template #icon>
          <IconEye v-if="post.post.spec.visible === 'PUBLIC'" />
          <IconEyeOff v-else />
        </template>
      </VButton>
    </template>
  </VEntityField>
</template>
