<script lang="ts" setup>
import {
  PluginStatusPhaseEnum,
  coreApiClient,
  paginate,
  type Plugin,
  type Role,
  type RoleV1alpha1ApiListRoleRequest,
} from "@halo-dev/api-client";
import {
  IconMore,
  VAlert,
  VButton,
  VDescription,
  VDescriptionItem,
  VDropdown,
  VDropdownDivider,
  VDropdownItem,
  VSpace,
  VSwitch,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { useQuery } from "@tanstack/vue-query";
import { useClipboard } from "@vueuse/core";
import type { Ref } from "vue";
import { computed, inject, ref } from "vue";
import { rbacAnnotations } from "@/constants/annotations";
import { pluginLabels, roleLabels } from "@/constants/labels";
import { usePluginLifeCycle } from "../../composables/use-plugin";
import PluginConditionsModal from "../PluginConditionsModal.vue";
import PluginInstallationModal from "../PluginInstallationModal.vue";

const plugin = inject<Ref<Plugin | undefined>>("plugin");
const { changeStatus, changingStatus, reload, resetPluginConfig, uninstall } =
  usePluginLifeCycle(plugin);

interface RoleTemplateGroup {
  module: string | null | undefined;
  roles: Role[];
}

const { data: pluginRoleTemplates } = useQuery({
  queryKey: ["plugin-roles", plugin?.value?.metadata.name],
  queryFn: async () => {
    return await paginate<RoleV1alpha1ApiListRoleRequest, Role>(
      (params) => coreApiClient.role.listRole(params),
      {
        size: 1000,
        labelSelector: [
          `${pluginLabels.NAME}=${plugin?.value?.metadata.name}`,
          `${roleLabels.TEMPLATE}=true`,
          "!halo.run/hidden",
        ],
      }
    );
  },
  cacheTime: 0,
  enabled: computed(
    () =>
      !!plugin?.value?.metadata.name &&
      utils.permission.has(["system:roles:view"])
  ),
});

const pluginRoleTemplateGroups = computed<RoleTemplateGroup[]>(() => {
  const groups: RoleTemplateGroup[] = [];
  pluginRoleTemplates.value?.forEach((role) => {
    const group = groups.find(
      (group) =>
        group.module === role.metadata.annotations?.[rbacAnnotations.MODULE]
    );
    if (group) {
      group.roles.push(role);
    } else {
      groups.push({
        module: role.metadata.annotations?.[rbacAnnotations.MODULE],
        roles: [role],
      });
    }
  });
  return groups;
});

// Error alert
const conditionsModalVisible = ref(false);

const errorAlertVisible = computed(() => {
  const { phase } = plugin?.value?.status || {};

  return (
    phase !== PluginStatusPhaseEnum.Started &&
    phase !== PluginStatusPhaseEnum.Disabled
  );
});

const lastCondition = computed(() => {
  return plugin?.value?.status?.conditions?.[0];
});

const { copy, copied } = useClipboard({
  legacy: true,
});

const pluginUpgradeModalVisible = ref(false);
</script>

<template>
  <PluginConditionsModal
    v-if="conditionsModalVisible && plugin"
    :plugin="plugin"
    @close="conditionsModalVisible = false"
  />
  <div class="rounded-b-base overflow-hidden">
    <div class="bg-surface flex items-center justify-between px-4 py-4">
      <div>
        <h3 class="text-foreground text-lg leading-6 font-medium">
          {{ $t("core.plugin.detail.header.title") }}
        </h3>
      </div>
      <div
        v-permission="['system:plugins:manage']"
        class="flex items-center gap-2"
      >
        <VSwitch
          :loading="changingStatus"
          :model-value="plugin?.spec.enabled"
          @change="changeStatus()"
        />
        <VDropdown>
          <VButton
            :label="$t('core.common.buttons.more')"
            size="sm"
            variant="ghost"
          >
            <template #icon>
              <IconMore />
            </template>
          </VButton>
          <template #popper>
            <VDropdownItem
              v-if="
                plugin?.metadata.labels?.[pluginLabels.SYSTEM_RESERVED] !==
                'true'
              "
              @click="pluginUpgradeModalVisible = true"
            >
              {{ $t("core.common.buttons.upgrade") }}
            </VDropdownItem>
            <VDropdownDivider />

            <VDropdown>
              <VDropdownItem type="danger">
                {{ $t("core.common.buttons.uninstall") }}
              </VDropdownItem>
              <template #popper>
                <VDropdownItem
                  type="danger"
                  @click="
                    uninstall({
                      deleteExtensions: false,
                      onSuccess: () => {
                        $router.replace({
                          name: 'Plugins',
                        });
                      },
                    })
                  "
                >
                  {{ $t("core.common.buttons.uninstall") }}
                </VDropdownItem>
                <VDropdownItem
                  type="danger"
                  @click="
                    uninstall({
                      deleteExtensions: true,
                      onSuccess: () => {
                        $router.replace({
                          name: 'Plugins',
                        });
                      },
                    })
                  "
                >
                  {{
                    $t(
                      "core.plugin.operations.uninstall_and_delete_config.button"
                    )
                  }}
                </VDropdownItem>
              </template>
            </VDropdown>

            <VDropdownItem type="danger" @click="reload()">
              {{ $t("core.plugin.operations.reload.button") }}
            </VDropdownItem>
            <VDropdownItem type="danger" @click="resetPluginConfig()">
              {{ $t("core.plugin.operations.reset.button") }}
            </VDropdownItem>
          </template>
        </VDropdown>
      </div>
    </div>
    <div v-if="errorAlertVisible && lastCondition" class="w-full px-4 pb-2">
      <VAlert color="danger" :title="lastCondition.reason" :closable="false">
        <template #description>
          <div class="overflow-x-auto">
            <pre>{{ lastCondition.message }}</pre>
          </div>
        </template>
        <template #actions>
          <VSpace>
            <VButton size="sm" @click="conditionsModalVisible = true">
              {{ $t("core.plugin.detail.operations.view_conditions.button") }}
            </VButton>
            <VButton size="sm" @click="copy(lastCondition.message || '')">
              {{
                copied
                  ? $t(
                      "core.plugin.detail.operations.copy_error_message.copied"
                    )
                  : $t(
                      "core.plugin.detail.operations.copy_error_message.button"
                    )
              }}
            </VButton>
          </VSpace>
        </template>
      </VAlert>
    </div>
    <div class="border-border border-t">
      <VDescription>
        <VDescriptionItem label="ID" :content="plugin?.metadata.name" />
        <VDescriptionItem
          :label="$t('core.plugin.detail.fields.description')"
          :content="plugin?.spec.description || $t('core.common.text.none')"
        />
        <VDescriptionItem :label="$t('core.plugin.detail.fields.author')">
          <a
            v-if="plugin?.spec.author"
            :href="plugin?.spec.author.website"
            class="hover:text-foreground-secondary rounded-xs"
            target="_blank"
          >
            {{ plugin?.spec.author.name }}
          </a>
          <span v-else>
            {{ $t("core.common.text.none") }}
          </span>
        </VDescriptionItem>
        <VDescriptionItem
          :label="$t('core.plugin.detail.fields.version')"
          :content="plugin?.spec.version"
        />
        <VDescriptionItem
          :label="$t('core.plugin.detail.fields.requires')"
          :content="plugin?.spec.requires"
        />
        <VDescriptionItem :label="$t('core.plugin.detail.fields.homepage')">
          <a
            v-if="plugin?.spec.homepage"
            :href="plugin?.spec.homepage"
            class="hover:text-foreground-secondary rounded-xs"
            target="_blank"
          >
            {{ plugin?.spec.homepage }}
          </a>
          <span v-else>
            {{ $t("core.common.text.none") }}
          </span>
        </VDescriptionItem>
        <VDescriptionItem :label="$t('core.plugin.detail.fields.repo')">
          <a
            v-if="plugin?.spec.repo"
            :href="plugin.spec.repo"
            class="hover:text-foreground-secondary rounded-xs"
            target="_blank"
          >
            {{ plugin.spec.repo }}
          </a>
          <span v-else>
            {{ $t("core.common.text.none") }}
          </span>
        </VDescriptionItem>
        <VDescriptionItem :label="$t('core.plugin.detail.fields.issues')">
          <a
            v-if="plugin?.spec.issues"
            :href="plugin.spec.issues"
            class="hover:text-foreground-secondary rounded-xs"
            target="_blank"
          >
            {{ plugin.spec.issues }}
          </a>
          <span v-else>
            {{ $t("core.common.text.none") }}
          </span>
        </VDescriptionItem>
        <VDescriptionItem :label="$t('core.plugin.detail.fields.license')">
          <ul
            v-if="plugin?.spec.license && plugin?.spec.license.length"
            class="list-inside"
            :class="{ 'list-disc': plugin?.spec.license.length > 1 }"
          >
            <li v-for="(license, index) in plugin.spec.license" :key="index">
              <a
                v-if="license.url"
                :href="license.url"
                class="rounded-xs"
                target="_blank"
              >
                {{ license.name }}
              </a>
              <span v-else>
                {{ license.name }}
              </span>
            </li>
          </ul>
          <span v-else>
            {{ $t("core.common.text.none") }}
          </span>
        </VDescriptionItem>
        <VDescriptionItem
          :label="$t('core.plugin.detail.fields.role_templates')"
        >
          <dl
            v-if="pluginRoleTemplateGroups.length"
            class="divide-border divide-y"
          >
            <div
              v-for="(group, groupIndex) in pluginRoleTemplateGroups"
              :key="groupIndex"
              class="rounded-base bg-surface-subtle hover:bg-surface-hover px-4 py-5 sm:grid! sm:grid-cols-3 sm:gap-4 sm:px-6!"
            >
              <dt class="text-foreground text-sm font-medium">
                {{ group.module }}
              </dt>
              <dd class="text-foreground mt-1 text-sm sm:col-span-2 sm:mt-0!">
                <ul class="space-y-2">
                  <li v-for="(role, index) in group.roles" :key="index">
                    <div
                      class="hover:border-primary rounded-base inline-flex w-72 cursor-pointer flex-row items-center gap-4 border p-5"
                    >
                      <div class="inline-flex flex-col gap-y-3">
                        <span class="text-foreground font-medium">
                          {{
                            role.metadata.annotations?.[
                              rbacAnnotations.DISPLAY_NAME
                            ]
                          }}
                        </span>
                        <span
                          v-if="
                            role.metadata.annotations?.[
                              rbacAnnotations.DEPENDENCIES
                            ]
                          "
                          class="text-foreground-subtle text-xs"
                        >
                          {{
                            $t("core.role.common.text.dependent_on", {
                              roles: JSON.parse(
                                role.metadata.annotations?.[
                                  rbacAnnotations.DEPENDENCIES
                                ]
                              ).join(", "),
                            })
                          }}
                        </span>
                      </div>
                    </div>
                  </li>
                </ul>
              </dd>
            </div>
          </dl>
          <span v-else>
            {{ $t("core.common.text.none") }}
          </span>
        </VDescriptionItem>
        <VDescriptionItem
          :label="$t('core.plugin.detail.fields.creation_time')"
          :content="utils.date.format(plugin?.metadata.creationTimestamp)"
        />
        <VDescriptionItem
          :label="$t('core.plugin.detail.fields.last_starttime')"
          :content="utils.date.format(plugin?.status?.lastStartTime)"
        />
        <VDescriptionItem
          :label="$t('core.plugin.detail.fields.load_location')"
          :content="plugin?.status?.loadLocation"
        ></VDescriptionItem>
      </VDescription>
    </div>
  </div>

  <PluginInstallationModal
    v-if="
      pluginUpgradeModalVisible &&
      utils.permission.has(['system:plugins:manage'])
    "
    :plugin-to-upgrade="plugin"
    @close="pluginUpgradeModalVisible = false"
  />
</template>
