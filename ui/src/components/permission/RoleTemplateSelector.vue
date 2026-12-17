<script lang="ts" setup>
import type { Role } from "@halo-dev/api-client";
import {
  IconArrowRight,
  IconCloseCircle,
  IconSearch,
  Toast,
  VButton,
} from "@halo-dev/components";
import { computed, ref, shallowRef, watch } from "vue";
import { useI18n } from "vue-i18n";
import { useRouter } from "vue-router";
import {
  useRoleTemplateSelection,
  type GroupSelectionState,
} from "@/composables/use-role";
import { rbacAnnotations } from "@/constants/annotations";
import { pluginLabels } from "@/constants/labels";
import {
  parseRoleDependencies,
  resolveRoleDependencyLabel,
  resolveRoleTemplateDescription,
  resolveRoleTemplateDisplayName,
  resolveRoleTemplateModule,
} from "@/utils/role";

interface SelectorItem {
  name: string;
  role: Role;
  displayName: string;
  description: string;
  dependencyLabels: string[];
  requiredByLabels: string[];
  checked: boolean;
  searchText: string;
}

interface SelectorGroup {
  key: string;
  module: string | null | undefined;
  label: string;
  pluginName?: string;
  roles: Role[];
  items: SelectorItem[];
  selectionState: GroupSelectionState;
}

const selectedRoleTemplates = defineModel<Set<string>>({
  default: () => new Set<string>(),
});

const props = withDefaults(
  defineProps<{
    roleTemplates?: Role[];
    disabled?: boolean;
    allChecked?: boolean;
    readonly?: boolean;
    searchable?: boolean;
    showPluginLink?: boolean;
    defaultExpandMode?: "auto" | "all" | "none";
  }>(),
  {
    roleTemplates: () => [],
    disabled: false,
    allChecked: false,
    readonly: false,
    searchable: true,
    showPluginLink: false,
    defaultExpandMode: "auto",
  }
);

const { t, te, locale } = useI18n();
const router = useRouter();

const i18nContext = {
  t: (key: string) => t(key),
  te: (key: string, targetLocale?: string) =>
    targetLocale ? te(key, targetLocale) : te(key),
};

const keyword = shallowRef("");
const expandedGroupKeys = ref<Set<string>>(new Set());
const userTouchedCollapse = shallowRef(false);

const {
  roleTemplateGroups,
  toggleRoleTemplate,
  toggleGroup,
  clearAll,
  getGroupSelectionState,
  getSelectedDependents,
} = useRoleTemplateSelection(() => props.roleTemplates, selectedRoleTemplates);

const isInteractionDisabled = computed(() => props.disabled || props.readonly);

const canLinkToPlugin = computed(
  () => props.showPluginLink && Boolean(router?.hasRoute("PluginDetail"))
);

const listSeparator = computed(() =>
  locale.value.startsWith("zh") ? "、" : ", "
);

const normalizedKeyword = computed(() => keyword.value.trim().toLowerCase());

const allGroups = computed<SelectorGroup[]>(() => {
  const templates = props.roleTemplates || [];

  return roleTemplateGroups.value.map((group, index) => {
    const key = group.module?.trim() || `__unnamed__${index}`;
    const label = resolveRoleTemplateModule(group.module, i18nContext);
    const pluginName = group.roles[0]?.metadata.labels?.[pluginLabels.NAME];

    const items: SelectorItem[] = group.roles.map((role) => {
      const displayName = resolveRoleTemplateDisplayName(role, i18nContext);
      const description = resolveRoleTemplateDescription(role, i18nContext);
      const rawDisplayName =
        role.metadata.annotations?.[rbacAnnotations.DISPLAY_NAME] || "";
      const rawDescription =
        role.metadata.annotations?.[rbacAnnotations.DESCRIPTION] || "";
      const dependencies = parseRoleDependencies(role);
      const dependencyLabels = dependencies.map((depName) =>
        resolveRoleDependencyLabel(depName, templates, i18nContext)
      );
      const checked =
        props.allChecked || selectedRoleTemplates.value.has(role.metadata.name);

      const requiredByLabels =
        !props.readonly && !props.allChecked && checked
          ? getSelectedDependents(role.metadata.name).map((depRole) =>
              resolveRoleTemplateDisplayName(depRole, i18nContext)
            )
          : [];

      const searchText = [
        label,
        group.module || "",
        pluginName || "",
        role.metadata.name,
        displayName,
        rawDisplayName,
        description,
        rawDescription,
      ]
        .join("\n")
        .toLowerCase();

      return {
        name: role.metadata.name,
        role,
        displayName,
        description,
        dependencyLabels,
        requiredByLabels,
        checked,
        searchText,
      };
    });

    return {
      key,
      module: group.module,
      label,
      pluginName,
      roles: group.roles,
      items,
      selectionState: getGroupSelectionState(group.roles, props.allChecked),
    };
  });
});

