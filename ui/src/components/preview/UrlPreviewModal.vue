<script lang="ts" setup>
import {
  IconComputer,
  IconLink,
  IconPhone,
  IconTablet,
  VButton,
  VLoading,
  VModal,
  VSegmentedControl,
  type SegmentedControlOption,
} from "@halo-dev/components";
import { computed, markRaw, ref, toRefs } from "vue";
import { useI18n } from "vue-i18n";

const { t } = useI18n();

const props = withDefaults(
  defineProps<{
    title?: string;
    url?: string;
  }>(),
  {
    title: undefined,
    url: "",
  }
);

const { url } = toRefs(props);

const emit = defineEmits<{
  (event: "close"): void;
}>();

const mockDevices = computed<SegmentedControlOption<string>[]>(() => [
  {
    value: "desktop",
    icon: markRaw(IconComputer),
    ariaLabel: t("core.common.devices.desktop"),
  },
  {
    value: "tablet",
    icon: markRaw(IconTablet),
    ariaLabel: t("core.common.devices.tablet"),
  },
  {
    value: "phone",
    icon: markRaw(IconPhone),
    ariaLabel: t("core.common.devices.phone"),
  },
]);
const deviceActiveId = ref("desktop");

const iframeClasses = computed(() => {
  if (deviceActiveId.value === "desktop") {
    return "w-full h-full";
  }
  if (deviceActiveId.value === "tablet") {
    return "w-2/3 h-2/3 ring-2 rounded-base ring-border";
  }
  return "aspect-[384/800] h-[min(50rem,100%)] ring-2 rounded-base ring-border";
});
</script>
<template>
  <VModal
    :body-class="['!p-0']"
    fullscreen
    :title="title"
    :layer-closable="true"
    @close="emit('close')"
  >
    <template #center>
      <VSegmentedControl
        v-model="deviceActiveId"
        :aria-label="$t('core.common.devices.label')"
        :options="mockDevices"
      />
    </template>
    <template #actions>
      <slot name="actions"></slot>
      <VButton
        as="a"
        :label="$t('core.common.buttons.open_in_new_window')"
        :href="url"
        variant="ghost"
        shape="circle"
        size="sm"
        target="_blank"
      >
        <template #icon>
          <IconLink />
        </template>
      </VButton>
    </template>
    <div
      class="flex h-full items-center justify-center"
      :class="{ 'p-4': deviceActiveId === 'phone' }"
    >
      <VLoading v-if="!url" />
      <iframe
        v-else
        class="border-none transition-all duration-500"
        :class="iframeClasses"
        :src="url"
      ></iframe>
    </div>
  </VModal>
</template>
