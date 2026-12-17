<script lang="ts" setup>
import type { Attachment } from "@halo-dev/api-client";
import {
  IconArrowLeft,
  IconArrowRight,
  IconCheckboxCircle,
  IconCheckboxFill,
  IconClose,
  IconEye,
  IconGrid,
  IconList,
  IconRefreshLine,
  IconUpload,
  VButton,
  VEmpty,
  VEntityContainer,
  VFilterBar,
  VFilterDropdown,
  VListToolbar,
  VLoading,
  VPagination,
  VSegmentedControl,
  VSpace,
  type SegmentedControlOption,
} from "@halo-dev/components";
import type { AttachmentLike } from "@halo-dev/ui-shared";
import { useLocalStorage } from "@vueuse/core";
import { throttle } from "es-toolkit/compat";
import { computed, markRaw, ref, watch, watchEffect } from "vue";
import { useI18n } from "vue-i18n";
import AttachmentGridListItem from "@/components/attachment/AttachmentGridListItem.vue";
import { attachmentPolicyLabels } from "@/constants/labels";
import { matchMediaTypes } from "@/utils/media-type";
import { useAttachmentControl } from "../../composables/use-attachment";
import { useFetchAttachmentPolicy } from "../../composables/use-attachment-policy";
import AttachmentDetailModal from "../AttachmentDetailModal.vue";
import AttachmentUploadArea from "../AttachmentUploadArea.vue";
import AttachmentSelectorListItem from "./components/AttachmentSelectorListItem.vue";
import GroupFilter from "./components/GroupFilter.vue";
import PolicyFilter from "./components/PolicyFilter.vue";

const { t } = useI18n();

const props = withDefaults(
  defineProps<{
    selected: AttachmentLike[];
    accepts?: string[];
    min?: number;
    max?: number;
  }>(),
  {
    accepts: () => ["*/*"],
    min: undefined,
    max: undefined,
  }
);

const emit = defineEmits<{
  (event: "update:selected", attachments: AttachmentLike[]): void;
  (event: "change-provider", providerId: string): void;
}>();

const keyword = ref("");
const selectedGroup = ref();
const selectedPolicy = ref();
const selectedSort = ref();
const page = ref(1);
const size = ref(60);

const {
  attachments,
  isLoading,
  total,
  selectedAttachment,
  selectedAttachments,
  selectedAttachmentNames,
  handleFetchAttachments,
  handleSelect,
  handleSelectPrevious,
  handleSelectNext,
  isChecked,
  isFetching,
} = useAttachmentControl({
  groupName: selectedGroup,
  policyName: selectedPolicy,
  sort: selectedSort,
  accepts: computed(() => {
    return props.accepts;
  }),
  page,
  size,
  keyword,
});

const { data: allPolicies } = useFetchAttachmentPolicy();

const policies = computed(() => {
  return allPolicies.value?.filter((policy) => {
    return policy.metadata.labels?.[attachmentPolicyLabels.HIDDEN] !== "true";
  });
});

const throttledFetchAttachments = throttle(handleFetchAttachments, 1000, {
  leading: false,
  trailing: true,
});

watch(
  () => [
    selectedPolicy.value,
    selectedSort.value,
    keyword.value,
    selectedGroup.value,
  ],
  () => {
    page.value = 1;
  }
);

function handleClearExternalFilters() {
  selectedPolicy.value = undefined;
  selectedGroup.value = undefined;
}

const sortOptions = computed(() => [
  {
    label: t("core.attachment.filters.sort.items.create_time_desc"),
    value: "metadata.creationTimestamp,desc",
  },
  {
    label: t("core.attachment.filters.sort.items.create_time_asc"),
    value: "metadata.creationTimestamp,asc",
  },
  {
    label: t("core.attachment.filters.sort.items.display_name_desc"),
    value: "spec.displayName,desc",
  },
  {
    label: t("core.attachment.filters.sort.items.display_name_asc"),
    value: "spec.displayName,asc",
  },
  {
    label: t("core.attachment.filters.sort.items.size_desc"),
    value: "spec.size,desc",
  },
  {
    label: t("core.attachment.filters.sort.items.size_asc"),
    value: "spec.size,asc",
  },
]);

