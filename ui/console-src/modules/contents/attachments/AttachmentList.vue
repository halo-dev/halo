<script lang="ts" setup>
import type { Attachment, Group } from "@halo-dev/api-client";
import { coreApiClient } from "@halo-dev/api-client";
import {
  IconArrowLeft,
  IconArrowRight,
  IconDatabase2Line,
  IconFolder,
  IconGrid,
  IconList,
  IconMore,
  IconRefreshLine,
  IconUpload,
  Toast,
  VButton,
  VCard,
  VDropdown,
  VDropdownItem,
  VEmpty,
  VEntityContainer,
  VFilterDropdown,
  VListToolbar,
  VLoading,
  VPageShell,
  VPageHeader,
  VPagination,
  VSegmentedControl,
  VSpace,
  type SegmentedControlOption,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { useLocalStorage } from "@vueuse/core";
import { useRouteQuery } from "@vueuse/router";
import type { Ref } from "vue";
import { computed, markRaw, onMounted, provide, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import AttachmentGridListItem from "@/components/attachment/AttachmentGridListItem.vue";
import UserFilterDropdown from "@/components/filter/UserFilterDropdown.vue";
import AttachmentDetailModal from "./components/AttachmentDetailModal.vue";
import AttachmentGroupList from "./components/AttachmentGroupList.vue";
import AttachmentListItem from "./components/AttachmentListItem.vue";
import AttachmentPoliciesModal from "./components/AttachmentPoliciesModal.vue";
import AttachmentUploadModal from "./components/AttachmentUploadModal.vue";
import { useAttachmentControl } from "./composables/use-attachment";
import { useFetchAttachmentGroup } from "./composables/use-attachment-group";
import { useFetchAttachmentPolicy } from "./composables/use-attachment-policy";

const { t } = useI18n();

const policyVisible = ref(false);
const uploadVisible = ref(false);
const detailVisible = ref(false);

const { data: policies } = useFetchAttachmentPolicy();
const { groups } = useFetchAttachmentGroup();

const selectedGroup = useRouteQuery<string | undefined>("group");

// Filter
const keyword = useRouteQuery<string>("keyword", "");
const page = useRouteQuery<number>("page", 1, {
  transform: Number,
});
const size = useRouteQuery<number>("size", 60, {
  transform: Number,
});
const selectedPolicy = useRouteQuery<string | undefined>("policy");
const selectedUser = useRouteQuery<string | undefined>("user");
const selectedSort = useRouteQuery<string | undefined>("sort");
const selectedAccepts = useRouteQuery<string | undefined>("accepts");

watch(
  () => [
    selectedPolicy.value,
    selectedUser.value,
    selectedSort.value,
    selectedAccepts.value,
    keyword.value,
  ],
  () => {
    page.value = 1;
  }
);

const {
  attachments,
  selectedAttachment,
  selectedAttachmentNames,
  isLoading,
  isFetching,
  total,
  handleFetchAttachments,
  handleSelectNext,
  handleSelectPrevious,
  handleDeleteInBatch,
  handleCheckAll,
  handleSelect,
  isChecked,
  handleReset,
} = useAttachmentControl({
  groupName: selectedGroup,
  policyName: selectedPolicy,
  user: selectedUser,
  accepts: computed(() => {
    if (!selectedAccepts.value) {
      return [];
    }
    return selectedAccepts.value.split(",");
  }),
  keyword: keyword,
  sort: selectedSort,
  page: page,
  size: size,
});

provide<Ref<Set<string>>>("selectedAttachmentNames", selectedAttachmentNames);

const canManageAttachments = computed(() =>
  utils.permission.has(["system:attachments:manage"])
);

const hasActiveFilters = computed(
  () =>
    !!selectedPolicy.value ||
    !!selectedAccepts.value ||
    !!selectedUser.value ||
    !!selectedSort.value ||
    !!keyword.value.trim()
);

function resetAllFilters() {
  selectedPolicy.value = undefined;
  selectedAccepts.value = undefined;
  selectedUser.value = undefined;
  selectedSort.value = undefined;
  keyword.value = "";
}

const handleMove = async (group: Group) => {
  try {
    const promises = Array.from(selectedAttachmentNames.value).map((name) => {
      return coreApiClient.storage.attachment.patchAttachment({
        name,
        jsonPatchInner: [
          {
            op: "add",
            path: "/spec/groupName",
            value: group.metadata.name,
          },
        ],
      });
    });

    await Promise.all(promises);
    selectedAttachmentNames.value.clear();

    Toast.success(t("core.attachment.operations.move.toast_success"));
  } catch (e) {
    console.error(e);
  } finally {
    handleFetchAttachments();
  }
};

const handleClickItem = (attachment: Attachment) => {
  if (attachment.metadata.deletionTimestamp) {
    return;
  }

  if (selectedAttachmentNames.value.size > 0) {
    handleSelect(attachment);
    return;
  }

  selectedAttachment.value = attachment;
  selectedAttachmentNames.value.clear();
  detailVisible.value = true;
};

const onDetailModalClose = () => {
  selectedAttachment.value = undefined;
  nameQuery.value = undefined;
  detailVisible.value = false;
  handleFetchAttachments();
};

const onUploadModalClose = () => {
  routeQueryAction.value = undefined;
  handleFetchAttachments();
  uploadVisible.value = false;
};

// View type
const viewTypes = computed<SegmentedControlOption<string>[]>(() => [
  {
    value: "list",
    icon: markRaw(IconList),
    ariaLabel: t("core.attachment.filters.view_type.items.list"),
  },
  {
    value: "grid",
    icon: markRaw(IconGrid),
    ariaLabel: t("core.attachment.filters.view_type.items.grid"),
  },
]);

const viewType = useLocalStorage("attachment-view-type", "list");

// Route query action
const routeQueryAction = useRouteQuery<string | undefined>("action");

onMounted(() => {
  if (routeQueryAction.value === "upload") {
    uploadVisible.value = true;
  }
  if (nameQuery.value) {
    detailVisible.value = true;
  }
});

const nameQuery = useRouteQuery<string | undefined>("name");

watch(
  () => selectedAttachment.value,
  () => {
    if (selectedAttachment.value) {
      nameQuery.value = selectedAttachment.value.metadata.name;
    }
  }
);
</script>
<template>
  <AttachmentDetailModal
    v-if="detailVisible"
    :name="selectedAttachment?.metadata.name || nameQuery"
    @close="onDetailModalClose"
  >
    <template #actions>
      <VButton
        :label="$t('core.common.buttons.previous')"
        variant="ghost"
        shape="circle"
        size="sm"
        @click="handleSelectPrevious"
      >
        <template #icon>
          <IconArrowLeft />
        </template>
      </VButton>
      <VButton
        :label="$t('core.common.buttons.next')"
        variant="ghost"
        shape="circle"
        size="sm"
        @click="handleSelectNext"
      >
        <template #icon>
          <IconArrowRight />
        </template>
      </VButton>
    </template>
  </AttachmentDetailModal>
  <AttachmentUploadModal
    v-if="uploadVisible"
    :initial-group-name="
      selectedGroup === 'ungrouped' ? undefined : selectedGroup
    "
    :initial-policy-name="selectedPolicy"
    @close="onUploadModalClose"
  />
  <AttachmentPoliciesModal
    v-if="policyVisible"
    @close="policyVisible = false"
  />
  <VPageShell>
    <template #header>
      <VPageHeader :title="$t('core.attachment.title')">
        <template #icon>
          <IconFolder />
        </template>
        <template #actions>
          <VButton v-permission="['*']" size="sm" @click="policyVisible = true">
            <template #icon>
              <IconDatabase2Line />
            </template>
            {{ $t("core.attachment.actions.storage_policies") }}
          </VButton>
          <VButton
            v-permission="['system:attachments:manage']"
            color="primary"
            @click="uploadVisible = true"
          >
            <template #icon>
              <IconUpload />
            </template>
            {{ $t("core.common.buttons.upload") }}
          </VButton>
        </template>
      </VPageHeader>
    </template>

    <div class="flex flex-col gap-2 sm:flex-row!">
      <div class="w-full">
        <VCard :flush="viewType === 'list'">
          <template #toolbar>
            <VListToolbar
              :selectable="canManageAttachments"
              :selected-count="selectedAttachmentNames.size"
              :item-count="attachments?.length || 0"
              :refreshing="isFetching"
              :select-all-label="
                $t('core.attachment.select_modal.operations.select_page.button')
              "
              @select-all-change="handleCheckAll"
              @clear-filters="resetAllFilters"
            >
              <template #search>
                <SearchInput v-model="keyword" />
              </template>
              <template #batchActions>
                <div class="flex min-w-0 items-center">
                  <div class="hidden items-center gap-2 xl:flex!">
                    <VButton color="danger" @click="handleDeleteInBatch">
                      {{ $t("core.common.buttons.delete") }}
                    </VButton>
                    <VButton @click="selectedAttachmentNames.clear()">
                      {{
                        $t("core.attachment.operations.deselect_items.button")
                      }}
                    </VButton>
                    <VDropdown v-if="groups?.length">
                      <VButton>
                        {{ $t("core.attachment.operations.move.button") }}
                      </VButton>
                      <template #popper>
                        <VDropdownItem
                          v-for="group in groups"
                          :key="group.metadata.name"
                          @click="handleMove(group)"
                        >
                          {{ group.spec.displayName }}
                        </VDropdownItem>
                      </template>
                    </VDropdown>
                  </div>
                  <div class="xl:hidden!">
                    <VDropdown placement="bottom-start" :distance="4">
                      <VButton
                        :label="$t('core.common.buttons.more')"
                        variant="ghost"
                        size="sm"
                        shape="circle"
                      >
                        <template #icon>
                          <IconMore />
                        </template>
                      </VButton>
                      <template #popper>
                        <VDropdownItem
                          type="danger"
                          @click="handleDeleteInBatch"
                        >
                          {{ $t("core.common.buttons.delete") }}
                        </VDropdownItem>
                        <VDropdownItem @click="selectedAttachmentNames.clear()">
                          {{
                            $t(
                              "core.attachment.operations.deselect_items.button"
                            )
                          }}
                        </VDropdownItem>
                        <VDropdown v-if="groups?.length">
                          <VDropdownItem>
                            {{ $t("core.attachment.operations.move.button") }}
                            <template #suffix-icon>
                              <IconArrowRight />
                            </template>
                          </VDropdownItem>
                          <template #popper>
                            <VDropdownItem
                              v-for="group in groups"
                              :key="group.metadata.name"
                              @click="handleMove(group)"
                            >
                              {{ group.spec.displayName }}
                            </VDropdownItem>
                          </template>
                        </VDropdown>
                      </template>
                    </VDropdown>
                  </div>
                </div>
              </template>
              <template #filters>
                <VFilterDropdown
                  v-model="selectedPolicy"
                  :label="$t('core.attachment.filters.storage_policy.label')"
                  show-clear-option
                  :clear-label="t('core.common.filters.item_labels.all')"
                  :options="
                    policies?.map((policy) => {
                      return {
                        label: policy.spec.displayName,
                        value: policy.metadata.name,
                      };
                    }) || []
                  "
                />
                <VFilterDropdown
                  v-model="selectedAccepts"
                  :label="$t('core.attachment.filters.accept.label')"
                  show-clear-option
                  :clear-label="t('core.common.filters.item_labels.all')"
                  :options="[
                    {
                      label: t('core.attachment.filters.accept.items.image'),
                      value: 'image/*',
                    },
                    {
                      label: t('core.attachment.filters.accept.items.audio'),
                      value: 'audio/*',
                    },
                    {
                      label: t('core.attachment.filters.accept.items.video'),
                      value: 'video/*',
                    },
                    {
                      label: t('core.attachment.filters.accept.items.file'),
                      value: 'text/*,application/*',
                    },
                  ]"
                />
                <HasPermission :permissions="['system:users:view']">
                  <UserFilterDropdown
                    v-model="selectedUser"
                    :label="$t('core.attachment.filters.owner.label')"
                  />
                </HasPermission>
                <VFilterDropdown
                  v-model="selectedSort"
                  :label="$t('core.common.filters.labels.sort')"
                  show-clear-option
                  :clear-label="t('core.common.filters.item_labels.default')"
                  :options="[
                    {
                      label: t(
                        'core.attachment.filters.sort.items.create_time_desc'
                      ),
                      value: 'metadata.creationTimestamp,desc',
                    },
                    {
                      label: t(
                        'core.attachment.filters.sort.items.create_time_asc'
                      ),
                      value: 'metadata.creationTimestamp,asc',
                    },
                    {
                      label: t(
                        'core.attachment.filters.sort.items.display_name_desc'
                      ),
                      value: 'spec.displayName,desc',
                    },
                    {
                      label: t(
                        'core.attachment.filters.sort.items.display_name_asc'
                      ),
                      value: 'spec.displayName,asc',
                    },
                    {
                      label: t('core.attachment.filters.sort.items.size_desc'),
                      value: 'spec.size,desc',
                    },
                    {
                      label: t('core.attachment.filters.sort.items.size_asc'),
                      value: 'spec.size,asc',
                    },
                  ]"
                />
              </template>
              <template #actions>
                <VSegmentedControl
                  v-model="viewType"
                  :aria-label="$t('core.attachment.filters.view_type.label')"
                  :options="viewTypes"
                  size="xs"
                />
                <VButton
                  :label="$t('core.common.buttons.refresh')"
                  variant="ghost"
                  size="sm"
                  @click="handleFetchAttachments()"
                >
                  <template #icon>
                    <IconRefreshLine :class="{ 'animate-spin': isFetching }" />
                  </template>
                </VButton>
              </template>
            </VListToolbar>
          </template>

          <div :style="`${viewType === 'list' ? 'padding:12px 16px 0' : ''}`">
            <AttachmentGroupList @select="handleReset" />
          </div>

          <VLoading v-if="isLoading" />

          <Transition v-else-if="!attachments?.length" appear name="fade">
            <VEmpty
              :message="
                hasActiveFilters
                  ? $t('core.attachment.empty.filtered.message')
                  : $t('core.attachment.empty.message')
              "
              :title="
                hasActiveFilters
                  ? $t('core.attachment.empty.filtered.title')
                  : $t('core.attachment.empty.title')
              "
            >
              <template #actions>
                <VSpace>
                  <VButton
                    v-if="hasActiveFilters"
                    color="primary"
                    @click="resetAllFilters"
                  >
                    {{ $t("core.attachment.empty.clear_filters") }}
                  </VButton>
                  <template v-else>
                    <VButton
                      v-permission="['system:attachments:manage']"
                      color="primary"
                      @click="uploadVisible = true"
                    >
                      <template #icon>
                        <IconUpload />
                      </template>
                      {{ $t("core.attachment.empty.actions.upload") }}
                    </VButton>
                    <VButton @click="handleFetchAttachments">
                      {{ $t("core.common.buttons.refresh") }}
                    </VButton>
                  </template>
                </VSpace>
              </template>
            </VEmpty>
          </Transition>

          <div v-else>
            <Transition v-if="viewType === 'grid'" appear name="fade">
              <div
                class="mt-2 grid grid-cols-3 gap-x-2 gap-y-3 sm:grid-cols-3 md:grid-cols-6! xl:grid-cols-8! 2xl:grid-cols-12!"
                role="list"
              >
                <AttachmentGridListItem
                  v-for="attachment in attachments"
                  :key="attachment.metadata.name"
                  :attachment="attachment"
                  :is-selected="isChecked(attachment)"
                  @click="handleClickItem(attachment)"
                  @select="handleSelect(attachment)"
                />
              </div>
            </Transition>
            <Transition v-if="viewType === 'list'" appear name="fade">
              <VEntityContainer>
                <AttachmentListItem
                  v-for="attachment in attachments"
                  :key="attachment.metadata.name"
                  :attachment="attachment"
                  :is-selected="isChecked(attachment)"
                  @select="handleSelect"
                  @open-detail="handleClickItem"
                />
              </VEntityContainer>
            </Transition>
          </div>

          <template #footer>
            <VPagination
              v-model:page="page"
              v-model:size="size"
              :total="total"
              :size-options="[60, 120, 200]"
            />
          </template>
        </VCard>
      </div>
    </div>
  </VPageShell>
</template>
