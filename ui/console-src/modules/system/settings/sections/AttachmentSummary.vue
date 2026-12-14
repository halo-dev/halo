<script lang="ts" setup>
import { useFetchAttachmentGroup } from "@console/modules/contents/attachments/composables/use-attachment-group";
import { useFetchAttachmentPolicy } from "@console/modules/contents/attachments/composables/use-attachment-policy";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import { hasDataPermission } from "@/formkit/utils/permission";
import SummaryItem from "../components/SummaryItem.vue";
import { getSchemaFields } from "../utils/schema";
import type { SettingSummaryProps } from "./types";

const props = defineProps<SettingSummaryProps>();

const { t } = useI18n();

// Do not query attachment data the current user cannot read.
const canViewAttachments = hasDataPermission([
  "system:attachments:view",
  "system:attachments:manage",
]);

const { data: policies } = useFetchAttachmentPolicy({
  enabled: canViewAttachments,
});
const { groups } = useFetchAttachmentGroup({ enabled: canViewAttachments });

const SCOPE_LABELS: Record<string, string> = {
  console: /* @x18n-key */ "core.setting.sections.attachment.scopes.console",
  uc: /* @x18n-key */ "core.setting.sections.attachment.scopes.uc",
  avatar: /* @x18n-key */ "core.setting.sections.attachment.scopes.avatar",
};

const scopes = computed(() =>
  getSchemaFields(props.schema)
    .filter((field) => field.type === "group")
    .map((field) => {
      const value = (props.data[field.name] ?? {}) as Record<string, unknown>;
      const policyName =
        typeof value.policyName === "string" ? value.policyName : undefined;
      const groupName =
        typeof value.groupName === "string" ? value.groupName : undefined;
      const policy = policies.value?.find(
        (item) => item.metadata.name === policyName
      );
      const group = groups.value?.find(
        (item) => item.metadata.name === groupName
      );
      return {
        name: field.name,
        label: SCOPE_LABELS[field.name]
          ? t(SCOPE_LABELS[field.name])
          : field.label || field.name,
        // Fall back to the configured name while loading, when the query is
        // not allowed, or when the referenced policy/group is gone.
        policy: policy?.spec.displayName || policyName,
        group: group?.spec.displayName || groupName,
      };
    })
);
</script>

<template>
  <dl class="divide-border divide-y">
    <SummaryItem v-for="scope in scopes" :key="scope.name" :label="scope.label">
      <div
        v-if="scope.policy"
        class="flex flex-wrap items-center gap-1.5 sm:justify-end"
      >
        <span>{{ scope.policy }}</span>
        <span
          v-if="scope.group"
          class="bg-surface-muted text-foreground-secondary rounded-sm px-2 py-0.5 text-xs"
        >
          {{ scope.group }}
        </span>
      </div>
      <span v-else class="text-foreground-subtle font-normal">
        {{ $t("core.setting.summary.not_set") }}
      </span>
    </SummaryItem>
  </dl>
</template>
