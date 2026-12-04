<script lang="ts" setup>
import type { Theme } from "@halo-dev/api-client";
import {
  VDropdownItem,
  VEntity,
  VEntityField,
  VTag,
} from "@halo-dev/components";
import { UseImage } from "@vueuse/components";
import { computed, toRefs } from "vue";
import { useThemeLifeCycle } from "../../composables/use-theme";

const props = withDefaults(
  defineProps<{
    theme: Theme;
    isSelected?: boolean;
  }>(),
  {
    isSelected: false,
  }
);

const emit = defineEmits<{
  (event: "open-settings"): void;
}>();

const { theme } = toRefs(props);

const previewImage = computed(
  () => theme.value.status?.screenshot || theme.value.spec.logo
);

const { isActivated, isActivationKnown, handleActiveTheme } =
  useThemeLifeCycle(theme);
</script>

<template>
  <VEntity :is-selected="isSelected">
    <template #start>
      <VEntityField v-if="previewImage">
        <template #description>
          <div class="w-20">
            <div
              class="group rounded-base bg-surface-muted relative block aspect-[4/3] w-full overflow-hidden border"
            >
              <UseImage
                :src="previewImage"
                :alt="theme.spec.displayName"
                class="pointer-events-none absolute inset-0 size-full object-cover group-hover:opacity-75"
              >
                <template #loading>
                  <div
                    class="absolute inset-0 flex items-center justify-center"
                  >
                    <span class="text-foreground-subtle text-xs">
                      {{ $t("core.common.status.loading") }}...
                    </span>
                  </div>
                </template>
                <template #error>
                  <div
                    class="absolute inset-0 flex items-center justify-center"
                  >
                    <span class="text-danger-strong text-xs">
                      {{ $t("core.common.status.loading_error") }}
                    </span>
                  </div>
                </template>
              </UseImage>
            </div>
          </div>
        </template>
      </VEntityField>
      <VEntityField
        :title="theme.spec.displayName"
        :description="theme.spec.version"
      >
        <template #extra>
          <VTag v-if="isActivated">
            {{ $t("core.common.status.activated") }}
          </VTag>
        </template>
      </VEntityField>
    </template>

    <template #dropdownItems>
      <VDropdownItem
        v-if="isActivationKnown && !isActivated"
        @click="handleActiveTheme(true)"
      >
        {{ $t("core.common.buttons.activate") }}
      </VDropdownItem>
      <VDropdownItem @click="emit('open-settings')">
        {{ $t("core.common.buttons.setting") }}
      </VDropdownItem>
    </template>
  </VEntity>
</template>
