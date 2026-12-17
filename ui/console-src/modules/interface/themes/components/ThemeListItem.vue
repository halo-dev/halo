<script lang="ts" setup>
import { invalidateThemeQueries } from "@console/composables/use-activated-theme";
import { useOperationItemExtensionPoint } from "@console/composables/use-operation-extension-points";
import type { Theme } from "@halo-dev/api-client";
import { consoleApiClient, coreApiClient } from "@halo-dev/api-client";
import {
  Toast,
  VButton,
  VDropdown,
  VDropdownDivider,
  VDropdownItem,
  VSpace,
  VStatusDot,
  VTag,
} from "@halo-dev/components";
import { utils, type OperationItem } from "@halo-dev/ui-shared";
import { useQueryClient } from "@tanstack/vue-query";
import { computed, inject, markRaw, ref, toRefs, type Ref } from "vue";
import { useI18n } from "vue-i18n";
import { useThemeLifeCycle } from "../composables/use-theme";
import MoreOperationItem from "./operation/MoreOperationItem.vue";
import UninstallOperationItem from "./operation/UninstallOperationItem.vue";

const { t } = useI18n();
const queryClient = useQueryClient();

const props = withDefaults(
  defineProps<{
    theme: Theme;
    installed?: boolean;
    isSelected?: boolean;
  }>(),
  {
    installed: true,
    isSelected: false,
  }
);

const emit = defineEmits<{
  (event: "upgrade"): void;
  (event: "preview"): void;
  (event: "select", theme: Theme): void;
}>();

const { theme } = toRefs(props);

const screenshot = computed(() => theme.value.status?.screenshot);
const logo = computed(() => theme.value.spec.logo);

const activeTabId = inject<Ref<string>>("activeTabId", ref(""));

const {
  isActivated,
  isActivationKnown,
  getFailedMessage,
  handleActiveTheme,
  handleResetSettingConfig,
} = useThemeLifeCycle(theme);

// Creating theme
const creating = ref(false);

const handleCreateTheme = async () => {
  try {
    creating.value = true;

    const { data } = await coreApiClient.theme.theme.createTheme({
      theme: props.theme,
    });

    // create theme settings
    await consoleApiClient.theme.theme.reload({ name: data.metadata.name });

    activeTabId.value = "installed";

    Toast.success(t("core.common.toast.install_success"));
  } catch (error) {
    console.error("Failed to create theme", error);
  } finally {
    creating.value = false;
    void invalidateThemeQueries(queryClient);
  }
};

const { data: operationItems } = useOperationItemExtensionPoint<Theme>(
  "theme:list-item:operation:create",
  theme,
  computed((): OperationItem<Theme>[] => [
    {
      priority: 10,
      component: markRaw(VButton),
      props: {
        size: "sm",
      },
      action: () => handleActiveTheme(true),
      label: t("core.common.buttons.activate"),
      hidden: !isActivationKnown.value || isActivated.value,
      permissions: ["system:themes:manage"],
    },
    {
      priority: 20,
      component: markRaw(VButton),
      props: {
        size: "sm",
      },
      action: () => {
        emit("select", props.theme);
      },
      label: t("core.common.buttons.select"),
    },
    {
      priority: 30,
      component: markRaw(MoreOperationItem),
      permissions: ["system:themes:manage"],
      children: [
        {
          priority: 10,
          component: markRaw(VDropdownItem),
          action: () => {
            emit("preview");
          },
          label: t("core.common.buttons.preview"),
        },
        {
          priority: 20,
          component: markRaw(VDropdownDivider),
        },
        {
          priority: 30,
          component: markRaw(UninstallOperationItem),
          props: {
            theme: props.theme,
          },
        },
        {
          priority: 40,
          component: markRaw(VDropdownItem),
          props: {
            type: "danger",
          },
          action: () => handleResetSettingConfig(),
          label: t("core.common.buttons.reset"),
        },
      ],
    },
  ])
);
</script>

