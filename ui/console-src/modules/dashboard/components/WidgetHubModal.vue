<script setup lang="ts">
import {
  VButton,
  VModal,
  VSegmentedControl,
  type SegmentedControlOption,
} from "@halo-dev/components";
import { utils, type DashboardWidgetDefinition } from "@halo-dev/ui-shared";
import { computed, inject, ref, useTemplateRef, type ComputedRef } from "vue";
import { useI18n } from "vue-i18n";

const { t } = useI18n();

const emit = defineEmits<{
  (event: "close"): void;
  (event: "add-widget", widget: DashboardWidgetDefinition): void;
}>();

const modal = useTemplateRef<InstanceType<typeof VModal> | null>("modal");

const activeId = ref("");

const availableWidgetDefinitions = inject<
  ComputedRef<DashboardWidgetDefinition[]>
>("availableWidgetDefinitions");

const groupedWidgetDefinitions = computed(() => {
  const filteredWidgets = availableWidgetDefinitions?.value?.filter(
    (widget) => activeId.value === "" || widget.group === activeId.value
  );

  const groups = filteredWidgets?.reduce(
    (acc, widget) => {
      const key = `${widget.defaultSize.w}-${widget.defaultSize.h}`;
      if (!acc[key]) {
        acc[key] = [];
      }
      acc[key].push(widget);
      return acc;
    },
    {} as Record<string, DashboardWidgetDefinition[]>
  );

  return Object.entries(groups || {})
    .map(([key, widgets]) => {
      const [w, h] = key.split("-").map(Number);
      return { w, h, widgets };
    })
    .sort((a, b) => {
      if (a.w !== b.w) {
        return a.w - b.w;
      }
      return a.h - b.h;
    })
    .map((group) => group.widgets);
});

const groupWidgetDefinitions = computed(() => {
  return availableWidgetDefinitions?.value?.reduce(
    (acc, item) => {
      acc[item.group] = acc[item.group] || [];
      acc[item.group].push(item);
      return acc;
    },
    {} as Record<string, DashboardWidgetDefinition[]>
  );
});

const groupWidgetDefinitionsKeys = computed(() => {
  return Object.keys(groupWidgetDefinitions.value || {});
});

const groupControlOptions = computed<SegmentedControlOption<string>[]>(() => {
  return [
    { value: "", label: t("core.common.text.all") },
    ...groupWidgetDefinitionsKeys.value.map((group) => ({
      value: group,
      label: t(group, group),
    })),
  ];
});
</script>

<template>
  <VModal
    ref="modal"
    height="calc(100vh - 20px)"
    :width="1380"
    :layer-closable="true"
    :title="$t('core.dashboard_designer.widgets_modal.title')"
    mount-to-body
    @close="emit('close')"
  >
    <div class="overflow-x-auto py-1">
      <VSegmentedControl
        v-model="activeId"
        :options="groupControlOptions"
        :aria-label="$t('core.dashboard_designer.widgets_modal.title')"
      />
    </div>
    <div class="-m-2 mt-4 flex flex-col gap-5">
      <div
        v-for="(group, index) in groupedWidgetDefinitions"
        :key="index"
        class="flex flex-wrap"
      >
        <template v-for="item in group" :key="item.id">
          <div
            v-if="
              (activeId === '' || item.group === activeId) &&
              utils.permission.has(item.permissions || [])
            "
            role="button"
            tabindex="0"
            :aria-label="`${t('core.dashboard_designer.actions.add_widget')} ${t(item.group)}`"
            :style="{
              width: `${item.defaultSize.w * 100}px`,
              height: `${item.defaultSize.h * 36}px`,
            }"
            class="focus-visible:ring-ring cursor-pointer p-2 focus-visible:ring-2 focus-visible:outline-hidden"
            @click="emit('add-widget', item)"
            @keydown.enter.prevent="emit('add-widget', item)"
            @keydown.space.prevent="emit('add-widget', item)"
          >
            <div class="pointer-events-none h-full w-full" inert>
              <component
                :is="item.component"
                preview-mode
                :config="item.defaultConfig"
              />
            </div>
          </div>
        </template>
      </div>
    </div>
    <template #footer>
      <VButton @click="modal?.close()">
        {{ $t("core.common.buttons.close") }}
      </VButton>
    </template>
  </VModal>
</template>
