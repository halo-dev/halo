<script lang="ts" setup>
import {
  GetThumbnailByUriSizeEnum,
  type ListedPost,
} from "@halo-dev/api-client";
import { VEntityField } from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";

withDefaults(
  defineProps<{
    post: ListedPost;
  }>(),
  {}
);
</script>

<template>
  <VEntityField v-if="post.post.spec.cover">
    <template #description>
      <div class="relative aspect-[3/2] w-20 overflow-hidden rounded-md">
        <img
          class="absolute inset-0 size-full object-cover"
          :src="
            utils.attachment.getThumbnailUrl(
              post.post.spec.cover,
              GetThumbnailByUriSizeEnum.S
            )
          "
          @error="
            utils.attachment.handleThumbnailError($event, post.post.spec.cover)
          "
        />
      </div>
    </template>
  </VEntityField>
</template>
