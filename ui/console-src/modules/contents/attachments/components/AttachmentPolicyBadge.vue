<script lang="ts" setup>
import type { Policy } from "@halo-dev/api-client";
import { IconCheckboxCircle } from "@halo-dev/components";
import { computed } from "vue";
import { useFetchAttachmentPolicyTemplate } from "../composables/use-attachment-policy";

const props = withDefaults(
  defineProps<{
    policy?: Policy;
    isSelected?: boolean;
    features?: { checkIcon?: boolean };
  }>(),
  {
    policy: undefined,
    isSelected: false,
    features: () => {
      return {
        checkIcon: false,
      };
    },
  }
);

const { data: policyTemplates } = useFetchAttachmentPolicyTemplate();

const policyTemplate = computed(() => {
  return policyTemplates.value?.find(
    (template) => template.metadata.name === props.policy?.spec.templateName
  );
});
</script>

<template>
  <button
    type="button"
    class="border-border bg-surface text-foreground hover:bg-surface-hover-subtle inline-flex h-full w-full items-center gap-2 rounded-md border px-3 py-2.5 text-sm font-medium hover:shadow-xs"
    :class="{ '!bg-surface-selected shadow-xs': isSelected }"
  >
    <div class="inline-flex w-full flex-1 flex-col space-y-0.5 text-left">
      <slot name="text">
        <div>
          {{ policy?.spec.displayName }}
        </div>
        <div class="text-foreground-muted text-xs font-normal">
          {{ policyTemplate?.spec?.displayName || "--" }}
        </div>
      </slot>
    </div>

    <div class="flex-none">
      <IconCheckboxCircle
        v-if="isSelected && features.checkIcon"
        class="text-primary-strong"
      />
      <slot name="actions" />
    </div>
  </button>
</template>
