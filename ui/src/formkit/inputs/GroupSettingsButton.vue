<script lang="ts" setup>
import type { FormKitFrameworkContext } from "@formkit/core";
import {
  coreApiClient,
  paginate,
  type Group,
  type GroupV1alpha1ApiListGroupRequest,
} from "@halo-dev/api-client";
import { IconSettings } from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import type { PropType } from "vue";
import { computed, defineAsyncComponent, ref, toRefs } from "vue";

const AttachmentGroupsModal = defineAsyncComponent(
  () =>
    import("@console/modules/contents/attachments/components/AttachmentGroupsModal.vue")
);

const props = defineProps({
  context: {
    type: Object as PropType<FormKitFrameworkContext>,
    required: true,
  },
});

const { context } = toRefs(props);

const modalVisible = ref(false);

const selectedName = computed(() => context.value._value as string | undefined);
const isDisabled = computed(() => !!context.value.disabled);

const onSelect = (groupName: string) => {
  context.value.node.input(groupName);
};

const onModalClose = async () => {
  modalVisible.value = false;
  const groups = await paginate<GroupV1alpha1ApiListGroupRequest, Group>(
    (params) => coreApiClient.storage.group.listGroup(params),
    {
      labelSelector: ["!halo.run/hidden"],
      sort: ["metadata.creationTimestamp,desc"],
      size: 1000,
    }
  );
  if (context.value.node.context) {
    context.value.node.context.attrs.options = groups.map((group) => ({
      value: group.metadata.name,
      label: group.spec.displayName,
    }));
  }
};
</script>

<template>
  <button
    v-if="utils.permission.has(['system:attachments:manage'])"
    v-tooltip="$t('core.attachment.groups_modal.title')"
    type="button"
    :aria-label="$t('core.attachment.groups_modal.title')"
    :disabled="isDisabled"
    data-select-suffix
    class="group focus-visible:ring-ring hover:bg-surface-hover focus-visible:bg-surface-hover flex w-10 shrink-0 cursor-pointer items-center justify-center self-stretch border-l transition-all select-none focus-visible:ring-2 focus-visible:outline-hidden focus-visible:ring-inset"
    @click="modalVisible = true"
  >
    <IconSettings
      class="text-foreground-muted group-hover:text-foreground-secondary h-4 w-4"
      aria-hidden="true"
    />
  </button>
  <AttachmentGroupsModal
    v-if="modalVisible"
    :selected-name="selectedName"
    @select="onSelect"
    @close="onModalClose"
  />
</template>
