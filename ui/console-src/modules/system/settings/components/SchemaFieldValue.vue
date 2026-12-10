<script lang="ts" setup>
import { VStatusDot } from "@halo-dev/components";
import { computed } from "vue";
import {
  countLines,
  getFieldOptions,
  isEmptyValue,
  type SettingSchemaField,
} from "../utils/schema";

const props = defineProps<{
  field: SettingSchemaField;
  value: unknown;
}>();

const TEXT_TYPES = new Set([
  "text",
  "textarea",
  "number",
  "email",
  "url",
  "tel",
  "search",
  "range",
  "date",
  "datetime-local",
  "time",
  "month",
  "week",
  "datepicker",
  "datetimepicker",
]);
const LIST_TYPES = new Set(["array", "list", "repeater"]);
const SECRET_TYPES = new Set(["password", "secret"]);
const IMAGE_TYPES = new Set(["attachment", "attachmentInput"]);

const options = computed(() => getFieldOptions(props.field));

const display = computed(() => {
  const { type } = props.field;
  const { value } = props;

  if ((type === "checkbox" && !options.value) || type === "switch") {
    return { kind: "boolean" as const, enabled: value === true };
  }
  if (isEmptyValue(value)) {
    return { kind: "empty" as const };
  }
  if (SECRET_TYPES.has(type)) {
    return { kind: "configured" as const };
  }
  if (options.value) {
    const values = Array.isArray(value) ? value : [value];
    const labels = values.map(
      (item) => options.value?.find((option) => option.value === item)?.label
    );
    if (labels.every((label) => !!label)) {
      return { kind: "text" as const, text: labels.join(", ") };
    }
    return { kind: "configured" as const };
  }
  if (type === "code") {
    return { kind: "lines" as const, count: countLines(value) };
  }
  if (type === "color" && typeof value === "string") {
    return { kind: "color" as const, text: value };
  }
  if (IMAGE_TYPES.has(type) && typeof value === "string") {
    return { kind: "image" as const, text: value };
  }
  if (TEXT_TYPES.has(type) && typeof value !== "object") {
    return { kind: "text" as const, text: String(value) };
  }
  if (Array.isArray(value) && (LIST_TYPES.has(type) || value.length > 1)) {
    return { kind: "items" as const, count: value.length };
  }
  return { kind: "configured" as const };
});
</script>

<template>
  <VStatusDot
    v-if="display.kind === 'boolean'"
    :state="display.enabled ? 'success' : 'default'"
    :text="
      display.enabled
        ? $t('core.setting.summary.enabled')
        : $t('core.setting.summary.disabled')
    "
  />
  <span v-else-if="display.kind === 'empty'" class="text-foreground-subtle">
    {{ $t("core.setting.summary.not_set") }}
  </span>
  <span v-else-if="display.kind === 'configured'">
    {{ $t("core.setting.summary.configured") }}
  </span>
  <span v-else-if="display.kind === 'lines'">
    {{ $t("core.setting.summary.lines", display.count) }}
  </span>
  <span v-else-if="display.kind === 'items'">
    {{ $t("core.setting.summary.items", display.count) }}
  </span>
  <span v-else-if="display.kind === 'color'" class="inline-flex items-center">
    <span
      class="ring-border mr-2 inline-block size-4 rounded-full ring-1"
      :style="{ background: display.text }"
    ></span>
    {{ display.text }}
  </span>
  <a
    v-else-if="display.kind === 'image'"
    :href="display.text"
    target="_blank"
    rel="noopener noreferrer"
    class="ring-border bg-surface-subtle rounded-base inline-flex size-10 items-center justify-center overflow-hidden ring-1"
  >
    <img :src="display.text" alt="" class="size-full object-contain" />
  </a>
  <span v-else class="line-clamp-3 whitespace-pre-line">
    {{ display.text }}
  </span>
</template>
