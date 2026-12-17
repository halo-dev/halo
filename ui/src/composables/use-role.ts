import type { Role } from "@halo-dev/api-client";
import { coreApiClient } from "@halo-dev/api-client";
import { Toast } from "@halo-dev/components";
import {
  computed,
  ref,
  toValue,
  type ComputedRef,
  type MaybeRefOrGetter,
  type Ref,
} from "vue";
import { useI18n } from "vue-i18n";
import { rbacAnnotations } from "@/constants/annotations";
import { resolveDeepDependencies, resolveDeepDependents } from "@/utils/role";

export interface RoleTemplateGroup {
  module: string | null | undefined;
  roles: Role[];
}

export interface GroupSelectionState {
  selectedCount: number;
  totalCount: number;
  allSelected: boolean;
  indeterminate: boolean;
}

export interface RoleTemplateSelectionResult {
  added: string[];
  autoSelectedDependencies: string[];
  removed: string[];
  cascadedDependents: string[];
}

interface useRoleFormReturn {
  formState: Ref<Role>;
  isSubmitting: Ref<boolean>;
  isUpdateMode: ComputedRef<boolean>;
  handleCreateOrUpdate: () => Promise<void>;
}

interface useRoleTemplateSelectionReturn {
  selectedRoleTemplates: Ref<Set<string>>;
  roleTemplateGroups: ComputedRef<RoleTemplateGroup[]>;
  handleRoleTemplateSelect: (e: Event) => void;
  selectRoleTemplates: (names: string[]) => RoleTemplateSelectionResult;
  deselectRoleTemplates: (names: string[]) => RoleTemplateSelectionResult;
  toggleRoleTemplate: (
    name: string,
    checked?: boolean
  ) => RoleTemplateSelectionResult;
  toggleGroup: (
    roles: Role[],
    checked?: boolean
  ) => RoleTemplateSelectionResult;
  clearAll: () => void;
  getGroupSelectionState: (
    roles: Role[],
    allChecked?: boolean
  ) => GroupSelectionState;
  getSelectedDependents: (roleName: string) => Role[];
}

/**
 * Create or update a role.
 *
 * @returns {useRoleFormReturn}
 */
export function useRoleForm(): useRoleFormReturn {
  const { t } = useI18n();

  const formState = ref<Role>({
    apiVersion: "v1alpha1",
    kind: "Role",
    metadata: {
      name: "",
      generateName: "role-",
      labels: {},
      annotations: {
        [rbacAnnotations.DEPENDENCIES]: "",
        [rbacAnnotations.DISPLAY_NAME]: "",
      },
    },
    rules: [],
  });
  const isSubmitting = ref(false);

  const isUpdateMode = computed(() => {
    return !!formState.value.metadata.creationTimestamp;
  });

  const handleCreateOrUpdate = async () => {
    try {
      isSubmitting.value = true;
      if (isUpdateMode.value) {
        const { data } = await coreApiClient.role.updateRole({
          name: formState.value.metadata.name,
          role: formState.value,
        });

        formState.value = data;
      } else {
        const { data } = await coreApiClient.role.createRole({
          role: formState.value,
        });

        formState.value = data;
      }

      Toast.success(t("core.common.toast.save_success"));
    } catch (e) {
      console.error(e);
    } finally {
      isSubmitting.value = false;
    }
  };

  return {
    formState,
    isSubmitting,
    isUpdateMode,
    handleCreateOrUpdate,
  };
}

/**
 * Logic for selecting role templates
 *
 * @returns {useRoleTemplateSelectionReturn}
 */
