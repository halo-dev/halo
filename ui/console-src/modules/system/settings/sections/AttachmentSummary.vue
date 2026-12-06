<script lang="ts" setup>
import { useFetchAttachmentGroup } from "@console/modules/contents/attachments/composables/use-attachment-group";
import { useFetchAttachmentPolicy } from "@console/modules/contents/attachments/composables/use-attachment-policy";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import SummaryItem from "../components/SummaryItem.vue";
import { getSchemaFields } from "../utils/schema";
import type { SettingSummaryProps } from "./types";

const props = defineProps<SettingSummaryProps>();

const { t } = useI18n();

const { data: policies } = useFetchAttachmentPolicy();
const { groups } = useFetchAttachmentGroup();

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
      const policy = policies.value?.find(
        (item) => item.metadata.name === value.policyName
      );
      const group = groups.value?.find(
        (item) => item.metadata.name === value.groupName
      );
      return {
        name: field.name,
        label: SCOPE_LABELS[field.name]
          ? t(SCOPE_LABELS[field.name])
          : field.label || field.name,
        policy: policy?.spec.displayName,
        group: group?.spec.displayName,
      };
    })
);
</script>

<template>
  <dl class="space-y-3">
    <SummaryItem v-for="scope in scopes" :key="scope.name" :label="scope.label">
      <template v-if="scope.policy">
        {{ scope.policy }}
        <span v-if="scope.group" class="text-foreground-muted">
          / {{ scope.group }}
        </span>
      </template>
      <span v-else class="text-foreground-subtle">
        {{ $t("core.setting.summary.not_set") }}
      </span>
    </SummaryItem>
  </dl>
</template>
