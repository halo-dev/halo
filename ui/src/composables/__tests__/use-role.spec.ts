import type { Role } from "@halo-dev/api-client";
import { describe, expect, it } from "vite-plus/test";
import { ref, watch } from "vue";
import { rbacAnnotations } from "@/constants/annotations";
import { useRoleTemplateSelection } from "../use-role";

function createTemplate(
  name: string,
  module: string,
  dependencies: string[] = []
): Role {
  return {
    apiVersion: "v1alpha1",
    kind: "Role",
    metadata: {
      name,
      annotations: {
        [rbacAnnotations.MODULE]: module,
        [rbacAnnotations.DISPLAY_NAME]: name,
        ...(dependencies.length
          ? { [rbacAnnotations.DEPENDENCIES]: JSON.stringify(dependencies) }
          : {}),
      },
    },
    rules: [],
  };
}

describe("useRoleTemplateSelection", () => {
  const templates = ref<Role[]>([
    createTemplate("role-template-view-posts", "Posts Management", [
      "role-template-view-tags",
    ]),
    createTemplate("role-template-manage-posts", "Posts Management", [
      "role-template-view-posts",
      "role-template-manage-tags",
      "role-template-post-author",
    ]),
    createTemplate("role-template-post-author", "Posts Management", [
      "role-template-uc-attachment-manager",
    ]),
    createTemplate("role-template-view-attachments", "Attachments Management"),
    createTemplate(
      "role-template-uc-attachment-manager",
      "Attachments Management"
    ),
  ]);

  it("groups templates by module", () => {
    const { roleTemplateGroups } = useRoleTemplateSelection(templates);
    expect(roleTemplateGroups.value).toHaveLength(2);
    expect(roleTemplateGroups.value[0].module).toBe("Posts Management");
    expect(roleTemplateGroups.value[0].roles).toHaveLength(3);
    expect(roleTemplateGroups.value[1].module).toBe("Attachments Management");
    expect(roleTemplateGroups.value[1].roles).toHaveLength(2);
  });

  it("selects deep dependencies and replaces the Set reference for shallow watchers", async () => {
    const { selectedRoleTemplates, toggleRoleTemplate } =
      useRoleTemplateSelection(templates);

    let watchTriggered = 0;
    watch(
      () => selectedRoleTemplates.value,
      () => {
        watchTriggered += 1;
      }
    );

    const result = toggleRoleTemplate("role-template-manage-posts", true);

    expect(Array.from(selectedRoleTemplates.value)).toEqual(
      expect.arrayContaining([
        "role-template-manage-posts",
        "role-template-view-posts",
        "role-template-view-tags",
        "role-template-manage-tags",
        "role-template-post-author",
        "role-template-uc-attachment-manager",
      ])
    );
    expect(result.autoSelectedDependencies).toEqual(
      expect.arrayContaining([
        "role-template-view-posts",
        "role-template-post-author",
        "role-template-uc-attachment-manager",
      ])
    );

    await Promise.resolve();
    expect(watchTriggered).toBe(1);
  });

  it("cascades deselection to dependents and cleans up orphaned hidden dependencies", () => {
    const { selectedRoleTemplates, toggleRoleTemplate } =
      useRoleTemplateSelection(templates);

    toggleRoleTemplate("role-template-manage-posts", true);
    selectedRoleTemplates.value = new Set([
      ...selectedRoleTemplates.value,
      "role-template-custom-hidden",
    ]);

    const result = toggleRoleTemplate(
      "role-template-uc-attachment-manager",
      false
    );

    expect(result.cascadedDependents).toEqual([
      "role-template-post-author",
      "role-template-manage-posts",
    ]);
    expect(selectedRoleTemplates.value.has("role-template-manage-posts")).toBe(
      false
    );
    expect(selectedRoleTemplates.value.has("role-template-post-author")).toBe(
      false
    );
    expect(
      selectedRoleTemplates.value.has("role-template-uc-attachment-manager")
    ).toBe(false);
    // manage-tags was only pulled in by manage-posts, so it is cleaned up
    expect(selectedRoleTemplates.value.has("role-template-manage-tags")).toBe(
      false
    );
    // view-posts remains selected along with its hidden dependency view-tags
    expect(selectedRoleTemplates.value.has("role-template-view-posts")).toBe(
      true
    );
    expect(selectedRoleTemplates.value.has("role-template-view-tags")).toBe(
      true
    );
    // Unrelated pre-existing hidden template is preserved
    expect(selectedRoleTemplates.value.has("role-template-custom-hidden")).toBe(
      true
    );
  });

  it("supports group selection, indeterminate state, and cross-group cascade deselect", () => {
    const { roleTemplateGroups, toggleGroup, getGroupSelectionState } =
      useRoleTemplateSelection(templates);

    const postsGroup = roleTemplateGroups.value[0];
    const attachmentsGroup = roleTemplateGroups.value[1];

    toggleGroup(postsGroup.roles, true);

    expect(getGroupSelectionState(postsGroup.roles)).toEqual({
      selectedCount: 3,
      totalCount: 3,
      allSelected: true,
      indeterminate: false,
    });
    expect(getGroupSelectionState(attachmentsGroup.roles)).toEqual({
      selectedCount: 1,
      totalCount: 2,
      allSelected: false,
      indeterminate: true,
    });

    const deselectResult = toggleGroup(attachmentsGroup.roles, false);
    expect(deselectResult.cascadedDependents).toEqual([
      "role-template-post-author",
      "role-template-manage-posts",
    ]);
    expect(getGroupSelectionState(attachmentsGroup.roles).selectedCount).toBe(
      0
    );
    expect(getGroupSelectionState(postsGroup.roles)).toEqual({
      selectedCount: 1,
      totalCount: 3,
      allSelected: false,
      indeterminate: true,
    });
  });

  it("keeps handleRoleTemplateSelect backward compatible", () => {
    const { selectedRoleTemplates, handleRoleTemplateSelect } =
      useRoleTemplateSelection(templates);

    handleRoleTemplateSelect({
      target: {
        checked: true,
        value: "role-template-post-author",
      },
    } as unknown as Event);

    expect(selectedRoleTemplates.value.has("role-template-post-author")).toBe(
      true
    );
    expect(
      selectedRoleTemplates.value.has("role-template-uc-attachment-manager")
    ).toBe(true);

    handleRoleTemplateSelect({
      target: {
        checked: false,
        value: "role-template-uc-attachment-manager",
      },
    } as unknown as Event);

    expect(selectedRoleTemplates.value.has("role-template-post-author")).toBe(
      false
    );
  });
});
