<script lang="ts" setup>
import type { Notification } from "@halo-dev/api-client";
import { VStatusDot } from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import sanitize from "sanitize-html";
import { computed } from "vue";

const props = withDefaults(
  defineProps<{
    notification: Notification;
    isSelected: boolean;
    isSelectMode?: boolean;
    isChecked?: boolean;
  }>(),
  {
    isSelectMode: false,
    isChecked: false,
  }
);

const emit = defineEmits<{
  read: [notification: Notification];
  delete: [notification: Notification];
  select: [notification: Notification, event: MouseEvent];
}>();

const content = computed(() => {
  // Clean html tags
  return sanitize(props.notification.spec?.htmlContent || "", {
    allowedTags: [],
    allowedAttributes: {},
  });
});
</script>
<template>
  <div
    class="group relative flex cursor-pointer flex-col gap-2 p-4"
    :class="{ 'bg-surface-selected': isSelected || isChecked }"
  >
    <div
      v-if="isSelected || isChecked"
      class="bg-primary absolute inset-y-0 left-0 w-0.5"
    ></div>
    <div class="flex items-center gap-2">
      <!-- Checkbox shown in batch select mode -->
      <div
        v-if="isSelectMode"
        class="flex h-4 w-4 flex-none items-center justify-center rounded-sm border transition-colors"
        :class="
          isChecked
            ? 'border-primary bg-primary'
            : 'border-border-strong bg-surface'
        "
      >
        <svg
          v-if="isChecked"
          class="text-primary-foreground h-3 w-3"
          viewBox="0 0 12 12"
          fill="none"
          xmlns="http://www.w3.org/2000/svg"
        >
          <path
            d="M2 6l3 3 5-5"
            stroke="currentColor"
            stroke-width="1.5"
            stroke-linecap="round"
            stroke-linejoin="round"
          />
        </svg>
      </div>
      <button
        type="button"
        class="flex min-w-0 flex-1 items-center justify-between rounded-xs text-left"
        :aria-current="!isSelectMode && isSelected ? 'true' : undefined"
        :aria-pressed="isSelectMode ? isChecked : undefined"
        @click.stop="emit('select', notification, $event)"
      >
        <div
          class="truncate text-sm"
          :class="{ 'font-semibold': notification.spec?.unread }"
        >
          {{ notification.spec?.title }}
        </div>
        <VStatusDot
          v-if="notification.metadata.deletionTimestamp"
          :label="$t('core.common.status.deleting')"
          color="warning"
          animate
        />
      </button>
    </div>
    <div
      v-if="notification.spec?.htmlContent"
      class="text-foreground-secondary line-clamp-1 text-xs"
    >
      {{ content }}
    </div>
    <div class="flex h-6 items-end justify-between">
      <div class="text-foreground-muted text-xs">
        {{ utils.date.timeAgo(notification.metadata.creationTimestamp) }}
      </div>
      <!-- Action buttons: hidden in batch select mode -->
      <div
        v-if="!isSelectMode"
        class="pointer-events-none space-x-2 opacity-0 transition-opacity group-focus-within:pointer-events-auto group-focus-within:opacity-100 group-hover:pointer-events-auto group-hover:opacity-100"
      >
        <button
          v-if="notification.spec?.unread"
          class="text-foreground-secondary hover:text-foreground rounded-xs text-sm"
          type="button"
          @click.stop="emit('read', notification)"
        >
          {{ $t("core.uc_notification.operations.mark_as_read.button") }}
        </button>
        <button
          class="text-danger-strong hover:text-danger rounded-xs text-sm"
          type="button"
          @click.stop="emit('delete', notification)"
        >
          {{ $t("core.common.buttons.delete") }}
        </button>
      </div>
    </div>
  </div>
</template>