const filteredGroups = computed<SelectorGroup[]>(() => {
  const query = normalizedKeyword.value;
  if (!query) {
    return allGroups.value;
  }

  return allGroups.value
    .map((group) => {
      const groupMatches =
        group.label.toLowerCase().includes(query) ||
        (group.module || "").toLowerCase().includes(query) ||
        (group.pluginName || "").toLowerCase().includes(query);

      const matchedItems = groupMatches
        ? group.items
        : group.items.filter((item) => item.searchText.includes(query));

      if (!matchedItems.length) {
        return null;
      }

      const matchedRoles = matchedItems.map((item) => item.role);
      return {
        ...group,
        roles: matchedRoles,
        items: matchedItems,
        selectionState: getGroupSelectionState(matchedRoles, props.allChecked),
      };
    })
    .filter((group): group is SelectorGroup => group !== null);
});

const totalTemplateCount = computed(() => props.roleTemplates?.length || 0);

const totalSelectedCount = computed(() => {
  if (props.allChecked) {
    return totalTemplateCount.value;
  }
  return (props.roleTemplates || []).filter((role) =>
    selectedRoleTemplates.value.has(role.metadata.name)
  ).length;
});

watch(
  [
    () => allGroups.value.map((group) => group.key).join("|"),
    () => totalSelectedCount.value,
    () => props.allChecked,
    () => props.readonly,
    () => props.defaultExpandMode,
  ],
  () => {
    if (userTouchedCollapse.value || !allGroups.value.length) {
      return;
    }

    if (
      props.defaultExpandMode === "all" ||
      props.allChecked ||
      props.readonly
    ) {
      expandedGroupKeys.value = new Set(
        allGroups.value.map((group) => group.key)
      );
      return;
    }

    if (props.defaultExpandMode === "none") {
      expandedGroupKeys.value = new Set();
      return;
    }

    const selectedGroupKeys = allGroups.value
      .filter((group) => group.selectionState.selectedCount > 0)
      .map((group) => group.key);

    if (selectedGroupKeys.length > 0) {
      expandedGroupKeys.value = new Set(selectedGroupKeys);
      return;
    }

    if (allGroups.value.length <= 2) {
      expandedGroupKeys.value = new Set(
        allGroups.value.map((group) => group.key)
      );
      return;
    }

    expandedGroupKeys.value = new Set([allGroups.value[0].key]);
  },
  { immediate: true }
);

const isGroupExpanded = (groupKey: string): boolean => {
  if (normalizedKeyword.value) {
    return true;
  }
  return expandedGroupKeys.value.has(groupKey);
};

const allVisibleGroupsExpanded = computed(() => {
  if (!filteredGroups.value.length) {
    return false;
  }
  return filteredGroups.value.every((group) => isGroupExpanded(group.key));
});

const toggleGroupCollapse = (groupKey: string) => {
  userTouchedCollapse.value = true;
  const next = new Set(expandedGroupKeys.value);
  if (next.has(groupKey)) {
    next.delete(groupKey);
  } else {
    next.add(groupKey);
  }
  expandedGroupKeys.value = next;
};

const toggleAllGroupsCollapse = () => {
  userTouchedCollapse.value = true;
  if (allVisibleGroupsExpanded.value) {
    expandedGroupKeys.value = new Set();
  } else {
    expandedGroupKeys.value = new Set(
      filteredGroups.value.map((group) => group.key)
    );
  }
};

const formatTemplateNames = (names: string[]): string => {
  const templates = props.roleTemplates || [];
  return names
    .map((name) => resolveRoleDependencyLabel(name, templates, i18nContext))
    .join(listSeparator.value);
};

