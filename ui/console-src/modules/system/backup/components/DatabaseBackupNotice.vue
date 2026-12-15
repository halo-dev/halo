<script lang="ts" setup>
import { VAlert } from "@halo-dev/components";

withDefaults(
  defineProps<{
    compact?: boolean;
    hideTitle?: boolean;
  }>(),
  {
    compact: false,
    hideTitle: false,
  }
);
</script>

<template>
  <VAlert
    color="warning"
    :closable="false"
    :title="compact || hideTitle ? '' : $t('core.backup.notice.database.title')"
  >
    <template #description>
      <template v-if="compact">
        {{ $t("core.backup.notice.database.create") }}
      </template>
      <template v-else>
        <p>{{ $t("core.backup.notice.database.scope") }}</p>
        <p class="text-foreground mt-1">
          {{ $t("core.backup.notice.database.action") }}
        </p>
      </template>
    </template>
  </VAlert>
</template>
