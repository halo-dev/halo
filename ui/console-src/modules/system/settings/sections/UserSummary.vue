<script lang="ts" setup>
import { coreApiClient } from "@halo-dev/api-client";
import { VAlert, VButton, VStatusDot } from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { useQuery } from "@tanstack/vue-query";
import { computed } from "vue";
import { rbacAnnotations } from "@/constants/annotations";
import { hasDataPermission } from "@/formkit/utils/permission";
import SummaryItem from "../components/SummaryItem.vue";
import {
  EMAIL_NOTIFIER_NAME,
  useNotifierConfig,
} from "../composables/use-notifier";
import type { SettingSummaryProps } from "./types";

const props = defineProps<SettingSummaryProps>();

const allowRegistration = computed(() => props.data.allowRegistration === true);
const mustVerifyEmail = computed(
  () => props.data.mustVerifyEmailOnRegistration === true
);

const defaultRoleName = computed(() =>
  typeof props.data.defaultRole === "string" ? props.data.defaultRole : ""
);

// The settings page only requires `system:settings:view`; skip the role query
// when the user cannot read roles.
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
  computed(() => canConfigureNotifier && mustVerifyEmail.value)
);
// The sender form defaults `enable` to false, so an unsaved config is off too.
const emailNotifierDisabled = computed(
  () =>
    mustVerifyEmail.value &&
    !!emailConfig.value &&
    emailConfig.value.enable !== true
);
</script>

<template>
  <div class="space-y-4">
    <VAlert
      v-if="emailNotifierDisabled"
      color="warning"
      :title="$t('core.setting.sections.user.email_notifier_disabled')"
      :closable="false"
    >
      <template #actions>
        <VButton
          size="sm"
          :route="{
            name: 'SystemSettingNotifier',
            params: { name: EMAIL_NOTIFIER_NAME },
          }"
        >
          {{ $t("core.common.buttons.setting") }}
        </VButton>
      </template>
    </VAlert>
    <dl class="space-y-3">
      <SummaryItem :label="$t('core.setting.sections.user.registration')">
        <VStatusDot
          :state="allowRegistration ? 'success' : 'default'"
          :text="
            allowRegistration
              ? $t('core.setting.summary.enabled')
              : $t('core.setting.summary.disabled')
          "
        />
      </SummaryItem>
      <SummaryItem :label="$t('core.setting.sections.user.email_verification')">
        <VStatusDot
          :state="mustVerifyEmail ? 'success' : 'default'"
          :text="
            mustVerifyEmail
              ? $t('core.setting.summary.enabled')
              : $t('core.setting.summary.disabled')
          "
        />
      </SummaryItem>
      <template v-if="allowRegistration">
        <SummaryItem :label="$t('core.setting.sections.user.default_role')">
          <span v-if="defaultRoleLabel">{{ defaultRoleLabel }}</span>
          <span v-else-if="!defaultRoleName" class="text-foreground-subtle">
            {{ $t("core.setting.summary.not_set") }}
          </span>
        </SummaryItem>
        <SummaryItem
          :label="$t('core.setting.sections.user.protected_usernames')"
        >
          {{ $t("core.setting.summary.items", protectedUsernameCount) }}
        </SummaryItem>
        <SummaryItem :label="$t('core.setting.sections.user.agreements')">
          {{ $t("core.setting.summary.items", agreementCount) }}
        </SummaryItem>
      </template>
    </dl>
  </div>
</template>
