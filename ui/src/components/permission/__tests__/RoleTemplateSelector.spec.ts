import type { Role } from "@halo-dev/api-client";
import { Toast } from "@halo-dev/components";
import { mount } from "@vue/test-utils";
import { beforeEach, describe, expect, it, vi } from "vite-plus/test";
import { ref } from "vue";
import { createI18n } from "vue-i18n";
import { rbacAnnotations } from "@/constants/annotations";
import RoleTemplateSelector from "../RoleTemplateSelector.vue";

vi.mock("vue-router", () => ({
  useRouter: () => ({
    hasRoute: () => false,
  }),
}));

const messages = {
  en: {
    "core.common.buttons.clear": "Clear",
    "core.role.common.text.dependent_on": "Dependent on {roles}",
    "core.role.common.text.provided_by_plugin": "Provided by {plugin}",
    "core.role.permission_selector.search.placeholder": "Search permissions...",
    "core.role.permission_selector.summary.selected_count":
      "Selected {selected} / {total}",
    "core.role.permission_selector.summary.total_count": "{count} permissions",
    "core.role.permission_selector.actions.expand_all": "Expand all",
    "core.role.permission_selector.actions.collapse_all": "Collapse all",
    "core.role.permission_selector.actions.clear": "Clear",
    "core.role.permission_selector.empty.title": "No permissions match.",
    "core.role.permission_selector.empty.clear_search": "Clear search",
    "core.role.permission_selector.text.required_by": "Required by {roles}",
    "core.role.permission_selector.text.other_module": "Other",
    "core.role.permission_selector.toast.deselected_dependents":
      "Also deselected dependent permissions: {roles}",
    "core.role.permission_selector.toast.selected_dependencies":
      "Also selected required permissions: {roles}",
    "core.rbac.Posts Management": "Posts",
    "core.rbac.Post Manage": "Post Manage",
    "core.rbac.Post View": "Post View",
    "core.rbac.role-template-view-posts": "Post View",
    "core.rbac.role-template-manage-posts": "Post Manage",
    "core.rbac.descriptions.role-template-manage-posts":
      "Create, edit, publish, and delete all posts",
    "core.rbac.descriptions.role-template-view-posts":
      "View all posts and revision history",
    "core.rbac.Attachments Management": "Attachments",
    "core.rbac.Attachment View": "Attachment View",
    "core.rbac.Plugin Custom Module": "Plugin Custom Module",
  },
};

function createTestTemplates(): Role[] {
  return [
    {
      apiVersion: "v1alpha1",
      kind: "Role",
      metadata: {
        name: "role-template-manage-posts",
        annotations: {
          [rbacAnnotations.MODULE]: "Posts Management",
          [rbacAnnotations.DISPLAY_NAME]: "Post Manage",
          [rbacAnnotations.DESCRIPTION]:
            "Create, edit, publish, and delete all posts",
          [rbacAnnotations.DEPENDENCIES]: '["role-template-view-posts"]',
        },
      },
      rules: [],
    },
    {
      apiVersion: "v1alpha1",
      kind: "Role",
      metadata: {
        name: "role-template-view-posts",
        annotations: {
          [rbacAnnotations.MODULE]: "Posts Management",
          [rbacAnnotations.DISPLAY_NAME]: "Post View",
          [rbacAnnotations.DESCRIPTION]: "View all posts and revision history",
        },
      },
      rules: [],
    },
    {
      apiVersion: "v1alpha1",
      kind: "Role",
      metadata: {
        name: "role-template-view-attachments",
        annotations: {
          [rbacAnnotations.MODULE]: "Attachments Management",
          [rbacAnnotations.DISPLAY_NAME]: "Attachment View",
        },
      },
      rules: [],
    },
    {
      apiVersion: "v1alpha1",
      kind: "Role",
      metadata: {
        name: "role-template-plugin-raw",
        annotations: {
          [rbacAnnotations.MODULE]: "Plugin Custom Module",
          [rbacAnnotations.DISPLAY_NAME]: "Plugin Custom Action",
          [rbacAnnotations.DESCRIPTION]: "Raw untranslated plugin description",
        },
      },
      rules: [],
    },
  ];
}

