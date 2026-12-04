<script setup lang="ts">
import ActionButton from "@console/modules/dashboard/components/ActionButton.vue";
import WidgetConfigFormModal from "@console/modules/dashboard/components/WidgetConfigFormModal.vue";
import { IconCloseCircle, IconSettings } from "@halo-dev/components";
import { utils, type DashboardWidgetDefinition } from "@halo-dev/ui-shared";
import { computed, inject, ref, type ComputedRef } from "vue";
import type { SimpleWidget } from "../types";

const props = defineProps<{
  item: SimpleWidget;
}>();

const emit = defineEmits<{
  (e: "remove"): void;
  (e: "update:config", config: Record<string, unknown>): void;
}>();

const availableWidgetDefinitions = inject<
  ComputedRef<DashboardWidgetDefinition[]>
>("availableWidgetDefinitions");

const widgetDefinition = computed(() => {
  return availableWidgetDefinitions?.value?.find(
    (definition) => definition.id === props.item.id
  );
});

const defaultSize = computed(() => {
  return widgetDefinition.value?.defaultSize || { w: 1, h: 1 };
});

const configModalVisible = ref(false);

function handleSaveConfig(config: Record<string, unknown>) {
  emit("update:config", config);
  configModalVisible.value = false;
}
</script>
<template>
  <div
    v-if="utils.permission.has(widgetDefinition?.permissions || [])"
    class="group/grid-item relative"
    :style="{
      width: `${defaultSize.w * 100}px`,
      height: `${defaultSize.h * 36}px`,
    }"
  >
    <component
      :is="widgetDefinition?.component"
      edit-mode
      :config="item.config"
      @update:config="handleSaveConfig"
    />
    <div
      class="bg-surface-muted pointer-events-none absolute top-0 right-0 inline-flex h-8 items-center overflow-hidden rounded-tr-lg opacity-0 transition-opacity group-hover/grid-item:pointer-events-auto group-hover/grid-item:opacity-100 focus-within:pointer-events-auto focus-within:opacity-100"
    >
      <slot name="actions" />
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
  </div>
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