<template>
  <div
    class="group bg-surface ring-border rounded-base relative flex grid-cols-1 flex-col overflow-hidden p-0 ring-1 transition-all duration-500 hover:shadow-md sm:grid! sm:grid-cols-7! sm:p-2!"
    :class="{ '!ring-primary': isSelected }"
  >
    <div class="col-span-2">
      <div class="relative block">
        <div class="aspect-[16/9]">
          <div
            v-if="screenshot"
            class="bg-surface-muted h-full w-full overflow-hidden rounded-sm"
          >
            <img
              class="h-full w-full object-cover"
              :src="screenshot"
              :alt="theme.spec.displayName"
            />
          </div>
          <div
            v-else
            class="h-full w-full transform-gpu rounded-none bg-cover bg-center bg-no-repeat sm:rounded-sm"
            :style="{
              backgroundImage: logo ? `url(${logo})` : undefined,
            }"
          >
            <div
              class="flex h-full w-full items-center justify-center rounded-none backdrop-blur-3xl sm:rounded-sm"
            >
              <img
                v-if="logo"
                class="h-16 w-16 rounded-sm"
                :src="logo"
                :alt="theme.spec.displayName"
              />
            </div>
          </div>
        </div>
      </div>
    </div>
    <div
      class="relative col-span-5 grid grid-cols-1 content-between p-2 sm:px-4 sm:py-1"
    >
      <div>
        <div class="flex flex-wrap items-center justify-between gap-2">
          <div class="inline-flex items-center gap-2">
            <button
              type="button"
              class="text-foreground hover:text-foreground-secondary focus-visible:ring-ring relative block cursor-pointer rounded-xs text-left text-sm font-medium transition-all hover:underline focus-visible:ring-2 focus-visible:outline-hidden sm:text-base"
              @click="emit('select', theme)"
            >
              {{ theme.spec.displayName }}
            </button>
            <span class="text-foreground-muted text-xs sm:text-sm">
              {{ theme.spec.version }}
            </span>
            <VTag v-if="isActivated" color="primary">
              {{ $t("core.common.status.activated") }}
            </VTag>
          </div>
          <div>
            <VStatusDot
              v-if="getFailedMessage()"
              :label="getFailedMessage()"
              color="warning"
              animate
            />
            <VStatusDot
              v-if="theme.metadata.deletionTimestamp"
              :label="$t('core.common.status.deleting')"
              color="warning"
              animate
            />
          </div>
        </div>
        <p
          class="text-foreground-muted mt-2 line-clamp-1 text-xs font-normal sm:text-sm"
        >
          {{ theme.spec.description }}
        </p>
      </div>
      <div
        class="mt-4 flex w-full flex-1 items-center justify-between gap-2 sm:mt-0!"
      >
        <div v-if="theme.spec.author" class="inline-flex items-center gap-1.5">
          <a
            v-if="theme.spec.author.website"
            class="text-foreground-secondary hover:text-foreground rounded-xs text-xs"
            :href="theme.spec.author.website"
            target="_blank"
          >
            {{ theme.spec.author.name }}
          </a>
          <span v-else class="text-foreground-secondary text-xs">
            {{ theme.spec.author.name }}
          </span>
        </div>
        <div>
          <VSpace v-if="installed">
            <template v-for="item in operationItems">
              <template v-if="!item.children?.length">
                <component
                  :is="item.component"
                  v-if="
                    !item.hidden && utils.permission.has(item.permissions || [])
                  "
                  :key="`${theme.metadata.name}-${item.label}-${item.priority}`"
                  v-bind="item.props"
                  @click="item.action?.(theme)"
                >
                  {{ item.label }}
                </component>
              </template>
              <template v-else>
                <VDropdown
                  v-if="
                    !item.hidden && utils.permission.has(item.permissions || [])
                  "
                  :key="`${theme.metadata.name}-${item.label}-${item.priority}`"
                >
                  <component
                    :is="item.component"
                    v-bind="item.props"
                    @click="item.action?.(theme)"
                  >
                    {{ item.label }}
                  </component>
                  <template #popper>
                    <template v-for="childItem in item.children">
                      <component
                        :is="childItem.component"
                        v-if="
                          !childItem.hidden &&
                          utils.permission.has(childItem.permissions || [])
                        "
                        :key="`${theme.metadata.name}-${childItem.label}-${childItem.priority}`"
                        v-bind="childItem.props"
                        @click="childItem.action?.(theme)"
                      >
                        {{ childItem.label }}
                      </component>
                    </template>
                  </template>
                </VDropdown>
              </template>
            </template>
          </VSpace>
          <VButton
            v-if="!installed && utils.permission.has(['system:themes:manage'])"
            size="sm"
            :loading="creating"
            @click="handleCreateTheme"
          >
            {{ $t("core.common.buttons.install") }}
          </VButton>
        </div>
      </div>
    </div>
  </div>
</template>
