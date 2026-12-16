<script lang="ts" setup>
import { computed } from "vue";
import { useComponentsI18n } from "../../locales";

type LoadingRole = "status" | "alert" | "none" | (string & {});
type LoadingLive = "assertive" | "polite" | "off";

const props = withDefaults(
  defineProps<{
    /**
     * Accessible label for the loading indicator. Defaults to the localized
     * `loading.label` text.
     */
    label?: string;
    /**
     * ARIA role of the loading indicator. Defaults to `status`. Set to `none`
     * when the indicator is purely decorative.
     */
    role?: LoadingRole;
    /**
     * ARIA live politeness. Defaults to `polite` for `status`, `assertive` for
     * `alert`, and `off` for `none`.
     */
    live?: LoadingLive;
  }>(),
  {
    label: undefined,
    role: "status",
    live: undefined,
  }
);

const { t } = useComponentsI18n();

const isPresentational = computed(() => {
  return props.role === "none" || props.role === "presentation";
});

const resolvedLive = computed<LoadingLive>(() => {
  if (props.live !== undefined) {
    return props.live;
  }

  if (props.role === "alert") {
    return "assertive";
  }

  if (isPresentational.value) {
    return "off";
  }

  return "polite";
});
</script>

<template>
  <div
    class="flex items-center justify-center py-4"
    :role="role"
    :aria-live="resolvedLive"
    :aria-label="isPresentational ? undefined : label || t('loading.label')"
  >
    <svg
      aria-hidden="true"
      class="h-5 w-5 animate-spin"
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
  </div>
</template>