const notifySelectionSideEffects = (
  groupKey: string,
  result: ReturnType<typeof toggleRoleTemplate>
) => {
  if (result.cascadedDependents.length > 0) {
    Toast.info(
      t("core.role.permission_selector.toast.deselected_dependents", {
        roles: formatTemplateNames(result.cascadedDependents),
      })
    );
    return;
  }

  if (result.autoSelectedDependencies.length > 0) {
    const currentGroupNames = new Set(
      allGroups.value
        .find((group) => group.key === groupKey)
        ?.roles.map((role) => role.metadata.name) || []
    );
    const crossGroupDeps = result.autoSelectedDependencies.filter(
      (name) => !currentGroupNames.has(name)
    );
    if (crossGroupDeps.length > 0) {
      Toast.info(
        t("core.role.permission_selector.toast.selected_dependencies", {
          roles: formatTemplateNames(crossGroupDeps),
        })
      );
    }
  }
};

const handleItemToggle = (name: string, groupKey: string, event: Event) => {
  if (isInteractionDisabled.value) {
    return;
  }
  const checked = (event.target as HTMLInputElement).checked;
  const result = toggleRoleTemplate(name, checked);
  notifySelectionSideEffects(groupKey, result);
};

const handleGroupToggle = (group: SelectorGroup, event: Event) => {
  if (isInteractionDisabled.value) {
    return;
  }
  const checked = (event.target as HTMLInputElement).checked;
  const result = toggleGroup(group.roles, checked);
  notifySelectionSideEffects(group.key, result);
};
</script>

