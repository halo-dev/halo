<script lang="ts" setup>
import {
  VButton,
  VCard,
  VEmpty,
  VEntityContainer,
  VFilterDropdown,
  VListToolbar,
  VLoading,
  VPagination,
} from "@halo-dev/components";
import { computed, ref, toRefs, watch } from "vue";
import UserFilterDropdown from "@/components/filter/UserFilterDropdown.vue";
import useCommentsFetch from "../composables/use-comments-fetch";
import CommentListItem from "./CommentListItem.vue";

const props = defineProps<{
  subjectRefKey: string;
}>();

const { subjectRefKey } = toRefs(props);

const selectedApprovedStatus = ref();
const selectedSort = ref();
const selectedUser = ref();
const page = ref(1);
const size = ref(20);
const keyword = ref("");

const {
  data: comments,
  isLoading,
  isFetching,
  refetch,
} = useCommentsFetch(
  "core:comments:with-subject",
  page,
  size,
  selectedApprovedStatus,
  selectedSort,
  selectedUser,
  keyword,
  subjectRefKey
);

watch(
  () => [
    selectedApprovedStatus.value,
    selectedSort.value,
    selectedUser.value,
    keyword.value,
  ],
  () => {
    page.value = 1;
  }
);

const hasActiveFilters = computed(
  () =>
    selectedApprovedStatus.value !== undefined ||
    selectedSort.value !== undefined ||
    selectedUser.value !== undefined ||
    !!keyword.value.trim()
);

function resetAllFilters() {
  selectedApprovedStatus.value = undefined;
  selectedSort.value = undefined;
  selectedUser.value = undefined;
  keyword.value = "";
}
</script>
<template>
  <div>
    <VCard flush>
      <template #toolbar>
        <VListToolbar
          :selectable="false"
          :refreshing="isFetching"
          @refresh="refetch"
          @clear-filters="resetAllFilters"
        >
          <template #search>
            <SearchInput v-model="keyword" />
          </template>
          <template #filters>
            <VFilterDropdown
              v-model="selectedApprovedStatus"
              :label="$t('core.common.filters.labels.status')"
              show-clear-option
              :clear-label="$t('core.common.filters.item_labels.all')"
              :options="[
                {
                  label: $t('core.comment.filters.status.items.approved'),
                  value: 'true',
                },
                {
                  label: $t('core.comment.filters.status.items.pending_review'),
                  value: 'false',
                },
              ]"
            />
            <HasPermission :permissions="['system:users:view']">
              <UserFilterDropdown
                v-model="selectedUser"
                :label="$t('core.comment.filters.owner.label')"
              />
            </HasPermission>
            <VFilterDropdown
              v-model="selectedSort"
              :label="$t('core.common.filters.labels.sort')"
              show-clear-option
              :clear-label="$t('core.common.filters.item_labels.default')"
              :options="[
                {
                  label: $t(
                    'core.comment.filters.sort.items.last_reply_time_desc'
                  ),
                  value: 'status.lastReplyTime,desc',
                },
                {
                  label: $t(
                    'core.comment.filters.sort.items.last_reply_time_asc'
                  ),
                  value: 'status.lastReplyTime,asc',
                },
                {
                  label: $t('core.comment.filters.sort.items.reply_count_desc'),
                  value: 'status.replyCount,desc',
                },
                {
                  label: $t('core.comment.filters.sort.items.reply_count_asc'),
                  value: 'status.replyCount,asc',
                },
                {
                  label: $t('core.comment.filters.sort.items.create_time_desc'),
                  value: 'metadata.creationTimestamp,desc',
                },
                {
                  label: $t('core.comment.filters.sort.items.create_time_asc'),
                  value: 'metadata.creationTimestamp,asc',
                },
              ]"
            />
          </template>
        </VListToolbar>
      </template>
      <VLoading v-if="isLoading" />
      <Transition v-else-if="!comments?.items.length" appear name="fade">
        <VEmpty
          :message="
            hasActiveFilters
              ? $t('core.comment.empty.filtered.message')
              : $t('core.comment.empty.message')
          "
          :title="
            hasActiveFilters
              ? $t('core.comment.empty.filtered.title')
              : $t('core.comment.empty.title')
          "
        >
          <template #actions>
            <VButton
              v-if="hasActiveFilters"
              color="primary"
              @click="resetAllFilters"
            >
              {{ $t("core.comment.empty.clear_filters") }}
            </VButton>
            <VButton v-else @click="refetch()">
              {{ $t("core.common.buttons.refresh") }}
            </VButton>
          </template>
        </VEmpty>
      </Transition>
      <Transition v-else appear name="fade">
        <VEntityContainer>
          <CommentListItem
            v-for="comment in comments.items"
            :key="comment.comment.metadata.name"
            :comment="comment"
          >
          </CommentListItem>
        </VEntityContainer>
      </Transition>
    </VCard>
    <div class="mt-4">
      <VPagination
        v-model:page="page"
        v-model:size="size"
        :total="comments?.total || 0"
        :size-options="[20, 30, 50, 100]"
      />
    </div>
  </div>
</template>