const hasActiveFilters = computed(
  () =>
    !!selectedPolicy.value ||
    !!selectedGroup.value ||
    !!selectedSort.value ||
    !!keyword.value.trim()
);

const externalFilterCount = computed(
  () => Number(!!selectedPolicy.value) + Number(!!selectedGroup.value)
);

function resetAllFilters() {
  selectedPolicy.value = undefined;
  selectedGroup.value = undefined;
  selectedSort.value = undefined;
  keyword.value = "";
}

const uploadVisible = ref(false);

watchEffect(() => {
  emit("update:selected", Array.from(selectedAttachments.value));
});

const handleOpenDetail = (attachment: Attachment) => {
  selectedAttachment.value = attachment;
};

const isDisabled = (attachment: Attachment) => {
  const isMatchMediaType = matchMediaTypes(
    attachment.spec.mediaType || "*/*",
    props.accepts
  );

  if (
    props.max !== undefined &&
    props.max <= selectedAttachmentNames.value.size &&
    !isChecked(attachment)
  ) {
    return true;
  }

  return !isMatchMediaType;
};

function onDetailModalClose() {
  selectedAttachment.value = undefined;
}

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

const viewType = useLocalStorage("attachment-selector-view-type", "grid");

function onUploadDone() {
  handleFetchAttachments();
  uploadVisible.value = false;
}

function onUploaded(attachment: Attachment) {
  handleSelect(attachment);
  page.value = 1;
  throttledFetchAttachments();
}

function handleSelectAll() {
  attachments.value?.forEach((attachment) => {
    if (!isDisabled(attachment) && !isChecked(attachment)) {
      handleSelect(attachment);
    }
  });
}

function handleDeselectAll() {
  selectedAttachments.value.forEach((attachment) => {
    handleSelect(attachment);
  });
}

