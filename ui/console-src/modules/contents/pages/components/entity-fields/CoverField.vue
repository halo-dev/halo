<script lang="ts" setup>
import {
  GetThumbnailByUriSizeEnum,
  type ListedSinglePage,
} from "@halo-dev/api-client";
import { VEntityField } from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";

withDefaults(
  defineProps<{
    singlePage: ListedSinglePage;
  }>(),
  {}
);
</script>

<template>
  <VEntityField v-if="singlePage.page.spec.cover">
    <template #description>
      <div class="relative aspect-[3/2] w-20 overflow-hidden rounded-md">
        <img
          class="absolute inset-0 size-full object-cover"
          :src="
            utils.attachment.getThumbnailUrl(
              singlePage.page.spec.cover,
              GetThumbnailByUriSizeEnum.S
            )
          "
          @error="
            utils.attachment.handleThumbnailError(
              $event,
              singlePage.page.spec.cover
            )
          "
        />
      </div>
    </template>
  </VEntityField>
</template>
