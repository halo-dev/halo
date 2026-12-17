<script lang="ts" setup>
import { getNode } from "@formkit/core";
import { IconCloseCircle } from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { nextTick, watch } from "vue";

const props = withDefaults(
  defineProps<{
    placeholder?: string;
    modelValue: string;
    sync?: boolean;
  }>(),
  {
    placeholder: undefined,
    sync: false,
  }
);

const emit = defineEmits<{
  (event: "update:modelValue", modelValue: string): void;
}>();

const id = `search-input-${utils.id.uuid()}`;

function handleReset() {
  emit("update:modelValue", "");
}

function onKeywordChange() {
  const keywordNode = getNode(id);
  if (keywordNode) {
    emit("update:modelValue", keywordNode._value as string);
  }
}

function onInput(value?: unknown) {
  if (props.sync) {
    emit("update:modelValue", (value || "") as string);
  }
}

watch(
  () => props.modelValue,
  async (value) => {
    await nextTick();
    const node = getNode(id);

    if (node && node._value !== value) {
      await node.input(value);
    }
  },
  { flush: "post" }
);
</script>

<template>
  <FormKit
    :id="id"
    outer-class="w-full sm:w-auto!"
    :placeholder="placeholder || $t('core.common.placeholder.search')"
    type="text"
    name="keyword"
    :model-value="modelValue"
    ignore
    @update:model-value="onInput"
    @keyup.enter="onKeywordChange"
  >
    <template v-if="modelValue" #suffix>
      <button
        :aria-label="$t('core.common.buttons.clear')"
        class="group bg-surface hover:bg-surface-hover focus-visible:ring-ring flex h-full cursor-pointer items-center px-2 transition-all focus-visible:ring-2 focus-visible:outline-hidden focus-visible:ring-inset"
        type="button"
        @click="handleReset"
      >
        <IconCloseCircle
          aria-hidden="true"
          class="text-foreground-muted group-hover:text-foreground-secondary h-4 w-4"
        />
      </button>
    </template>
  </FormKit>
</template>
