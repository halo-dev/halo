<script setup lang="ts">
import { IconCloseCircle, IconSettings } from "@halo-dev/components";
import {
  utils,
  type DashboardWidget,
  type DashboardWidgetDefinition,
} from "@halo-dev/ui-shared";
import { computed, inject, ref, type ComputedRef } from "vue";
import ActionButton from "./ActionButton.vue";
import WidgetConfigFormModal from "./WidgetConfigFormModal.vue";

const props = defineProps<{
  item: DashboardWidget;
}>();

const emit = defineEmits<{
  (e: "remove"): void;
  (e: "update", item: DashboardWidget): void;
}>();

const availableWidgetDefinitions = inject<
  ComputedRef<DashboardWidgetDefinition[]>
>("availableWidgetDefinitions");

const widgetDefinition = computed(() => {
  return availableWidgetDefinitions?.value?.find(
    (definition) => definition.id === props.item.id
  );
});

const configModalVisible = ref(false);

function handleSaveConfig(config: Record<string, unknown>) {
  emit("update", {
    ...props.item,
    config,
  });
  configModalVisible.value = false;
}
</script>
<template>
  <grid-item
    v-if="utils.permission.has(item.permissions || [])"
    :key="item.i"
    class="group/grid-item"
    :h="item.h"
    :i="item.i"
    :w="item.w"
    :x="item.x"
    :y="item.y"
    :min-w="item.minW"
    :min-h="item.minH"
    :max-w="item.maxW"
    :max-h="item.maxH"
  >
    <component
      :is="widgetDefinition?.component"
      edit-mode
      :config="item.config"
      @update:config="handleSaveConfig"
    />
    <div
      class="bg-surface-muted pointer-events-none absolute top-0 right-0 z-[100] inline-flex h-8 items-center overflow-hidden rounded-tr-lg opacity-0 transition-opacity group-hover/grid-item:pointer-events-auto group-hover/grid-item:opacity-100 focus-within:pointer-events-auto focus-within:opacity-100"
    >
      <ActionButton
        v-if="widgetDefinition?.configFormKitSchema"
        class="bg-inverse"
        :aria-label="$t('core.dashboard_designer.config_modal.title')"
        @click="configModalVisible = true"
      >
        <IconSettings />
      </ActionButton>
      <ActionButton
        class="bg-danger"
        :aria-label="$t('core.common.buttons.remove')"
        @click="emit('remove')"
      >
        <IconCloseCircle />
      </ActionButton>
    </div>
  </grid-item>
  <WidgetConfigFormModal
    v-if="
      widgetDefinition &&
      widgetDefinition.configFormKitSchema &&
      configModalVisible
    "
    :widget-definition="widgetDefinition"
    :config="item.config"
    @close="configModalVisible = false"
    @save="handleSaveConfig"
  />
</template>
