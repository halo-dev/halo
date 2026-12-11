<script lang="ts" setup>
import { VStatusDot } from "@halo-dev/components";
import { computed } from "vue";
import { useI18n } from "vue-i18n";

const props = withDefaults(
  defineProps<{
    enabled: boolean;
    enabledText?: string;
    disabledText?: string;
  }>(),
  {
    enabledText: undefined,
    disabledText: undefined,
  }
);

const { t } = useI18n();

const text = computed(() => {
  if (props.enabled) {
    return props.enabledText ?? t("core.setting.summary.enabled");
  }
  return props.disabledText ?? t("core.setting.summary.disabled");
});
</script>

<template>
  <VStatusDot :state="enabled ? 'success' : 'default'">
    <template #text>
      <span
        class="text-sm"
        :class="
          enabled
            ? 'text-foreground font-medium'
            : 'text-foreground-muted font-normal'
        "
      >
        {{ text }}
      </span>
    </template>
  </VStatusDot>
</template>
