<script lang="ts" setup>
import { coreApiClient } from "@halo-dev/api-client";
import { VAlert, VButton } from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { useQuery } from "@tanstack/vue-query";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import { rbacAnnotations } from "@/constants/annotations";
import { hasDataPermission } from "@/formkit/utils/permission";
import SettingStatus from "../components/SettingStatus.vue";
import SummaryItem from "../components/SummaryItem.vue";
import {
  EMAIL_NOTIFIER_NAME,
  useNotifierConfig,
} from "../composables/use-notifier";
import type { SettingSummaryProps } from "./types";

const props = withDefaults(
  defineProps<
    SettingSummaryProps & {
      /**
       * Whether a non-off incomplete-user policy alone implies email
       * verification. Set to false when another verification requirement is
       * explicitly enabled.
       */
      emailPolicyFallback?: boolean;
    }
  >(),
  {
    emailPolicyFallback: true,
  }
);

const { t } = useI18n();

const knownIncompleteUserPolicies = ["off", "readonly", "blocked"];

const allowRegistration = computed(() => props.data.allowRegistration === true);
const mustVerifyEmail = computed(
  () => props.data.mustVerifyEmailOnRegistration === true
);

const incompleteUserPolicy = computed(() => {
  const value = props.data.incompleteUserPolicy;
  if (typeof value !== "string") {
    return "off";
  }
  const normalized = value.trim().toLowerCase();
  return knownIncompleteUserPolicies.includes(normalized) ? normalized : "off";
});

const emailVerificationEnforced = computed(
  () =>
    mustVerifyEmail.value ||
    (props.emailPolicyFallback && incompleteUserPolicy.value !== "off")
);

const incompleteUserPolicyLabel = computed(() => {
  switch (incompleteUserPolicy.value) {
    case "readonly":
      return t("core.setting.sections.user.incomplete_user_policy.readonly");
    case "blocked":
      return t("core.setting.sections.user.incomplete_user_policy.blocked");
    default:
      return t("core.setting.sections.user.incomplete_user_policy.off");
  }
});

const defaultRoleName = computed(() =>
  typeof props.data.defaultRole === "string" ? props.data.defaultRole : ""
);

// Skip the role query when the current user cannot read roles.
const canViewRoles = hasDataPermission([
  "system:roles:view",
  "system:roles:manage",
]);

const { data: defaultRole } = useQuery({
  queryKey: ["core:system:setting:role", defaultRoleName],
  queryFn: async () => {
    const { data } = await coreApiClient.role.getRole({
      name: defaultRoleName.value,
    });
    return data;
  },
  enabled: computed(
    () => allowRegistration.value && !!defaultRoleName.value && canViewRoles
  ),
});

const defaultRoleLabel = computed(() => {
  if (!defaultRole.value) {
    // Show the configured name while loading or when the role cannot be read
    // instead of leaving the row blank.
    return defaultRoleName.value || undefined;
  }
  return (
    defaultRole.value.metadata.annotations?.[rbacAnnotations.DISPLAY_NAME] ||
    defaultRole.value.metadata.name
  );
});

const protectedUsernameCount = computed(() => {
  const value = props.data.protectedUsernames;
  return typeof value === "string"
    ? value.split(",").filter((item) => item.trim()).length
    : 0;
});

const agreementCount = computed(() =>
  Array.isArray(props.data.requiredAgreementPages)
    ? props.data.requiredAgreementPages.length
    : 0
);

// Email verification sends codes through the email notifier.
const canConfigureNotifier = utils.permission.has([
  "system:notifier:configuration",
]);
const { data: emailConfig } = useNotifierConfig(
  EMAIL_NOTIFIER_NAME,
  computed(() => canConfigureNotifier && emailVerificationEnforced.value)
);
// The sender form defaults `enable` to false, so an unsaved config is off too.
const emailNotifierDisabled = computed(
  () =>
    emailVerificationEnforced.value &&
    !!emailConfig.value &&
    emailConfig.value.enable !== true
);
</script>

<template>
  <div class="divide-border divide-y">
    <VAlert
      v-if="emailNotifierDisabled"
      color="warning"
      :closable="false"
      class="items-center! rounded-none!"
    >
      <template #title>
        <div
          class="flex flex-wrap items-center justify-between gap-x-4 gap-y-2"
        >
          <span>
            {{ $t("core.setting.sections.user.email_notifier_disabled") }}
          </span>
          <VButton
            size="sm"
            :route="{
              name: 'SystemSettingNotifier',
              params: { name: EMAIL_NOTIFIER_NAME },
            }"
          >
            {{ $t("core.common.buttons.setting") }}
          </VButton>
        </div>
      </template>
    </VAlert>
    <dl class="divide-border divide-y">
      <SummaryItem :label="$t('core.setting.sections.user.registration')">
        <SettingStatus :enabled="allowRegistration" />
      </SummaryItem>
      <slot name="verification" />
      <SummaryItem :label="$t('core.setting.sections.user.email_verification')">
        <SettingStatus :enabled="mustVerifyEmail" />
      </SummaryItem>
      <SummaryItem
        :label="$t('core.setting.sections.user.incomplete_user_policy.label')"
      >
        <span>{{ incompleteUserPolicyLabel }}</span>
      </SummaryItem>
      <template v-if="allowRegistration">
        <SummaryItem :label="$t('core.setting.sections.user.default_role')">
          <span v-if="defaultRoleLabel">{{ defaultRoleLabel }}</span>
          <span
            v-else-if="!defaultRoleName"
            class="text-foreground-subtle font-normal"
          >
            {{ $t("core.setting.summary.not_set") }}
          </span>
        </SummaryItem>
        <SummaryItem
          :label="$t('core.setting.sections.user.protected_usernames')"
        >
          <span class="tabular-nums">
            {{ $t("core.setting.summary.items", protectedUsernameCount) }}
          </span>
        </SummaryItem>
        <SummaryItem :label="$t('core.setting.sections.user.agreements')">
          <span class="tabular-nums">
            {{ $t("core.setting.summary.items", agreementCount) }}
          </span>
        </SummaryItem>
      </template>
    </dl>
  </div>
</template>
