<script lang="ts" setup>
import type { ButtonColor, ButtonVariant } from "@halo-dev/components";
import { VButton } from "@halo-dev/components";
import { useMagicKeys } from "@vueuse/core";
import { computed, useAttrs, watchEffect } from "vue";
import { useI18n } from "vue-i18n";
import { isMac } from "@/utils/device";

const { t } = useI18n();

const props = withDefaults(
  defineProps<{
    text?: string;
    color?: ButtonColor;
    variant?: ButtonVariant;
  }>(),
  {
    text: "提交",
    color: "primary",
    variant: "solid",
  }
);

const emit = defineEmits<{
  (event: "submit"): void;
}>();

const attrs = useAttrs();

const buttonText = computed(() => {
  return t("core.components.submit_button.computed_text", {
    text: props.text,
    shortcut: `${isMac ? "⌘" : "Ctrl"} + ↵`,
  });
});

const { Command_Enter, Ctrl_Enter } = useMagicKeys();

watchEffect(() => {
  if (Command_Enter.value || Ctrl_Enter.value) {
    emit("submit");
  }
});
</script>

<template>
  <VButton
    v-bind="attrs"
    :color="color"
    :variant="variant"
    @click="emit('submit')"
  >
    {{ buttonText }}
  </VButton>
</template>
