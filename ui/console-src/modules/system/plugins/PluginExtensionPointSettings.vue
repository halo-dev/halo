<script lang="ts" setup>
import {
  coreApiClient,
  paginate,
  type ExtensionPointDefinition,
  type ExtensionPointDefinitionV1alpha1ApiListExtensionPointDefinitionRequest,
} from "@halo-dev/api-client";
import {
  IconSettings,
  VButton,
  VCard,
  VScrollArea,
  VPageShell,
  VPageHeader,
} from "@halo-dev/components";
import { useQuery } from "@tanstack/vue-query";
import { useRouteQuery } from "@vueuse/router";
import { computed, watch } from "vue";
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
        <template #actions>
          <VButton size="sm" @click="$router.back()">
            {{ $t("core.common.buttons.back") }}
          </VButton>
        </template>
      </VPageHeader>
    </template>

    <VCard full-height flush :body-class="['h-full']">
      <div class="flex h-full divide-x">
        <div class="flex w-72 flex-none flex-col">
          <div
            class="bg-surface flex h-12 flex-none items-center border-b px-4"
          >
            <h2 class="font-semibold text-gray-900">
              {{
                $t(
                  "core.plugin.extension-settings.extension-point-definition.title"
                )
              }}
            </h2>
          </div>
          <VScrollArea class="min-h-0 flex-1" content-class="pb-12">
            <ul class="w-full divide-y divide-gray-100" role="list">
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
                  class="focus-visible:ring-ring relative flex w-full cursor-pointer flex-col space-y-1.5 px-4 py-2.5 text-left hover:bg-gray-50 focus-visible:ring-2 focus-visible:outline-hidden"
                  @click="
                    selectedExtensionPointDefinitionName =
                      extensionPointDefinition.metadata.name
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
                    class="line-clamp-1 text-sm font-medium break-words text-gray-900"
                  >
                    {{ extensionPointDefinition.spec.displayName }}
                  </span>
                  <span class="line-clamp-2 text-xs text-gray-600">
                    {{ extensionPointDefinition.spec.description }}
                  </span>
                </button>
              </li>
            </ul>
          </VScrollArea>
        </div>
        <div class="flex min-w-0 flex-1 shrink flex-col overflow-auto">
          <div
            class="bg-surface sticky top-0 z-10 flex h-12 items-center space-x-3 border-b px-4"
          >
            <h2 class="font-semibold text-gray-900">
              {{ selectedExtensionPointDefinition?.spec.displayName }}
            </h2>
            <small class="line-clamp-1 text-gray-600">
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
