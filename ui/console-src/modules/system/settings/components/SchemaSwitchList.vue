<script lang="ts" setup>
import { Toast, VSwitch } from "@halo-dev/components";
import { ref, useId } from "vue";
import { useI18n } from "vue-i18n";
import { getFieldValue, type SettingSchemaField } from "../utils/schema";

const props = withDefaults(
  defineProps<{
    fields: SettingSchemaField[];
    data?: Record<string, unknown>;
    disabled?: boolean;
    save: (patch: Record<string, unknown>) => Promise<unknown>;
  }>(),
  {
    data: undefined,
    disabled: false,
  }
);

const { t } = useI18n();
const idPrefix = `setting-switch-${useId()}`;

// Values being saved, shown until the saved group replaces `data`.
const pending = ref<Record<string, boolean>>({});

function isChecked(field: SettingSchemaField) {
  return pending.value[field.name] ?? getFieldValue(field, props.data) === true;
}

async function handleChange(field: SettingSchemaField, value: boolean) {
  pending.value = { ...pending.value, [field.name]: value };
  try {
    await props.save({ [field.name]: value });
    Toast.success(t("core.common.toast.save_success"));
  } catch (error) {
    console.error(error);
    Toast.error(t("core.common.toast.save_failed_and_retry"));
  } finally {
    const next = { ...pending.value };
    delete next[field.name];
    pending.value = next;
  }
}
</script>

<template>
  <ul class="divide-border divide-y" role="list">
    <li
      v-for="field in fields"
      :key="field.name"
      class="flex items-center gap-4 px-4 py-3 sm:min-h-[46px]"
    >
      <div class="min-w-0 flex-1">
        <label
          :for="`${idPrefix}-${field.name}`"
          class="text-foreground-secondary block text-sm font-normal"
        >
          {{ field.label || field.name }}
        </label>
        <p v-if="field.help" class="text-foreground-muted mt-0.5 text-xs">
          {{ field.help }}
        </p>
      </div>
      <VSwitch
        :id="`${idPrefix}-${field.name}`"
        :model-value="isChecked(field)"
        :loading="field.name in pending"
        :disabled="disabled || field.name in pending"
        @update:model-value="handleChange(field, $event)"
      />
    </li>
  </ul>
</template>
