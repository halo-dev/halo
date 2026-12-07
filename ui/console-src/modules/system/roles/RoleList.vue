<script lang="ts" setup>
import type {
  Role,
  RoleV1alpha1ApiListRoleRequest,
} from "@halo-dev/api-client";
import { coreApiClient, paginate } from "@halo-dev/api-client";
import {
  Dialog,
  IconAddCircle,
  IconShieldUser,
  Toast,
  VButton,
  VCard,
  VDropdownItem,
  VEmpty,
  VEntity,
  VEntityContainer,
  VEntityField,
  VListToolbar,
  VLoading,
  VPageShell,
  VPageHeader,
  VSpace,
  VStatusDot,
  VTag,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { useQuery } from "@tanstack/vue-query";
import Fuse from "fuse.js";
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";
import { rbacAnnotations } from "@/constants/annotations";
import { SUPER_ROLE_NAME } from "@/constants/constants";
import { roleLabels } from "@/constants/labels";
import { resolveDeepDependencies } from "@/utils/role";
import { useFetchRoleTemplates } from "../users/composables/use-role";
import RoleEditingModal from "./components/RoleEditingModal.vue";

const { t } = useI18n();

const editingModal = ref<boolean>(false);
const selectedRole = ref<Role>();

let fuse: Fuse<Role> | undefined = undefined;

const { data: roleTemplates } = useFetchRoleTemplates();

const {
  data: roles,
  isLoading,
  isFetching,
  refetch,
} = useQuery<Role[]>({
  queryKey: ["roles"],
  queryFn: async () => {
    return await paginate<RoleV1alpha1ApiListRoleRequest, Role>(
      (params) => coreApiClient.role.listRole(params),
      {
        size: 1000,
        labelSelector: [`!${roleLabels.TEMPLATE}`],
      }
    );
  },
  refetchInterval(data) {
    const hasDeletingRole = data?.some(
      (item) => !!item.metadata.deletionTimestamp
    );
    return hasDeletingRole ? 1000 : false;
  },
  onSuccess(data) {
    fuse = new Fuse(data, {
      keys: [
        {
          name: "displayName",
          getFn: (role) => {
            return (
              role.metadata.annotations?.[rbacAnnotations.DISPLAY_NAME] || ""
            );
          },
        },
        "metadata.name",
      ],
      useExtendedSearch: true,
      threshold: 0.2,
    });
  },
  enabled: computed(() => !!roleTemplates.value),
});

const keyword = ref("");

const hasSearchKeyword = computed(() => !!keyword.value.trim());

const searchResults = computed(() => {
  if (!fuse || !keyword.value) {
    return roles.value || [];
  }

  return fuse?.search(keyword.value).map((item) => item.item);
});

const isSystemReserved = (role: Role) => {
  return role.metadata.labels?.[roleLabels.SYSTEM_RESERVED] === "true";
};

const getRoleCountText = (role: Role) => {
  if (role.metadata.name === SUPER_ROLE_NAME) {
    return t("core.role.common.text.contains_all_permissions");
  }

  const dependencies = new Set<string>(
    resolveDeepDependencies(role, roleTemplates.value || [])
  );

  return t("core.role.common.text.contains_n_permissions", {
    count: dependencies.size || 0,
  });
};

const handleOpenEditingModal = (role: Role) => {
  selectedRole.value = role;
  editingModal.value = true;
};

const onEditingModalClose = () => {
  selectedRole.value = undefined;
  editingModal.value = false;
  refetch();
};

const handleCloneRole = async (role: Role) => {
  const roleToCreate: Role = {
    apiVersion: "v1alpha1",
    kind: "Role",
    metadata: {
      name: "",
      generateName: "role-",
      labels: {},
      annotations: {
        [rbacAnnotations.DEPENDENCIES]:
          role.metadata.annotations?.[rbacAnnotations.DEPENDENCIES] || "",
        [rbacAnnotations.DISPLAY_NAME]:
          role.metadata.annotations?.[rbacAnnotations.DISPLAY_NAME] || "",
      },
    },
    rules: [],
  };

  // 如果是超级管理员角色，那么需要获取到所有角色模板并填充到表单
  if (role.metadata.name === SUPER_ROLE_NAME) {
    const allRoleTemplates = await paginate<
      RoleV1alpha1ApiListRoleRequest,
      Role
    >((params) => coreApiClient.role.listRole(params), {
      size: 1000,
      labelSelector: [`${roleLabels.TEMPLATE}=true`, "!halo.run/hidden"],
    });

    const roleTemplateNames = allRoleTemplates.map(
      (item) => item.metadata.name
    );
    if (roleToCreate.metadata.annotations) {
      roleToCreate.metadata.annotations[rbacAnnotations.DEPENDENCIES] =
        JSON.stringify(roleTemplateNames);
    } else {
      roleToCreate.metadata.annotations = {
        [rbacAnnotations.DEPENDENCIES]: JSON.stringify(roleTemplateNames),
      };
    }
  }

  selectedRole.value = roleToCreate;
  editingModal.value = true;
};

const handleDelete = async (role: Role) => {
  Dialog.warning({
    title: t("core.role.operations.delete.title"),
    description: t("core.role.operations.delete.description"),
    confirmType: "danger",
    onConfirm: async () => {
      try {
        await coreApiClient.role.deleteRole({
          name: role.metadata.name,
        });

        Toast.success(t("core.common.toast.delete_success"));
      } catch (e) {
        console.error("Failed to delete role", e);
      } finally {
        refetch();
      }
    },
  });
};
</script>
<template>
  <RoleEditingModal
    v-if="editingModal"
    :role="selectedRole"
    @close="onEditingModalClose"
  />

  <VPageShell>
    <template #header>
      <VPageHeader :title="$t('core.role.title')">
        <template #icon>
          <IconShieldUser />
        </template>
        <template #actions>
          <VButton
            v-permission="['system:roles:manage']"
            color="primary"
            @click="editingModal = true"
          >
            <template #icon>
              <IconAddCircle />
            </template>
            {{ $t("core.common.buttons.new") }}
          </VButton>
        </template>
      </VPageHeader>
    </template>

    <VCard flush>
      <template #toolbar>
        <VListToolbar
          :selectable="false"
          :refreshing="isFetching"
          @refresh="refetch"
        >
          <template #search>
            <SearchInput v-model="keyword" sync />
          </template>
        </VListToolbar>
      </template>
      <VLoading v-if="isLoading" />
      <Transition v-else-if="!searchResults.length" appear name="fade">
        <VEmpty
          :message="
            hasSearchKeyword
              ? $t('core.role.empty.filtered.message')
              : $t('core.role.empty.message')
          "
          :title="
            hasSearchKeyword
              ? $t('core.role.empty.filtered.title')
              : $t('core.role.empty.title')
          "
        >
          <template #actions>
            <VSpace>
              <VButton
                v-if="hasSearchKeyword"
                color="primary"
                @click="keyword = ''"
              >
                {{ $t("core.role.empty.clear_search") }}
              </VButton>
              <VButton
                v-else
                v-permission="['system:roles:manage']"
                color="primary"
                @click="editingModal = true"
              >
                <template #icon>
                  <IconAddCircle />
                </template>
                {{ $t("core.common.buttons.new") }}
              </VButton>
              <VButton @click="refetch()">
                {{ $t("core.common.buttons.refresh") }}
              </VButton>
            </VSpace>
          </template>
        </VEmpty>
      </Transition>
      <Transition v-else appear name="fade">
        <VEntityContainer>
          <VEntity v-for="role in searchResults" :key="role.metadata.name">
            <template #start>
              <VEntityField
                :title="
                  role.metadata.annotations?.[rbacAnnotations.DISPLAY_NAME] ||
                  role.metadata.name
                "
                :description="getRoleCountText(role)"
                :route="{
                  name: 'RoleDetail',
                  params: {
                    name: role.metadata.name,
                  },
                }"
              ></VEntityField>
            </template>
            <template #end>
              <!-- TODO: 支持显示用户数量 -->
              <VEntityField v-if="false" description="0 个用户" />
              <VEntityField>
                <template #description>
                  <VTag>
                    {{
                      isSystemReserved(role)
                        ? t("core.role.common.text.system_reserved")
                        : t("core.role.common.text.custom")
                    }}
                  </VTag>
                </template>
              </VEntityField>
              <VEntityField v-if="role.metadata.deletionTimestamp">
                <template #description>
                  <VStatusDot
                    :label="$t('core.common.status.deleting')"
                    state="warning"
                    animate
                  />
                </template>
              </VEntityField>
              <VEntityField>
                <template #description>
                  <span
                    class="text-foreground-muted truncate text-xs tabular-nums"
                  >
                    {{ utils.date.format(role.metadata.creationTimestamp) }}
                  </span>
                </template>
              </VEntityField>
            </template>
            <template
              v-if="utils.permission.has(['system:roles:manage'])"
              #dropdownItems
            >
              <VDropdownItem
                v-if="!isSystemReserved(role)"
                @click="handleOpenEditingModal(role)"
              >
                {{ $t("core.common.buttons.edit") }}
              </VDropdownItem>
              <VDropdownItem
                v-if="!isSystemReserved(role)"
                type="danger"
                @click="handleDelete(role)"
              >
                {{ $t("core.common.buttons.delete") }}
              </VDropdownItem>
              <VDropdownItem @click="handleCloneRole(role)">
                {{
                  $t("core.role.operations.create_based_on_this_role.button")
                }}
              </VDropdownItem>
            </template>
          </VEntity>
        </VEntityContainer>
      </Transition>
    </VCard>
  </VPageShell>
</template>