function handleToggleUploadView() {
  if (uploadVisible.value) {
    uploadVisible.value = false;
    return;
  }

  if (!selectedPolicy.value) {
    selectedPolicy.value = policies.value?.[0].metadata.name;
  }

  uploadVisible.value = true;
}
</script>
<template>
  <div class="rounded-base bg-surface-subtle mb-3 block w-full px-3 py-2">
    <VListToolbar :selectable="false">
      <template #search>
        <SearchInput v-model="keyword" />
      </template>
      <template #actions>
        <VSpace spacing="sm">
          <VFilterBar
            :clear-label="$t('core.common.buttons.reset')"
            :external-filter-count="externalFilterCount"
            @clear="handleClearExternalFilters"
          >
            <VFilterDropdown
              v-model="selectedSort"
              :label="$t('core.common.filters.labels.sort')"
              show-clear-option
              :clear-label="t('core.common.filters.item_labels.default')"
              :options="sortOptions"
            />
          </VFilterBar>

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
        </VSpace>
      </template>
    </VListToolbar>
  </div>

  <div class="space-y-4">
    <PolicyFilter v-model="selectedPolicy" />
    <GroupFilter v-model="selectedGroup" />
  </div>

  <HasPermission :permissions="['system:attachments:manage']">
    <div class="my-5 space-y-3">
      <VSpace>
        <VButton @click="handleToggleUploadView">
          <template #icon>
            <IconUpload v-if="!uploadVisible" />
            <IconClose v-else />
          </template>
          {{
            uploadVisible
              ? $t("core.common.buttons.cancel_upload")
              : $t("core.common.buttons.upload")
          }}
        </VButton>
        <template
          v-if="(props.max === undefined || props.max > 1) && !uploadVisible"
        >
          <VButton
            v-if="attachments?.length"
            variant="ghost"
            @click="handleSelectAll"
          >
            {{
              $t("core.attachment.select_modal.operations.select_page.button")
            }}
          </VButton>
          <VButton
            v-if="selectedAttachments.length"
            variant="ghost"
            @click="handleDeselectAll"
          >
            {{ $t("core.attachment.select_modal.operations.deselect.button") }}
          </VButton>
        </template>
      </VSpace>

      <Transition v-if="uploadVisible" appear name="fade">
        <AttachmentUploadArea
          :policy-name="selectedPolicy"
          :group-name="selectedGroup"
          height="450px"
          @done="onUploadDone"
          @uploaded="onUploaded"
        />
      </Transition>
    </div>
  </HasPermission>

  <VLoading v-if="isLoading" />

  <VEmpty
    v-else-if="!attachments?.length"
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
      <VSpace v-if="hasActiveFilters">
        <VButton color="primary" @click="resetAllFilters">
          {{ $t("core.attachment.empty.clear_filters") }}
        </VButton>
      </VSpace>
      <VSpace v-else>
        <VButton color="primary" @click="handleToggleUploadView">
          <template #icon>
            <IconUpload />
          </template>
          {{ $t("core.attachment.empty.actions.upload") }}
        </VButton>
        <VButton @click="handleFetchAttachments">
          {{ $t("core.common.buttons.refresh") }}
        </VButton>
      </VSpace>
    </template>
  </VEmpty>

  <div v-else>
    <Transition v-if="viewType === 'grid'" appear name="fade">
      <div
        class="mt-2 grid grid-cols-3 gap-x-2 gap-y-3 sm:grid-cols-3 md:grid-cols-6! xl:grid-cols-8! 2xl:grid-cols-10!"
        role="list"
      >
        <AttachmentGridListItem
          v-for="attachment in attachments"
          :key="attachment.metadata.name"
          :attachment="attachment"
          :is-selected="isChecked(attachment)"
          :is-disabled="isDisabled(attachment)"
          @select="handleSelect(attachment)"
          @click="handleSelect(attachment)"
        >
          <template #actions>
            <button
              type="button"
              :aria-label="$t('core.common.buttons.preview')"
              class="hover:text-primary mt-1 mr-1 hidden h-6 w-6 cursor-pointer items-center justify-center rounded-sm p-0 text-white transition-all group-focus-within:flex! group-hover:flex! focus-visible:flex!"
              @click.stop="handleOpenDetail(attachment)"
            >
              <IconEye aria-hidden="true" class="h-6 w-6" />
            </button>
          </template>
        </AttachmentGridListItem>
      </div>
    </Transition>
    <Transition v-if="viewType === 'list'" appear name="fade">
      <div class="rounded-base overflow-hidden border">
        <VEntityContainer>
          <AttachmentSelectorListItem
            v-for="attachment in attachments"
            :key="attachment.metadata.name"
            :attachment="attachment"
            :is-selected="isChecked(attachment)"
            @select="handleSelect"
            @open-detail="handleOpenDetail"
          >
            <template #checkbox>
              <input
                :checked="isChecked(attachment)"
                :disabled="isDisabled(attachment)"
                :aria-label="attachment.spec.displayName"
                type="checkbox"
                @click="handleSelect(attachment)"
              />
            </template>
          </AttachmentSelectorListItem>
        </VEntityContainer>
      </div>
    </Transition>
  </div>

  <div class="mt-4">
    <VPagination
      v-model:page="page"
      v-model:size="size"
      :total="total"
      :size-options="[60, 120, 200]"
    />
  </div>
  <AttachmentDetailModal
    v-if="selectedAttachment"
    :mount-to-body="true"
    :name="selectedAttachment?.metadata.name"
    @close="onDetailModalClose"
  >
    <template #actions>
      <VButton
        v-if="isChecked(selectedAttachment)"
        :label="$t('core.attachment.select_modal.operations.deselect.button')"
        variant="ghost"
        shape="circle"
        size="sm"
        @click="handleSelect(selectedAttachment)"
      >
        <template #icon>
          <IconCheckboxFill />
        </template>
      </VButton>
      <VButton
        v-else
        :label="$t('core.common.buttons.select')"
        variant="ghost"
        shape="circle"
        size="sm"
        @click="handleSelect(selectedAttachment)"
      >
        <template #icon>
          <IconCheckboxCircle />
        </template>
      </VButton>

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
</template>
