<script lang="ts" setup>
import { useAttrs, useId, useSlots } from "vue";

defineOptions({ inheritAttrs: false });

const props = withDefaults(
  defineProps<{
    modelValue?: boolean;
    disabled?: boolean;
    loading?: boolean;
    /**
     * Text label rendered beside the switch. Clicking it toggles the switch.
     * Ignored when the `label` slot is used.
     */
    label?: string;
    /** Side of the switch the label is rendered on. */
    labelPosition?: "left" | "right";
  }>(),
  {
    modelValue: false,
    disabled: false,
    loading: false,
    label: undefined,
    labelPosition: "right",
  }
);

const emit = defineEmits<{
  (event: "update:modelValue", value: boolean): void;
  (event: "change", value: boolean): void;
}>();

const attrs = useAttrs();
const slots = useSlots();

const generatedId = `switch-${useId()}`;

function isControlAttr(key: string) {
  return key === "id" || key.startsWith("aria-");
}

function hasLabel() {
  return Boolean(props.label) || Boolean(slots.label);
}

function getControlAttrs() {
  const result: Record<string, unknown> = {};

  for (const [key, value] of Object.entries(attrs)) {
    if (isControlAttr(key)) {
      result[key] = value;
    }
  }

  // Associate the generated id with the label so that clicking the label
  // activates the switch, unless the consumer provided an id of their own.
  if (hasLabel() && !result.id) {
    result.id = generatedId;
  }

  return result;
}

function getWrapperAttrs() {
  const result: Record<string, unknown> = {};

  for (const [key, value] of Object.entries(attrs)) {
    if (!isControlAttr(key)) {
      result[key] = value;
    }
  }

  return result;
}

function getLabelFor() {
  return (attrs.id as string | undefined) ?? generatedId;
}

const handleChange = () => {
  if (props.disabled || props.loading) return;

  emit("update:modelValue", !props.modelValue);
  emit("change", !props.modelValue);
};
</script>
<template>
  <div class="switch-wrapper" v-bind="getWrapperAttrs()">
    <label
      v-if="hasLabel()"
      :class="{
        'order-last': labelPosition === 'right',
        'switch-label-disabled': disabled || loading,
      }"
      :for="getLabelFor()"
      class="switch-label"
      @click.stop
    >
      <slot name="label">{{ label }}</slot>
    </label>
    <button
      v-bind="getControlAttrs()"
      :aria-busy="loading ? 'true' : undefined"
      :class="{
        'bg-gray-200': !modelValue,
        '!bg-primary': modelValue,
        'switch-disabled': disabled || loading,
      }"
      :aria-checked="modelValue"
      class="switch-inner"
      role="switch"
      type="button"
      :disabled="disabled || loading"
      @click="handleChange"
    >
      <span
        :class="{
          'translate-x-0': !modelValue,
          'translate-x-5': modelValue,
        }"
        aria-hidden="true"
        class="switch-indicator"
      >
        <svg
          v-if="loading"
          class="animate-spin"
          fill="none"
          viewBox="0 0 24 24"
          xmlns="http://www.w3.org/2000/svg"
        >
          <circle
            class="opacity-0"
            cx="12"
            cy="12"
            r="10"
            stroke="currentColor"
            stroke-width="4"
          ></circle>
          <path
            class="opacity-30"
            d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4zm2 5.291A7.962 7.962 0 014 12H0c0 3.042 1.135 5.824 3 7.938l3-2.647z"
            fill="currentColor"
          ></path>
        </svg>
        <slot v-else name="icon" />
      </span>
    </button>
  </div>
</template>
<style>
@reference "../../styles/tailwind.css";

.switch-wrapper {
  @apply box-border inline-flex items-center gap-2;

  .switch-inner {
    @apply relative inline-flex h-6 w-11 flex-shrink-0 cursor-pointer rounded-full border-2 border-transparent transition-colors duration-200 ease-in-out;

    &.switch-disabled {
      @apply cursor-not-allowed opacity-60;
    }

    .switch-indicator {
      @apply pointer-events-none inline-block h-5 w-5 transform rounded-full bg-white shadow ring-0 transition duration-200 ease-in-out;
    }
  }

  .switch-label {
    @apply cursor-pointer text-sm font-medium text-gray-700;

    &.switch-label-disabled {
      @apply cursor-not-allowed opacity-60;
    }
  }
}
</style>
