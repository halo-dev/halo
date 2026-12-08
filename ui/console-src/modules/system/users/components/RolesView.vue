<script setup lang="ts">
import type { Role } from "@halo-dev/api-client";
import { toRefs } from "vue";
import { useRoleTemplateSelection } from "@/composables/use-role";
import { rbacAnnotations } from "@/constants/annotations";
import { pluginLabels } from "@/constants/labels";

const props = withDefaults(
  defineProps<{
    roleTemplates?: Role[];
  }>(),
  {
    roleTemplates: () => [],
  }
);

const { roleTemplates } = toRefs(props);

const { roleTemplateGroups } = useRoleTemplateSelection(roleTemplates);
</script>
<template>
  <dl
    class="rounded-base divide-border border-border divide-y overflow-hidden border"
  >
    <div
      v-for="(group, index) in roleTemplateGroups"
      :key="index"
      class="bg-surface hover:bg-surface-hover-subtle px-4 py-5 sm:grid! sm:grid-cols-3 sm:gap-4 sm:px-6!"
    >
      <dt class="text-foreground text-sm font-medium">
        <div>
          {{ $t(`core.rbac.${group.module}`, group.module as string) }}
        </div>
        <div
          v-if="
            group.roles.length &&
            group.roles[0].metadata.labels?.[pluginLabels.NAME]
          "
          class="text-foreground-muted mt-3 text-xs"
        >
          <i18n-t keypath="core.role.common.text.provided_by_plugin" tag="div">
            <template #plugin>
              <RouterLink
                :to="{
                  name: 'PluginDetail',
                  params: {
                    name: group.roles[0].metadata.labels?.[pluginLabels.NAME],
                  },
                }"
                class="hover:text-primary-strong"
              >
                {{ group.roles[0].metadata.labels?.[pluginLabels.NAME] }}
              </RouterLink>
            </template>
          </i18n-t>
        </div>
      </dt>
      <dd class="text-foreground mt-1 text-sm sm:col-span-2 sm:mt-0!">
        <ul class="space-y-2">
          <li v-for="role in group.roles" :key="role.metadata.name">
            <label
              class="rounded-base hover:border-primary inline-flex w-72 cursor-pointer flex-row items-center gap-4 border p-5"
            >
              <input type="checkbox" disabled checked />
              <div class="flex flex-1 flex-col gap-y-3">
                <span class="text-foreground font-medium">
                  {{
                    $t(
                      `core.rbac.${
                        role.metadata.annotations?.[
                          rbacAnnotations.DISPLAY_NAME
                        ]
                      }`,
                      role.metadata.annotations?.[
                        rbacAnnotations.DISPLAY_NAME
                      ] as string
                    )
                  }}
                </span>
                <span
                  v-if="
                    role.metadata.annotations?.[rbacAnnotations.DEPENDENCIES]
                  "
                  class="text-foreground-subtle text-xs"
                >
                  {{
                    $t("core.role.common.text.dependent_on", {
                      roles: JSON.parse(
                        role.metadata.annotations?.[
                          rbacAnnotations.DEPENDENCIES
                        ]
                      )
                        .map((item: string) =>
                          $t(`core.rbac.${item}`, item as string)
                        )
                        .join("，"),
                    })
                  }}
                </span>
              </div>
            </label>
          </li>
        </ul>
      </dd>
    </div>
  </dl>
</template>
