<script lang="ts" setup>
import BatchOperationItems from "@console/components/batch-operations/BatchOperationItems.vue";
import { useBatchOperationExtensionPoint } from "@console/composables/use-batch-operation-extension-point";
import type { ListedUser, User } from "@halo-dev/api-client";
import { consoleApiClient, coreApiClient } from "@halo-dev/api-client";
import {
  Dialog,
  IconAddCircle,
  IconCheck,
  IconDeleteBin,
  IconForbidLine,
  IconUserSettings,
  Toast,
  VButton,
  VCard,
  VEmpty,
  VEntityContainer,
  VFilterDropdown,
  VListToolbar,
  VLoading,
  VPageShell,
  VPageHeader,
  VPagination,
  VSpace,
} from "@halo-dev/components";
import { stores, utils } from "@halo-dev/ui-shared";
import { useQuery } from "@tanstack/vue-query";
import { useRouteQuery } from "@vueuse/router";
import { chunk } from "es-toolkit";
import { computed, onMounted, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import { rbacAnnotations } from "@/constants/annotations";
import UserCreationModal from "./components/UserCreationModal.vue";
import UserListItem from "./components/UserListItem.vue";
import { useFetchRoles } from "./composables/use-role";

const { t } = useI18n();

const creationModal = ref<boolean>(false);

const selectedUserNames = ref<string[]>([]);
const keyword = useRouteQuery<string>("keyword", "");

const { currentUser } = stores.currentUser();
const canManageUsers = computed(() => utils.permission.has(["*"]));

const ANONYMOUSUSER_NAME = "anonymousUser";
const DELETEDUSER_NAME = "ghost";

// Filters
const { data: roles } = useFetchRoles();
const page = useRouteQuery<number>("page", 1, {
  transform: Number,
});
const size = useRouteQuery<number>("size", 20, {
  transform: Number,
});
const selectedRoleValue = useRouteQuery<string | undefined>("role");
const selectedDisabledValue = useRouteQuery<string | undefined>("disabled");
const selectedSortValue = useRouteQuery<string | undefined>("sort");

watch(
  () => [
    selectedRoleValue.value,
    selectedDisabledValue.value,
    selectedSortValue.value,
    keyword.value,
  ],
  () => {
    page.value = 1;
  }
);

const total = ref(0);

const {
  data: users,
  isLoading,
  isFetching,
  refetch,
} = useQuery<ListedUser[]>({
  queryKey: [
    "users",
    page,
    size,
    keyword,
    selectedSortValue,
    selectedRoleValue,
    selectedDisabledValue,
  ],
  queryFn: async () => {
    const fieldSelector = [
      `name!=${ANONYMOUSUSER_NAME}`,
      `name!=${DELETEDUSER_NAME}`,
    ];
    if (
      selectedDisabledValue.value === "true" ||
      selectedDisabledValue.value === "false"
    ) {
      fieldSelector.push(`spec.disabled=${selectedDisabledValue.value}`);
    }

    const { data } = await consoleApiClient.user.listUsers({
      page: page.value,
      size: size.value,
      keyword: keyword.value,
      fieldSelector,
      sort: [selectedSortValue.value].filter(Boolean) as string[],
      role: selectedRoleValue.value,
    });

    total.value = data.total;

    return data.items;
  },
  refetchInterval(data) {
    const hasDeletingData = data?.some(
      (user) => !!user.user.metadata.deletionTimestamp
    );

    return hasDeletingData ? 1000 : false;
  },
});

const selectableUserCount = computed(
  () =>
    users.value?.filter(
      (user) => user.user.metadata.name !== currentUser?.user.metadata.name
    ).length || 0
);

function refreshList() {
  return refetch();
}

const hasActiveFilters = computed(
  () =>
    !!selectedRoleValue.value ||
    selectedDisabledValue.value === "true" ||
    selectedDisabledValue.value === "false" ||
    !!selectedSortValue.value ||
    !!keyword.value.trim()
);

function resetAllFilters() {
  selectedRoleValue.value = undefined;
  selectedDisabledValue.value = undefined;
  selectedSortValue.value = undefined;
  keyword.value = "";
}

const handleDeleteInBatch = async () => {
  Dialog.warning({
    title: t("core.user.operations.delete_in_batch.title"),
    description: t("core.common.dialog.descriptions.cannot_be_recovered"),
    confirmType: "danger",
    onConfirm: async () => {
      const userNamesToDelete = selectedUserNames.value.filter(
        (name) => name != currentUser?.user.metadata.name
      );
      await Promise.all(
        userNamesToDelete.map((name) => {
          return coreApiClient.user.deleteUser({
            name,
          });
        })
      );
      await refreshList();
      selectedUserNames.value = [];
      Toast.success(t("core.common.toast.delete_success"));
    },
  });
};

function handleEnableOrDisableInBatch(operation: "enable" | "disable") {
  const operations = {
    enable: {
      title: t("core.user.operations.enable_in_batch.title"),
      description: t("core.user.operations.enable_in_batch.description"),
      request: (name: string) =>
        consoleApiClient.user.enableUser({ username: name }),
      condition: (user: User) => user.spec.disabled,
      message: t("core.common.toast.enable_success"),
    },
    disable: {
      title: t("core.user.operations.disable_in_batch.title"),
      description: t("core.user.operations.disable_in_batch.description"),
      request: (name: string) =>
        consoleApiClient.user.disableUser({ username: name }),
      condition: (user: User) => !user.spec.disabled,
      message: t("core.common.toast.disable_success"),
    },
  };

  const operationConfig = operations[operation];

  Dialog.warning({
    title: operationConfig.title,
    description: operationConfig.description,
    confirmType: "danger",
    onConfirm: async () => {
      const filteredUserNames = selectedUserNames.value.filter((name) => {
        if (name === currentUser?.user.metadata.name) return false;
        const user = users.value?.find((u) => u.user.metadata.name === name);
        return user && operationConfig.condition(user.user);
      });

      const chunks = chunk(filteredUserNames, 5);

      for (const chunk of chunks) {
        await Promise.all(chunk.map((name) => operationConfig.request(name)));
      }

      await refreshList();

      selectedUserNames.value = [];

      Toast.success(operationConfig.message);
    },
  });
}

const checkSelection = (user: User) => {
  return selectedUserNames.value.includes(user.metadata.name);
};

watch(
  () => users.value,
  (items) => {
    if (!items || !selectedUserNames.value.length) {
      return;
    }

    const visibleNames = new Set(
      items
        .filter(
          (item) => item.user.metadata.name !== currentUser?.user.metadata.name
        )
        .map((item) => item.user.metadata.name)
    );
    const next = selectedUserNames.value.filter((name) =>
      visibleNames.has(name)
    );

    if (next.length !== selectedUserNames.value.length) {
      selectedUserNames.value = next;
    }
  }
);

const handleSelectAllChange = (checked: boolean) => {
  if (checked) {
    selectedUserNames.value =
      users.value
        ?.filter((user) => {
          return user.user.metadata.name !== currentUser?.user.metadata.name;
        })
        .map((user) => {
          return user.user.metadata.name;
        }) || [];
  } else {
    selectedUserNames.value = [];
  }
};

const selectedUsers = computed(() =>
  (users.value || []).filter((user) =>
    selectedUserNames.value.includes(user.user.metadata.name)
  )
);

const { data: batchOperations, context: batchOperationContext } =
  useBatchOperationExtensionPoint({
    extensionPoint: "user:list:batch-operation:create",
    items: selectedUsers,
    selectionKey: selectedUserNames,
    refresh: refreshList,
    clearSelection: () => (selectedUserNames.value = []),
  });

// Route query action
const routeQueryAction = useRouteQuery<string | undefined>("action");

onMounted(() => {
  if (routeQueryAction.value === "create") {
    creationModal.value = true;
  }
});

function onCreationModalClose() {
  creationModal.value = false;
  routeQueryAction.value = undefined;
}
</script>
<template>
  <UserCreationModal v-if="creationModal" @close="onCreationModalClose" />

  <VPageShell>
    <template #header>
      <VPageHeader :title="$t('core.user.title')">
        <template #icon>
          <IconUserSettings />
        </template>
        <template #actions>
          <VButton
            v-permission="['system:users:manage']"
            color="primary"
            @click="creationModal = true"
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
          :selectable="canManageUsers"
          :selected-count="selectedUserNames.length"
          :item-count="selectableUserCount"
          :refreshing="isFetching"
          batch-actions-placement="action-bar"
          @select-all-change="handleSelectAllChange"
          @clear-filters="resetAllFilters"
          @clear-selection="selectedUserNames = []"
          @refresh="refreshList"
        >
          <template #search>
            <SearchInput v-model="keyword" />
          </template>
          <template #filters>
            <VFilterDropdown
              v-if="utils.permission.has(['system:roles:view'])"
              v-model="selectedRoleValue"
              :label="$t('core.user.filters.role.label')"
              show-clear-option
              searchable
              :clear-label="t('core.common.filters.item_labels.all')"
              :search-placeholder="$t('core.common.placeholder.search')"
              :empty-text="$t('core.components.global_search.no_results')"
              :options="
                roles?.map((role) => {
                  return {
                    label:
                      role.metadata.annotations?.[
                        rbacAnnotations.DISPLAY_NAME
                      ] || role.metadata.name,
                    value: role.metadata.name,
                    keywords: [role.metadata.name],
                  };
                }) || []
              "
            />
            <VFilterDropdown
              v-model="selectedDisabledValue"
              :label="$t('core.common.filters.labels.status')"
              show-clear-option
              :clear-label="t('core.common.filters.item_labels.all')"
              :options="[
                {
                  label: t('core.user.filters.status.items.normal'),
                  value: 'false',
                },
                {
                  label: t('core.user.fields.disabled'),
                  value: 'true',
                },
              ]"
            />
            <VFilterDropdown
              v-model="selectedSortValue"
              :label="$t('core.common.filters.labels.sort')"
              show-clear-option
              :clear-label="t('core.common.filters.item_labels.default')"
              :options="[
                {
                  label: t('core.user.filters.sort.items.create_time_desc'),
                  value: 'metadata.creationTimestamp,desc',
                },
                {
                  label: t('core.user.filters.sort.items.create_time_asc'),
                  value: 'metadata.creationTimestamp,asc',
                },
              ]"
            />
          </template>
          <template #batchActions>
            <VButton
              color="primary"
              variant="soft"
              @click="handleEnableOrDisableInBatch('enable')"
            >
              <template #icon>
                <IconCheck />
              </template>
              {{ $t("core.common.buttons.enable") }}
            </VButton>
            <VButton
              variant="ghost"
              @click="handleEnableOrDisableInBatch('disable')"
            >
              <template #icon>
                <IconForbidLine />
              </template>
              {{ $t("core.common.buttons.disable") }}
            </VButton>
            <VButton
              color="danger"
              variant="ghost"
              @click="handleDeleteInBatch"
            >
              <template #icon>
                <IconDeleteBin />
              </template>
              {{ $t("core.common.buttons.delete") }}
            </VButton>
            <BatchOperationItems
              :operations="batchOperations || []"
              :context="batchOperationContext"
            />
          </template>
        </VListToolbar>
      </template>

      <VLoading v-if="isLoading" />

      <Transition v-else-if="!users?.length" appear name="fade">
        <VEmpty
          :message="
            hasActiveFilters
              ? $t('core.user.empty.filtered.message')
              : $t('core.user.empty.message')
          "
          :title="
            hasActiveFilters
              ? $t('core.user.empty.filtered.title')
              : $t('core.user.empty.title')
          "
        >
          <template #actions>
            <VSpace>
              <VButton
                v-if="hasActiveFilters"
                color="primary"
                @click="resetAllFilters"
              >
                {{ $t("core.user.empty.clear_filters") }}
              </VButton>
              <template v-else>
                <VButton
                  v-permission="['system:users:manage']"
                  color="primary"
                  @click="creationModal = true"
                >
                  <template #icon>
                    <IconAddCircle />
                  </template>
                  {{ $t("core.common.buttons.new") }}
                </VButton>
                <VButton @click="refreshList">
                  {{ $t("core.common.buttons.refresh") }}
                </VButton>
              </template>
            </VSpace>
          </template>
        </VEmpty>
      </Transition>

      <Transition v-else appear name="fade">
        <VEntityContainer>
          <UserListItem
            v-for="user in users"
            :key="user.user.metadata.name"
            :user="user"
            :is-selected="checkSelection(user.user)"
          >
            <template v-if="canManageUsers" #checkbox>
              <input
                v-model="selectedUserNames"
                :value="user.user.metadata.name"
                name="user-checkbox"
                type="checkbox"
                :disabled="
                  user.user.metadata.name === currentUser?.user.metadata.name
                "
              />
            </template>
          </UserListItem>
        </VEntityContainer>
      </Transition>

      <template #footer>
        <VPagination
          v-model:page="page"
          v-model:size="size"
          :total="total"
          :size-options="[20, 30, 50, 100]"
        />
      </template>
    </VCard>
  </VPageShell>
</template>