<template>
  <div class="space-y-3">
    <div
      v-if="allGroups.length"
      class="flex flex-wrap items-center justify-between gap-2"
    >
      <div
        v-if="searchable"
        class="border-border bg-surface focus-within:border-primary focus-within:ring-ring/20 rounded-base flex h-8 min-w-48 flex-1 items-center gap-2 border px-2.5 transition-colors focus-within:ring-2"
      >
        <IconSearch
          aria-hidden="true"
          class="text-foreground-subtle h-4 w-4 shrink-0"
        />
        <input
          v-model="keyword"
          type="text"
          :placeholder="t('core.role.permission_selector.search.placeholder')"
          class="text-foreground placeholder:text-foreground-subtle h-full w-full min-w-0 text-sm"
        />
        <button
          v-if="keyword"
          type="button"
          :aria-label="t('core.common.buttons.clear')"
          class="text-foreground-subtle hover:text-foreground inline-flex shrink-0 cursor-pointer items-center rounded-xs"
          @click="keyword = ''"
        >
          <IconCloseCircle aria-hidden="true" class="h-4 w-4" />
        </button>
      </div>

      <div class="flex items-center gap-3 text-xs">
        <span class="text-foreground-muted tabular-nums">
          {{
            readonly
              ? t("core.role.permission_selector.summary.total_count", {
                  count: totalTemplateCount,
                })
              : t("core.role.permission_selector.summary.selected_count", {
                  selected: totalSelectedCount,
                  total: totalTemplateCount,
                })
          }}
        </span>

        <button
          v-if="!isInteractionDisabled && !allChecked && totalSelectedCount > 0"
          type="button"
          class="text-foreground-muted hover:text-foreground cursor-pointer rounded-xs transition-colors"
          @click="clearAll()"
        >
          {{ t("core.role.permission_selector.actions.clear") }}
        </button>

        <button
          v-if="filteredGroups.length > 1 && !normalizedKeyword"
          type="button"
          class="text-foreground-muted hover:text-foreground cursor-pointer rounded-xs transition-colors"
          @click="toggleAllGroupsCollapse"
        >
          {{
            allVisibleGroupsExpanded
              ? t("core.role.permission_selector.actions.collapse_all")
              : t("core.role.permission_selector.actions.expand_all")
          }}
        </button>
      </div>
    </div>

    <div
      v-if="filteredGroups.length"
      class="divide-border border-border bg-surface rounded-base divide-y overflow-hidden border"
    >
      <section v-for="group in filteredGroups" :key="group.key">
        <div
          class="bg-surface-subtle/60 hover:bg-surface-hover flex items-center gap-2.5 px-3.5 py-2.5 transition-colors"
        >
          <button
            type="button"
            :aria-expanded="isGroupExpanded(group.key)"
            class="text-foreground-muted hover:text-foreground inline-flex h-5 w-5 shrink-0 cursor-pointer items-center justify-center rounded-sm transition-colors"
            @click="toggleGroupCollapse(group.key)"
          >
            <IconArrowRight
              aria-hidden="true"
              class="h-4 w-4 transition-transform duration-150"
              :class="{ 'rotate-90': isGroupExpanded(group.key) }"
            />
          </button>

          <input
            v-if="!readonly"
            type="checkbox"
            :checked="group.selectionState.allSelected"
            :indeterminate.prop="group.selectionState.indeterminate"
            :disabled="isInteractionDisabled"
            :aria-label="group.label"
            class="shrink-0"
            @change="handleGroupToggle(group, $event)"
          />

          <div
            class="flex min-w-0 flex-1 cursor-pointer flex-wrap items-center gap-x-2 gap-y-0.5 select-none"
            @click="toggleGroupCollapse(group.key)"
          >
            <span class="text-foreground truncate text-sm font-medium">
              {{ group.label }}
            </span>
            <span
              v-if="group.pluginName"
              class="text-foreground-muted text-xs"
              @click.stop
            >
              <i18n-t
                keypath="core.role.common.text.provided_by_plugin"
                tag="span"
              >
                <template #plugin>
                  <RouterLink
                    v-if="canLinkToPlugin"
                    :to="{
                      name: 'PluginDetail',
                      params: {
                        name: group.pluginName,
                      },
                    }"
                    class="text-link hover:text-link-hover rounded-xs hover:underline"
                  >
                    {{ group.pluginName }}
                  </RouterLink>
                  <span v-else>{{ group.pluginName }}</span>
                </template>
              </i18n-t>
            </span>
          </div>

          <span
            class="shrink-0 rounded-full px-2 py-0.5 text-xs tabular-nums"
            :class="
              readonly
                ? 'bg-surface-muted text-foreground-muted'
                : group.selectionState.selectedCount > 0
                  ? 'bg-primary-soft text-primary-strong font-medium'
                  : 'text-foreground-subtle'
            "
          >
            {{
              readonly
                ? group.selectionState.totalCount
                : `${group.selectionState.selectedCount}/${group.selectionState.totalCount}`
            }}
          </span>
        </div>

        <ul
          v-show="isGroupExpanded(group.key)"
          class="divide-border border-border divide-y border-t"
        >
          <li v-for="item in group.items" :key="item.name">
            <component
              :is="readonly ? 'div' : 'label'"
              class="flex items-start gap-2.5 px-3.5 py-2.5 transition-colors"
              :class="[
                readonly
                  ? 'bg-surface'
                  : isInteractionDisabled
                    ? 'bg-surface cursor-default'
                    : item.checked
                      ? 'bg-primary-soft/20 hover:bg-primary-soft/30 cursor-pointer'
                      : 'bg-surface hover:bg-surface-hover cursor-pointer',
              ]"
            >
              <span aria-hidden="true" class="w-5 shrink-0" />
              <input
                v-if="!readonly"
                type="checkbox"
                :checked="item.checked"
                :disabled="isInteractionDisabled"
                class="mt-0.5 shrink-0"
                @change="handleItemToggle(item.name, group.key, $event)"
              />
              <div class="flex min-w-0 flex-1 flex-col gap-0.5">
                <span class="text-foreground text-sm leading-5 font-medium">
                  {{ item.displayName }}
                </span>
                <p
                  v-if="item.description"
                  class="text-foreground-muted text-xs leading-5"
                >
                  {{ item.description }}
                </p>
                <div
                  v-if="
                    item.dependencyLabels.length || item.requiredByLabels.length
                  "
                  class="mt-0.5 flex flex-wrap items-center gap-x-3 gap-y-1 text-xs"
                >
                  <span
                    v-if="item.dependencyLabels.length"
                    class="text-foreground-subtle"
                  >
                    {{
                      t("core.role.common.text.dependent_on", {
                        roles: item.dependencyLabels.join(listSeparator),
                      })
                    }}
                  </span>
                  <span
                    v-if="item.requiredByLabels.length"
                    class="text-primary-strong"
                  >
                    {{
                      t("core.role.permission_selector.text.required_by", {
                        roles: item.requiredByLabels.join(listSeparator),
                      })
                    }}
                  </span>
                </div>
              </div>
            </component>
          </li>
        </ul>
      </section>
    </div>

    <div
      v-else-if="normalizedKeyword"
      class="border-border bg-surface rounded-base flex flex-col items-center justify-center gap-2 border px-4 py-8 text-center"
    >
      <p class="text-foreground-muted text-sm">
        {{ t("core.role.permission_selector.empty.title") }}
      </p>
      <VButton size="sm" @click="keyword = ''">
        {{ t("core.role.permission_selector.empty.clear_search") }}
      </VButton>
    </div>
  </div>
</template>
