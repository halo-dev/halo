<script lang="ts" setup>
import type { Tag } from "@halo-dev/api-client";
import {
  IconExternalLinkLine,
  VDropdownItem,
  VEntity,
  VEntityField,
  VSpace,
  VStatusDot,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import PostTag from "./PostTag.vue";

withDefaults(
  defineProps<{
    tag: Tag;
    isSelected?: boolean;
  }>(),
  { isSelected: false }
);

const emit = defineEmits<{
  (event: "editing", tag: Tag): void;
  (event: "delete", tag: Tag): void;
}>();
</script>
<template>
  <VEntity :is-selected="isSelected">
    <template #checkbox>
      <HasPermission :permissions="['system:posts:manage']">
        <slot name="checkbox" />
      </HasPermission>
    </template>

    <template #start>
      <VEntityField>
        <template #title>
          <PostTag :tag="tag" />
        </template>
        <template #description>
          <VSpace>
            <div
              v-if="tag.status?.permalink"
              :title="tag.status?.permalink"
              target="_blank"
              class="text-foreground-muted group-hover:text-foreground truncate text-xs"
            >
              {{ tag.status.permalink }}
            </div>
            <a
              target="_blank"
              :href="tag.status?.permalink"
              :aria-label="$t('core.common.buttons.open_in_new_window')"
              class="focus-visible:ring-ring text-foreground-muted hover:text-foreground rounded-sm opacity-0 transition-all group-focus-within:opacity-100 group-hover:opacity-100 focus-visible:opacity-100 focus-visible:ring-2 focus-visible:outline-hidden"
            >
              <IconExternalLinkLine aria-hidden="true" class="h-3.5 w-3.5" />
            </a>
          </VSpace>
        </template>
      </VEntityField>
    </template>
    <template #end>
      <VEntityField v-if="tag.metadata.deletionTimestamp">
        <template #description>
          <VStatusDot
            :label="$t('core.common.status.deleting')"
            state="warning"
            animate
          />
        </template>
      </VEntityField>
      <VEntityField
        :description="
          $t('core.common.fields.post_count', {
            count: tag.status?.postCount || 0,
          })
        "
      />
      <VEntityField>
        <template #description>
          <span class="text-foreground-muted truncate text-xs tabular-nums">
            {{ utils.date.format(tag.metadata.creationTimestamp) }}
          </span>
        </template>
      </VEntityField>
    </template>
    <template #dropdownItems>
      <HasPermission :permissions="['system:posts:manage']">
        <VDropdownItem @click="emit('editing', tag)">
          {{ $t("core.common.buttons.edit") }}
        </VDropdownItem>
        <VDropdownItem type="danger" @click="emit('delete', tag)">
          {{ $t("core.common.buttons.delete") }}
        </VDropdownItem>
      </HasPermission>
    </template>
  </VEntity>
</template>
