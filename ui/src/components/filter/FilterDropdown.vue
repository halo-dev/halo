<script lang="ts" setup>
import { IconArrowDown, VDropdown, VDropdownItem } from "@halo-dev/components";
import { computed } from "vue";

const props = withDefaults(
  defineProps<{
    items: {
      label: string;
      value?: string | boolean | number;
    }[];
    label: string;
    modelValue?: string | boolean | number;
  }>(),
  {
    modelValue: undefined,
  }
);

const emit = defineEmits<{
  (
    event: "update:modelValue",
    modelValue: string | boolean | number | undefined
  ): void;
}>();

const selectedItem = computed(() => {
  return props.items.find((item) => item.value === props.modelValue);
});

function handleSelect(item: {
  label: string;
  value?: string | boolean | number;
}) {
  if (item.value === props.modelValue) {
    emit("update:modelValue", undefined);
    return;
  }
  emit("update:modelValue", item.value);
}
</script>

<template>
  <VDropdown>
    <div
      class="hover:text-foreground flex cursor-pointer items-center text-sm select-none"
      :class="
        modelValue !== undefined
          ? 'text-foreground font-semibold'
          : 'text-foreground-secondary'
      "
    >
      <span v-if="!selectedItem" class="mr-0.5">
        {{ label }}
      </span>
      <span v-else class="mr-0.5"> {{ label }}：{{ selectedItem.label }} </span>
      <span>
        <IconArrowDown />
      </span>
    </div>
    <template #popper>
      <VDropdownItem
        v-for="(item, index) in items"
        :key="index"
        checkable
        :selected="item.value === modelValue"
        @click="handleSelect(item)"
      >
        {{ item.label }}
      </VDropdownItem>
    </template>
  </VDropdown>
</template>
