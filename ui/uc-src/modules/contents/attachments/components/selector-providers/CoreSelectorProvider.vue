<script setup lang="ts">
import { ucApiClient, type Attachment } from "@halo-dev/api-client";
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
  VFilterDropdown,
  VListToolbar,
  VLoading,
  VPagination,
  VSegmentedControl,
  VSpace,
  type SegmentedControlOption,
} from "@halo-dev/components";
import type { AttachmentLike } from "@halo-dev/ui-shared";
import { useQuery } from "@tanstack/vue-query";
import { useLocalStorage } from "@vueuse/core";
import { throttle } from "es-toolkit/compat";
import { computed, markRaw, nextTick, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import AttachmentGridListItem from "@/components/attachment/AttachmentGridListItem.vue";
import type { UppyUploadSuccessResponse } from "@/components/upload/types";
import { matchMediaTypes } from "@/utils/media-type";
import AttachmentDetailModal from "../AttachmentDetailModal.vue";
import AttachmentSelectorListItem from "./components/AttachmentSelectorListItem.vue";

const { t } = useI18n();

const props = withDefaults(
  defineProps<{
    selected?: AttachmentLike[];
    accepts?: string[];
    min?: number;
    max?: number;
  }>(),
  {
    selected: () => [],
    accepts: () => ["*/*"],
    min: undefined,
    max: undefined,
  }
);

const emit = defineEmits<{
  (event: "update:selected", attachments: AttachmentLike[]): void;
  (event: "change-provider", providerId: string): void;
}>();

const page = ref(1);
const size = ref(60);
const keyword = ref("");
const selectedSort = ref();

const hasActiveFilters = computed(
  () => !!selectedSort.value || !!keyword.value.trim()
);

function resetAllFilters() {
  selectedSort.value = undefined;
  keyword.value = "";
}

const {
  data,
  isFetching,
  isLoading,
  refetch: handleFetchAttachments,
} = useQuery({
  queryKey: [
    "uc:attachments:my",
    props.accepts,
    page,
    size,
    keyword,
    selectedSort,
  ],
  queryFn: async () => {
    const { data } = await ucApiClient.storage.attachment.listMyAttachments({
      accepts: props.accepts,
      page: page.value,
      size: size.value,
      keyword: keyword.value,
      sort: [selectedSort.value],
    });
    return data;
  },
});

const throttledFetchAttachments = throttle(handleFetchAttachments, 1000, {
  leading: false,
  trailing: true,
});

// Upload
const uploadVisible = ref(false);

// Select
const selectedAttachment = ref<Attachment>();
const selectedAttachmentNames = ref<Set<string>>(new Set<string>());

const selectedAttachments = computed(() => {
  return data.value?.items.filter((attachment) =>
    selectedAttachmentNames.value.has(attachment.metadata.name)
  );
});

watch(
  () => selectedAttachments.value,
  (newValue) => {
    emit("update:selected", newValue || []);
  },
  {
    deep: true,
  }
);

const isChecked = (attachment: Attachment) => {
  return selectedAttachmentNames.value.has(attachment.metadata.name);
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

const handleSelect = async (attachment: Attachment | undefined) => {
  if (!attachment) return;
  if (selectedAttachmentNames.value.has(attachment.metadata.name)) {
    selectedAttachmentNames.value.delete(attachment.metadata.name);
    return;
  }
  selectedAttachmentNames.value.add(attachment.metadata.name);
};

// View type
const viewTypes = computed<SegmentedControlOption<string>[]>(() => [
  {
    value: "list",
    icon: markRaw(IconList),
    ariaLabel: t("core.uc_attachment.filters.view_type.items.list"),
  },
  {
    value: "grid",
    icon: markRaw(IconGrid),
    ariaLabel: t("core.uc_attachment.filters.view_type.items.grid"),
  },
]);

const viewType = useLocalStorage("attachment-selector-view-type", "grid");

// Detail modal
function handleOpenDetail(attachment: Attachment) {
  selectedAttachment.value = attachment;
}

function onDetailModalClose() {
  selectedAttachment.value = undefined;
}

const handleSelectPrevious = async () => {
  if (!data.value) return;

  const index = data.value.items.findIndex(
    (attachment) =>
      attachment.metadata.name === selectedAttachment.value?.metadata.name
  );

  if (index === undefined) return;

  if (index > 0) {
    selectedAttachment.value = data.value.items[index - 1];
    return;
  }

  if (index === 0 && data.value.hasPrevious) {
    page.value--;
    await nextTick();
    await handleFetchAttachments();
    selectedAttachment.value = data.value.items[data.value.items.length - 1];
  }
};

const handleSelectNext = async () => {
  if (!data.value) return;

  const index = data.value.items.findIndex(
    (attachment) =>
      attachment.metadata.name === selectedAttachment.value?.metadata.name
  );

  if (index === undefined) return;

  if (index < data.value.items.length - 1) {
    selectedAttachment.value = data.value.items[index + 1];
    return;
  }

  if (index === data.value.items.length - 1 && data.value.hasNext) {
    page.value++;
    await nextTick();
    await handleFetchAttachments();
    selectedAttachment.value = data.value.items[0];
  }
};

function handleSelectAll() {
  data.value?.items.forEach((attachment) => {
    if (!isDisabled(attachment) && !isChecked(attachment)) {
      handleSelect(attachment);
    }
  });
}

function handleDeselectAll() {
  selectedAttachmentNames.value.clear();
}

function onUploadDone() {
  handleFetchAttachments();
  uploadVisible.value = false;
}
function onUploaded(response: UppyUploadSuccessResponse) {
  if (response.body) {
    handleSelect(response.body as Attachment);
    page.value = 1;
    throttledFetchAttachments();
  }
}
</script>
<template>
  <div class="rounded-base bg-surface-subtle mb-3 block w-full px-3 py-2">
    <VListToolbar
      :selectable="false"
      :refreshing="isFetching"
      @refresh="handleFetchAttachments()"
      @clear-filters="resetAllFilters"
    >
      <template #search>
        <SearchInput v-model="keyword" />
      </template>
      <template #filters>
        <VFilterDropdown
          v-model="selectedSort"
          :label="$t('core.common.filters.labels.sort')"
          show-clear-option
          :clear-label="t('core.common.filters.item_labels.default')"
          :options="[
            {
              label: t(
                'core.uc_attachment.filters.sort.items.create_time_desc'
              ),
              value: 'metadata.creationTimestamp,desc',
            },
            {
              label: t('core.uc_attachment.filters.sort.items.create_time_asc'),
              value: 'metadata.creationTimestamp,asc',
            },
            {
              label: t(
                'core.uc_attachment.filters.sort.items.display_name_desc'
              ),
              value: 'spec.displayName,desc',
            },
            {
              label: t(
                'core.uc_attachment.filters.sort.items.display_name_asc'
              ),
              value: 'spec.displayName,asc',
            },
            {
              label: t('core.uc_attachment.filters.sort.items.size_desc'),
              value: 'spec.size,desc',
            },
            {
              label: t('core.uc_attachment.filters.sort.items.size_asc'),
              value: 'spec.size,asc',
            },
          ]"
        />
      </template>
      <template #actions>
        <div class="flex shrink-0 flex-nowrap items-center gap-2">
          <VSegmentedControl
            v-model="viewType"
            :aria-label="$t('core.uc_attachment.filters.view_type.label')"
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
        </div>
      </template>
    </VListToolbar>
  </div>

  <div class="mb-5 space-y-3">
    <VSpace>
      <VButton @click="uploadVisible = !uploadVisible">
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
          v-if="data?.items?.length"
          variant="ghost"
          @click="handleSelectAll"
        >
          {{
            $t("core.uc_attachment.select_modal.operations.select_page.button")
          }}
        </VButton>
        <VButton
          v-if="selectedAttachmentNames.size"
          variant="ghost"
          @click="handleDeselectAll"
        >
          {{ $t("core.uc_attachment.select_modal.operations.deselect.button") }}
        </VButton>
      </template>
    </VSpace>
    <Transition v-if="uploadVisible" appear name="fade">
      <UppyUpload
        endpoint="/apis/uc.api.storage.halo.run/v1alpha1/attachments/-/upload"
        width="100%"
        allow-file-name-editing
        :done-button-handler="onUploadDone"
        @uploaded="onUploaded"
      />
    </Transition>
  </div>

  <VLoading v-if="isLoading" />

  <VEmpty
    v-else-if="!data?.total"
    :message="
      hasActiveFilters
        ? $t('core.uc_attachment.empty.filtered.message')
        : $t('core.uc_attachment.empty.message')
    "
    :title="
      hasActiveFilters
        ? $t('core.uc_attachment.empty.filtered.title')
        : $t('core.uc_attachment.empty.title')
    "
  >
    <template #actions>
      <VSpace>
        <VButton
          v-if="hasActiveFilters"
          color="primary"
          @click="resetAllFilters"
        >
          {{ $t("core.uc_attachment.empty.clear_filters") }}
        </VButton>
        <template v-else>
          <VButton color="primary" @click="uploadVisible = true">
            <template #icon>
              <IconUpload />
            </template>
            {{ $t("core.uc_attachment.empty.actions.upload") }}
          </VButton>
          <VButton @click="handleFetchAttachments()">
            {{ $t("core.common.buttons.refresh") }}
          </VButton>
        </template>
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
          v-for="attachment in data.items"
          :key="attachment.metadata.name"
          :attachment="attachment"
          :is-selected="isChecked(attachment)"
          :is-disabled="isDisabled(attachment)"
          @select="handleSelect(attachment)"
          @click="handleSelect(attachment)"
        >
          <template #actions>
            <button
              :aria-label="$t('core.common.buttons.preview')"
              class="hover:text-primary mt-1 mr-1 hidden h-6 w-6 items-center justify-center rounded-sm text-white transition-all group-focus-within:flex! group-hover:flex! focus-visible:flex!"
              type="button"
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
            v-for="attachment in data.items"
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
      :total="data?.total || 0"
      :size-options="[60, 120, 200]"
    />
  </div>

  <AttachmentDetailModal
    v-if="selectedAttachment"
    :mount-to-body="true"
    :attachment="selectedAttachment"
    @close="onDetailModalClose"
  >
    <template #actions>
      <VButton
        v-if="isChecked(selectedAttachment)"
        :label="
          $t('core.uc_attachment.select_modal.operations.deselect.button')
        "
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
