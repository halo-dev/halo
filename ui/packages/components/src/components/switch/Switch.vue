<script lang="ts" setup>
import { SwitchRoot, SwitchThumb } from "reka-ui";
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
    /** Name submitted with the owning form when the switch is checked. */
    name?: string;
    /** Whether the switch must be checked before the owning form can be submitted. */
    required?: boolean;
  }>(),
  {
    modelValue: false,
    disabled: false,
    loading: false,
    label: undefined,
    labelPosition: "right",
    name: undefined,
    required: false,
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
  const result = Object.fromEntries(
    Object.entries(attrs).filter(([key]) => isControlAttr(key))
  );

  // Associate the generated id with the label so that clicking the label
  // activates the switch, unless the consumer provided an id of their own.
  if (hasLabel() && !result.id) {
    result.id = generatedId;
  }

  return result;
}

function getWrapperAttrs() {
  return Object.fromEntries(
    Object.entries(attrs).filter(([key]) => !isControlAttr(key))
  );
}

function getLabelFor() {
  return (attrs.id as string | undefined) ?? generatedId;
}

const handleUpdate = (value: boolean) => {
  emit("update:modelValue", value);
  emit("change", value);
};

const handleKeydown = (event: KeyboardEvent) => {
  if (event.key !== " " || event.repeat || props.disabled || props.loading) {
    return;
  }

  // Native buttons only activate on Space during keyup. Trigger the click
  // here so Space shares the same activation path as Enter, and prevent the
  // native activation to avoid toggling twice.
  event.preventDefault();
  (event.currentTarget as HTMLElement | null)?.click();
};
</script>
<template>
  <div class="switch-wrapper" v-bind="getWrapperAttrs()">
    <label
      v-if="hasLabel()"
      :class="{
        'order-last': labelPosition === 'right',
        'switch-label-disabled': disabled,
        'switch-label-loading': loading,
      }"
      :for="getLabelFor()"
      class="switch-label"
      @click.stop
    >
      <slot name="label">{{ label }}</slot>
    </label>
    <SwitchRoot
      v-bind="getControlAttrs()"
      :aria-busy="loading ? 'true' : undefined"
      :class="{
        'switch-disabled': disabled,
        'switch-loading': loading,
      }"
      :disabled="disabled || loading"
      :model-value="modelValue"
      :name="name"
      :required="required"
      class="switch-inner"
      @keydown="handleKeydown"
      @update:model-value="handleUpdate"
    >
      <SwitchThumb
        aria-hidden="true"
        class="switch-indicator text-foreground dark:text-foreground-inverse"
      >
        <svg
          v-if="loading"
          class="animate-spin"
          fill="none"
          viewBox="0 0 24 24"
          xmlns="http://www.w3.org/2000/svg"
        >
          <circle
            class="opacity-25"
            cx="12"
            cy="12"
            r="10"
            stroke="currentColor"
            stroke-width="4"
          ></circle>
          <path
            class="opacity-75"
            d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4zm2 5.291A7.962 7.962 0 014 12H0c0 3.042 1.135 5.824 3 7.938l3-2.647z"
            fill="currentColor"
          ></path>
        </svg>
        <slot v-else name="icon" />
      </SwitchThumb>
    </SwitchRoot>
  </div>
</template>
<style>
@reference "../../styles/tailwind.css";

.switch-wrapper {
  @apply box-border inline-flex items-center gap-2;

  .switch-inner {
    @apply relative inline-flex h-6 w-11 flex-shrink-0 cursor-pointer rounded-full border-2 border-transparent transition-colors duration-200 ease-in-out;

    &[data-state="unchecked"] {
      @apply bg-surface-fill;
    }

    &[data-state="checked"] {
      @apply bg-primary;
    }

    &.switch-disabled {
      @apply cursor-not-allowed opacity-60;
    }

    &.switch-loading {
      @apply cursor-not-allowed;
    }

    .switch-indicator {
      @apply pointer-events-none inline-block h-5 w-5 transform rounded-full bg-white shadow-sm ring-0 transition duration-200 ease-in-out; /* design-token-allow */

      &[data-state="unchecked"] {
        @apply translate-x-0;
      }

      &[data-state="checked"] {
        @apply translate-x-5;
      }
    }
  }

  .switch-label {
    @apply text-foreground-secondary cursor-pointer text-sm font-medium;

    &.switch-label-disabled {
      @apply cursor-not-allowed opacity-60;
    }

    &.switch-label-loading {
      @apply cursor-not-allowed;
    }
  }
}
</style>
