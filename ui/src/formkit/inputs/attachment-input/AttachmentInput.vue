<script lang="ts" setup>
import type { FormKitFrameworkContext } from "@formkit/core";
import { IconFolder } from "@halo-dev/components";
import { utils, type AttachmentLike } from "@halo-dev/ui-shared";
import { ref, type PropType } from "vue";

const props = defineProps({
  context: {
    type: Object as PropType<FormKitFrameworkContext>,
    required: true,
  },
});

const attachmentSelectorModalVisible = ref(false);

const onInput = (e: Event) => {
  props.context.handlers.DOMInput(e);
};

const onAttachmentSelect = (attachments: AttachmentLike[]) => {
  if (!attachments.length) {
    return;
  }
  const attachment = attachments[0];
  props.context.node.input(utils.attachment.getUrl(attachment));
};
</script>

<template>
  <input
    :id="context.id"
    :value="context._value"
    :class="context.classes.input"
    :name="context.node.name"
    v-bind="context.attrs"
    type="text"
    @blur="context.handlers.blur()"
    @input="onInput"
  />

  <HasPermission
    :permissions="['uc:attachments:manage', 'system:attachments:view']"
  >
    <button
      :aria-label="$t('core.formkit.attachment.operations.select')"
      class="group flex h-full cursor-pointer items-center border-l px-[var(--ui-control-padding-x-md)] transition-all hover:bg-gray-100"
      type="button"
      @click="attachmentSelectorModalVisible = true"
    >
      <IconFolder
        aria-hidden="true"
        class="h-4 w-4 text-gray-500 group-hover:text-gray-700"
      />
    </button>
  </HasPermission>

  <AttachmentSelectorModal
    v-if="attachmentSelectorModalVisible"
    :accepts="context.accepts as string[]"
    :min="1"
    :max="1"
    @select="onAttachmentSelect"
    @close="attachmentSelectorModalVisible = false"
  />
</template>
