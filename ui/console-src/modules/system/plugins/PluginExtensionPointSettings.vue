<script lang="ts" setup>
import {
  coreApiClient,
  paginate,
  type ExtensionPointDefinition,
  type ExtensionPointDefinitionV1alpha1ApiListExtensionPointDefinitionRequest,
} from "@halo-dev/api-client";
import {
  IconArrowLeft,
  IconSettings,
  VButton,
  VCard,
  VScrollArea,
  VPageShell,
  VPageHeader,
} from "@halo-dev/components";
import { useQuery } from "@tanstack/vue-query";
import { useRouteQuery } from "@vueuse/router";
import { computed, ref, watch } from "vue";
import ExtensionDefinitionMultiInstanceView from "./components/extension-points/ExtensionDefinitionMultiInstanceView.vue";
import ExtensionDefinitionSingletonView from "./components/extension-points/ExtensionDefinitionSingletonView.vue";

const { data: extensionPointDefinitions } = useQuery({
  queryKey: ["extension-point-definitions"],
  queryFn: async () => {
    return await paginate<
      ExtensionPointDefinitionV1alpha1ApiListExtensionPointDefinitionRequest,
      ExtensionPointDefinition
    >(
      (params) =>
        coreApiClient.plugin.extensionPointDefinition.listExtensionPointDefinition(
          params
        ),
      {
        size: 1000,
      }
    );
  },
});

const selectedExtensionPointDefinitionName = useRouteQuery<string | undefined>(
  "extension-point-definition-name"
);

const selectedExtensionPointDefinition = computed(() => {
  return extensionPointDefinitions.value?.find(
    (item) => item.metadata.name === selectedExtensionPointDefinitionName.value
  );
});

const mobileDetailVisible = ref(
  Boolean(selectedExtensionPointDefinitionName.value)
);

function selectExtensionPointDefinition(name: string) {
  selectedExtensionPointDefinitionName.value = name;
  mobileDetailVisible.value = true;
}

watch(
  () => extensionPointDefinitions.value,
  (value) => {
    if (value?.length && !selectedExtensionPointDefinitionName.value) {
      selectedExtensionPointDefinitionName.value = value?.[0].metadata.name;
    }
  },
  {
    immediate: true,
  }
);
</script>

<template>
  <VPageShell fill>
    <template #header>
      <VPageHeader :title="$t('core.plugin.extension-settings.title')">
        <template #icon>
          <IconSettings />
        </template>
      </VPageHeader>
    </template>

    <VCard full-height flush :body-class="['h-full']">
      <div class="flex h-full flex-col lg:flex-row lg:divide-x">
        <div
          class="min-h-0 flex-1 flex-col lg:flex lg:w-72 lg:flex-none"
          :class="mobileDetailVisible ? 'hidden' : 'flex'"
        >
          <div
            class="bg-surface flex h-12 flex-none items-center border-b px-4"
          >
            <h2 class="text-foreground font-semibold">
              {{
                $t(
                  "core.plugin.extension-settings.extension-point-definition.title"
                )
              }}
            </h2>
          </div>
          <VScrollArea class="min-h-0 flex-1" content-class="pb-12">
            <ul class="divide-border w-full divide-y" role="list">
              <li
                v-for="extensionPointDefinition in extensionPointDefinitions"
                :key="extensionPointDefinition.metadata.name"
                class="relative"
              >
                <button
                  type="button"
                  :aria-current="
                    selectedExtensionPointDefinitionName ===
                    extensionPointDefinition.metadata.name
                      ? 'true'
                      : undefined
                  "
                  class="focus-visible:ring-ring relative flex w-full cursor-pointer flex-col gap-1.5 px-4 py-2.5 text-left focus-visible:ring-2 focus-visible:outline-hidden focus-visible:ring-inset"
                  :class="
                    selectedExtensionPointDefinitionName ===
                    extensionPointDefinition.metadata.name
                      ? 'bg-surface-selected'
                      : 'hover:bg-surface-hover'
                  "
                  @click="
                    selectExtensionPointDefinition(
                      extensionPointDefinition.metadata.name
                    )
                  "
                >
                  <span
                    v-show="
                      selectedExtensionPointDefinitionName ===
                      extensionPointDefinition.metadata.name
                    "
                    aria-hidden="true"
                    class="bg-primary absolute inset-y-0 left-0 w-0.5"
                  ></span>
                  <span
                    class="text-foreground line-clamp-1 text-sm font-medium break-words"
                  >
                    {{ extensionPointDefinition.spec.displayName }}
                  </span>
                  <span class="text-foreground-secondary line-clamp-2 text-xs">
                    {{ extensionPointDefinition.spec.description }}
                  </span>
                </button>
              </li>
            </ul>
          </VScrollArea>
        </div>
        <div
          class="min-h-0 min-w-0 flex-1 flex-col overflow-auto lg:flex"
          :class="mobileDetailVisible ? 'flex' : 'hidden'"
        >
          <div
            class="bg-surface sticky top-0 z-10 flex h-12 items-center gap-3 border-b px-4"
          >
            <VButton
              class="lg:hidden!"
              :label="$t('core.common.buttons.back')"
              shape="circle"
              size="sm"
              variant="ghost"
              @click="mobileDetailVisible = false"
            >
              <template #icon>
                <IconArrowLeft />
              </template>
            </VButton>
            <h2 class="text-foreground min-w-0 truncate font-semibold">
              {{ selectedExtensionPointDefinition?.spec.displayName }}
            </h2>
            <small
              class="text-foreground-secondary line-clamp-1 min-w-0 flex-1"
            >
              {{ selectedExtensionPointDefinition?.spec.description }}
            </small>
          </div>
          <ExtensionDefinitionSingletonView
            v-if="selectedExtensionPointDefinition?.spec.type === 'SINGLETON'"
            :extension-point-definition="selectedExtensionPointDefinition"
          />
          <ExtensionDefinitionMultiInstanceView
            v-else-if="
              selectedExtensionPointDefinition?.spec.type === 'MULTI_INSTANCE'
            "
            :extension-point-definition="selectedExtensionPointDefinition"
          />
        </div>
      </div>
    </VCard>
  </VPageShell>
</template>
