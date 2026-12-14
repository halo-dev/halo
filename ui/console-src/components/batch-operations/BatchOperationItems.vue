<script setup lang="ts" generic="T">
import {
  utils,
  type BatchOperationContext,
  type BatchOperationItem,
} from "@halo-dev/ui-shared";
import { computed } from "vue";

const props = defineProps<{
  operations: BatchOperationItem<T>[];
  context: BatchOperationContext<T>;
}>();

const visibleOperations = computed(() => {
  return props.operations.filter(
    (operation) =>
      !operation.hidden && utils.permission.has(operation.permissions || [])
  );
});

async function handleAction(operation: BatchOperationItem<T>) {
  try {
    await operation.action?.(props.context);
  } catch (error) {
    console.error("Error executing batch operation:", error);
  }
}
</script>

<template>
  <component
    :is="operation.component"
    v-for="(operation, index) in visibleOperations"
    :key="index"
    v-bind="operation.props"
    @click="handleAction(operation)"
  >
    {{ operation.label }}
  </component>
</template>