export function useRoleTemplateSelection(
  roleTemplates: MaybeRefOrGetter<Role[] | undefined>,
  externalSelected?: Ref<Set<string>>
): useRoleTemplateSelectionReturn {
  const selectedRoleTemplates = externalSelected ?? ref<Set<string>>(new Set());

  const templateList = computed<Role[]>(() => toValue(roleTemplates) || []);

  const roleByName = computed(
    () => new Map(templateList.value.map((role) => [role.metadata.name, role]))
  );

  const roleTemplateGroups = computed<RoleTemplateGroup[]>(() => {
    const groups: RoleTemplateGroup[] = [];
    templateList.value.forEach((role) => {
      const moduleName = role.metadata.annotations?.[rbacAnnotations.MODULE];
      const group = groups.find((group) => group.module === moduleName);
      if (group) {
        group.roles.push(role);
      } else {
        groups.push({
          module: moduleName,
          roles: [role],
        });
      }
    });
    return groups;
  });

  const selectRoleTemplates = (
    names: string[]
  ): RoleTemplateSelectionResult => {
    const templates = templateList.value;
    const requestedSet = new Set(names);
    const previous = selectedRoleTemplates.value;
    const next = new Set(previous);
    const added: string[] = [];
    const autoSelectedDependencies: string[] = [];

    for (const name of names) {
      const role = roleByName.value.get(name);
      if (!role) {
        continue;
      }

      if (!next.has(role.metadata.name)) {
        next.add(role.metadata.name);
        added.push(role.metadata.name);
      }

      const dependencies = resolveDeepDependencies(role, templates);
      for (const depName of dependencies) {
        if (!next.has(depName)) {
          next.add(depName);
          added.push(depName);
          if (!requestedSet.has(depName) && roleByName.value.has(depName)) {
            autoSelectedDependencies.push(depName);
          }
        }
      }
    }

    selectedRoleTemplates.value = next;

    return {
      added,
      autoSelectedDependencies,
      removed: [],
      cascadedDependents: [],
    };
  };

  const deselectRoleTemplates = (
    names: string[]
  ): RoleTemplateSelectionResult => {
    const templates = templateList.value;
    const requestedSet = new Set(names);
    const previous = selectedRoleTemplates.value;
    const cascadedSet = new Set<string>();

    for (const name of names) {
      for (const dependent of resolveDeepDependents(name, templates)) {
        if (previous.has(dependent) && !requestedSet.has(dependent)) {
          cascadedSet.add(dependent);
        }
      }
    }

    const toRemoveVisible = new Set<string>([...names, ...cascadedSet]);
    const visibleTemplateNames = new Set(roleByName.value.keys());

    const remainingVisibleNames: string[] = [];
    for (const selectedName of previous) {
      if (
        visibleTemplateNames.has(selectedName) &&
        !toRemoveVisible.has(selectedName)
      ) {
        remainingVisibleNames.push(selectedName);
      }
    }

    const removedHiddenDeps = new Set<string>();
    for (const removedName of toRemoveVisible) {
      const role = roleByName.value.get(removedName);
      if (!role) {
        continue;
      }
      for (const depName of resolveDeepDependencies(role, templates)) {
        if (!visibleTemplateNames.has(depName)) {
          removedHiddenDeps.add(depName);
        }
      }
    }

    const next = new Set<string>();
    const keptHiddenDeps = new Set<string>();

    for (const visibleName of remainingVisibleNames) {
      next.add(visibleName);
      const role = roleByName.value.get(visibleName);
      if (!role) {
        continue;
      }
      for (const depName of resolveDeepDependencies(role, templates)) {
        next.add(depName);
        if (!visibleTemplateNames.has(depName)) {
          keptHiddenDeps.add(depName);
        }
      }
    }

    for (const existingName of previous) {
      if (
        !visibleTemplateNames.has(existingName) &&
        (!removedHiddenDeps.has(existingName) ||
          keptHiddenDeps.has(existingName))
      ) {
        next.add(existingName);
      }
    }

    const removed = Array.from(toRemoveVisible).filter((name) =>
      previous.has(name)
    );
    const cascadedDependents = Array.from(cascadedSet);

    selectedRoleTemplates.value = next;

    return {
      added: [],
      autoSelectedDependencies: [],
      removed,
      cascadedDependents,
    };
  };

  const toggleRoleTemplate = (
    name: string,
    checked?: boolean
  ): RoleTemplateSelectionResult => {
    const shouldCheck = checked ?? !selectedRoleTemplates.value.has(name);
    return shouldCheck
      ? selectRoleTemplates([name])
      : deselectRoleTemplates([name]);
  };

  const toggleGroup = (
    roles: Role[],
    checked?: boolean
  ): RoleTemplateSelectionResult => {
    const names = roles.map((role) => role.metadata.name);
    if (!names.length) {
      return {
        added: [],
        autoSelectedDependencies: [],
        removed: [],
        cascadedDependents: [],
      };
    }

    const shouldCheck =
      checked ?? !names.every((name) => selectedRoleTemplates.value.has(name));

    return shouldCheck
      ? selectRoleTemplates(names)
      : deselectRoleTemplates(names);
  };

  const clearAll = () => {
    selectedRoleTemplates.value = new Set();
  };

  const getGroupSelectionState = (
    roles: Role[],
    allChecked = false
  ): GroupSelectionState => {
    const totalCount = roles.length;
    if (allChecked) {
      return {
        selectedCount: totalCount,
        totalCount,
        allSelected: totalCount > 0,
        indeterminate: false,
      };
    }

    let selectedCount = 0;
    for (const role of roles) {
      if (selectedRoleTemplates.value.has(role.metadata.name)) {
        selectedCount += 1;
      }
    }

    return {
      selectedCount,
      totalCount,
      allSelected: totalCount > 0 && selectedCount === totalCount,
      indeterminate: selectedCount > 0 && selectedCount < totalCount,
    };
  };

  const getSelectedDependents = (roleName: string): Role[] => {
    const dependents = resolveDeepDependents(roleName, templateList.value);
    const result: Role[] = [];
    for (const name of dependents) {
      if (selectedRoleTemplates.value.has(name)) {
        const role = roleByName.value.get(name);
        if (role) {
          result.push(role);
        }
      }
    }
    return result;
  };

  const handleRoleTemplateSelect = (e: Event) => {
    const { checked, value } = e.target as HTMLInputElement;
    toggleRoleTemplate(value, checked);
  };

  return {
    selectedRoleTemplates,
    roleTemplateGroups,
    handleRoleTemplateSelect,
    selectRoleTemplates,
    deselectRoleTemplates,
    toggleRoleTemplate,
    toggleGroup,
    clearAll,
    getGroupSelectionState,
    getSelectedDependents,
  };
}