function mountSelector(options?: {
  selected?: Set<string>;
  disabled?: boolean;
  allChecked?: boolean;
  readonly?: boolean;
  defaultExpandMode?: "auto" | "all" | "none";
}) {
  const i18n = createI18n({
    legacy: false,
    locale: "en",
    fallbackLocale: "en",
    messages,
  });
  const model = ref<Set<string>>(options?.selected || new Set());
  const wrapper = mount(RoleTemplateSelector, {
    props: {
      roleTemplates: createTestTemplates(),
      modelValue: model.value,
      "onUpdate:modelValue": (value: Set<string>) => {
        model.value = value;
        wrapper.setProps({ modelValue: value });
      },
      disabled: options?.disabled,
      allChecked: options?.allChecked,
      readonly: options?.readonly,
      defaultExpandMode: options?.defaultExpandMode ?? "all",
    },
    global: {
      plugins: [i18n],
      stubs: {
        RouterLink: true,
      },
    },
  });
  return { wrapper, model };
}

describe("RoleTemplateSelector", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it("renders translated descriptions, raw fallback descriptions, and omits missing descriptions", () => {
    const { wrapper } = mountSelector();

    expect(wrapper.text()).toContain(
      "Create, edit, publish, and delete all posts"
    );
    expect(wrapper.text()).toContain("Raw untranslated plugin description");
    expect(wrapper.text()).toContain("Selected 0 / 4");

    const attachmentItem = wrapper
      .findAll("li")
      .find((li) => li.text().includes("Attachment View"));
    expect(attachmentItem?.find("p").exists()).toBe(false);
  });

  it("supports group selection, indeterminate state, and cascade deselect with toast notification", async () => {
    const toastSpy = vi.spyOn(Toast, "info").mockImplementation(() => ({
      close: vi.fn(),
    }));
    const { wrapper, model } = mountSelector();

    const postsSection = wrapper.findAll("section")[0];
    const groupCheckbox = postsSection.find<HTMLInputElement>(
      'input[type="checkbox"]'
    );
    const itemCheckboxes = postsSection.findAll<HTMLInputElement>(
      'li input[type="checkbox"]'
    );

    // Check only Post View -> group becomes indeterminate (1/2)
    await itemCheckboxes[1].setValue(true);
    expect(model.value.has("role-template-view-posts")).toBe(true);
    expect(groupCheckbox.element.indeterminate).toBe(true);
    expect(groupCheckbox.element.checked).toBe(false);
    expect(postsSection.text()).toContain("1/2");

    // Check group checkbox -> selects Post Manage too (2/2)
    await groupCheckbox.setValue(true);
    expect(model.value.has("role-template-manage-posts")).toBe(true);
    expect(groupCheckbox.element.indeterminate).toBe(false);
    expect(groupCheckbox.element.checked).toBe(true);
    expect(postsSection.text()).toContain("2/2");
    expect(postsSection.text()).toContain("Required by Post Manage");

    // Uncheck Post View -> cascades to Post Manage and notifies via Toast.info
    await itemCheckboxes[1].setValue(false);
    expect(model.value.has("role-template-view-posts")).toBe(false);
    expect(model.value.has("role-template-manage-posts")).toBe(false);
    expect(toastSpy).toHaveBeenCalledWith(
      "Also deselected dependent permissions: Post Manage"
    );
  });

  it("filters groups by description and display name and shows empty state", async () => {
    const { wrapper } = mountSelector({ defaultExpandMode: "none" });

    const searchInput = wrapper.find<HTMLInputElement>('input[type="text"]');
    await searchInput.setValue("untranslated plugin");

    expect(wrapper.findAll("section")).toHaveLength(1);
    expect(wrapper.text()).toContain("Plugin Custom Action");
    expect(wrapper.find("section ul").attributes("style") || "").not.toContain(
      "display: none"
    );

    await searchInput.setValue("no-such-permission-xyz");
    expect(wrapper.findAll("section")).toHaveLength(0);
    expect(wrapper.text()).toContain("No permissions match.");

    await wrapper.find("button").trigger("click");
    expect(searchInput.element.value).toBe("");
    expect(wrapper.findAll("section")).toHaveLength(3);
  });

  it("handles disabled, allChecked, and readonly modes", () => {
    const { wrapper: superWrapper } = mountSelector({
      disabled: true,
      allChecked: true,
    });
    const checkboxes = superWrapper.findAll<HTMLInputElement>(
      'input[type="checkbox"]'
    );
    expect(checkboxes.length).toBeGreaterThan(0);
    expect(checkboxes.every((c) => c.element.disabled)).toBe(true);
    expect(checkboxes.every((c) => c.element.checked)).toBe(true);
    expect(superWrapper.text()).toContain("Selected 4 / 4");

    const { wrapper: readonlyWrapper } = mountSelector({
      readonly: true,
      allChecked: true,
    });
    expect(readonlyWrapper.findAll('input[type="checkbox"]')).toHaveLength(0);
    expect(readonlyWrapper.text()).toContain("4 permissions");
  });
});
