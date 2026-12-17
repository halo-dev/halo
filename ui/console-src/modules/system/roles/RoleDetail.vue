<script lang="ts" setup>
import type { Role } from "@halo-dev/api-client";
import { coreApiClient } from "@halo-dev/api-client";
import {
  IconShieldUser,
  VAlert,
  VButton,
  VCard,
  VDescription,
  VDescriptionItem,
  VPageHeader,
  VPageShell,
  VTabbar,
  VTag,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { useQuery } from "@tanstack/vue-query";
import { computed, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import { useRoute } from "vue-router";
import RoleTemplateSelector from "@/components/permission/RoleTemplateSelector.vue";
import { useRoleForm } from "@/composables/use-role";
import { rbacAnnotations } from "@/constants/annotations";
import { SUPER_ROLE_NAME } from "@/constants/constants";
import { roleLabels } from "@/constants/labels";
import { resolveDeepDependencies } from "@/utils/role";
import { useFetchRoleTemplates } from "../users/composables/use-role";

const route = useRoute();
const { t } = useI18n();

const tabActiveId = ref("detail");

const { data: roleTemplates } = useFetchRoleTemplates();

const selectedRoleTemplates = ref<Set<string>>(new Set());

const { formState, isSubmitting, handleCreateOrUpdate } = useRoleForm();

const isSystemReserved = computed(() => {
  return (
    formState.value.metadata.labels?.[roleLabels.SYSTEM_RESERVED] === "true"
  );
});

const isSuperRole = computed(() => {
  return formState.value.metadata.name === SUPER_ROLE_NAME;
});

const getRoleCountText = computed(() => {
  if (formState.value.metadata.name === SUPER_ROLE_NAME) {
    return t("core.role.common.text.contains_all_permissions");
  }

  const dependencies = new Set<string>(
    resolveDeepDependencies(formState.value, roleTemplates.value || [])
  );

  return t("core.role.common.text.contains_n_permissions", {
    count: dependencies.size || 0,
  });
});

watch(
  () => selectedRoleTemplates.value,
  (newValue) => {
    if (formState.value.metadata.annotations) {
      formState.value.metadata.annotations[rbacAnnotations.DEPENDENCIES] =
        JSON.stringify(Array.from(newValue));
    }
  }
);

const { refetch } = useQuery<Role>({
  queryKey: ["role", route.params.name],
  queryFn: async () => {
    const { data } = await coreApiClient.role.getRole({
      name: route.params.name as string,
    });
    return data;
  },
  onSuccess(data) {
    formState.value = data;
    selectedRoleTemplates.value = new Set<string>(
      resolveDeepDependencies(data, roleTemplates.value || [])
    );
  },
  enabled: computed(() => !!roleTemplates.value),
});

const handleUpdateRole = async () => {
  await handleCreateOrUpdate();
  await refetch();
};
</script>
<template>
  <VPageShell>
    <template #header>
      <VPageHeader :title="$t('core.role.detail.title')">
        <template #icon>
          <IconShieldUser />
        </template>
      </VPageHeader>
    </template>

    <VCard flush>
      <template #header>
        <VTabbar
          v-model:active-id="tabActiveId"
          :items="[
            { id: 'detail', label: $t('core.role.detail.tabs.detail') },
            {
              id: 'permissions',
              label: $t('core.role.detail.tabs.permissions'),
            },
          ]"
          flush
          class="w-full"
          variant="outline"
        ></VTabbar>
      </template>
      <div v-if="tabActiveId === 'detail'">
        <div class="px-4 py-4">
          <h3 class="text-foreground text-lg leading-6 font-medium">
            {{ $t("core.role.detail.header.title") }}
          </h3>
          <p
            class="text-foreground-muted mt-1 flex max-w-2xl items-center gap-2 text-sm"
          >
            <span>{{ getRoleCountText }}</span>
          </p>
        </div>
        <div class="border-border border-t">
          <VDescription>
            <VDescriptionItem
              :label="$t('core.role.detail.fields.display_name')"
            >
              {{
                formState.metadata?.annotations?.[
                  rbacAnnotations.DISPLAY_NAME
                ] || formState.metadata?.name
              }}
            </VDescriptionItem>
            <VDescriptionItem
              :label="$t('core.role.detail.fields.name')"
              :content="formState.metadata?.name"
            />
            <VDescriptionItem :label="$t('core.role.detail.fields.type')">
              <VTag>
                {{
                  isSystemReserved
                    ? t("core.role.common.text.system_reserved")
                    : t("core.role.common.text.custom")
                }}
              </VTag>
            </VDescriptionItem>
            <VDescriptionItem
              :label="$t('core.role.detail.fields.creation_time')"
              :content="utils.date.format(formState.metadata.creationTimestamp)"
            />
          </VDescription>
        </div>
      </div>

      <div v-if="tabActiveId === 'permissions'" class="space-y-4 p-4">
        <VAlert
          v-if="isSystemReserved"
          :title="$t('core.common.text.tip')"
          :description="
            $t('core.role.permissions_detail.system_reserved_alert.description')
          "
          :closable="false"
        />

        <RoleTemplateSelector
          v-model="selectedRoleTemplates"
          :role-templates="roleTemplates"
          :disabled="isSystemReserved"
          :all-checked="isSuperRole"
          show-plugin-link
        />

        <div v-permission="['system:roles:manage']" class="pt-1">
          <VButton
            :loading="isSubmitting"
            color="primary"
            :disabled="isSystemReserved"
            @click="handleUpdateRole"
          >
            {{ $t("core.common.buttons.save") }}
          </VButton>
        </div>
      </div>
    </VCard>
  </VPageShell>
</template>
