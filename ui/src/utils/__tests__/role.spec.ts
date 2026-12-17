import type { Role } from "@halo-dev/api-client";
import { describe, expect, it } from "vite-plus/test";
import { rbacAnnotations } from "@/constants/annotations";
import { SUPER_ROLE_NAME } from "@/constants/constants";
import {
  isConsoleAccessDisallowed,
  parseRoleDependencies,
  resolveDeepDependencies,
  resolveDeepDependents,
  resolveRoleDependencyLabel,
  resolveRoleTemplateDescription,
  resolveRoleTemplateDisplayName,
  resolveRoleTemplateModule,
  type RoleTemplateI18n,
} from "../role";

function createRole(
  name: string,
  options?: {
    disallowAccessConsole?: boolean;
    annotations?: Record<string, string>;
  }
): Role {
  return {
    apiVersion: "v1alpha1",
    kind: "Role",
    metadata: {
      name,
      annotations: {
        ...(options?.disallowAccessConsole
          ? { [rbacAnnotations.DISALLOW_ACCESS_CONSOLE]: "true" }
          : {}),
        ...(options?.annotations || {}),
      },
    },
    rules: [],
  };
}

function createMockI18n(messages: Record<string, string>): RoleTemplateI18n {
  return {
    t: (key: string) => messages[key] ?? key,
    te: (key: string) => Object.prototype.hasOwnProperty.call(messages, key),
  };
}

describe("isConsoleAccessDisallowed", () => {
  it("does not disallow access when roles are missing", () => {
    expect(isConsoleAccessDisallowed()).toBe(false);
    expect(isConsoleAccessDisallowed([])).toBe(false);
  });

  it("disallows access when every role disallows Console access", () => {
    expect(
      isConsoleAccessDisallowed([
        createRole("post-author", { disallowAccessConsole: true }),
      ])
    ).toBe(true);
    expect(
      isConsoleAccessDisallowed([
        createRole("post-author", { disallowAccessConsole: true }),
        createRole("post-contributor", { disallowAccessConsole: true }),
      ])
    ).toBe(true);
  });

  it("allows access when any role allows Console access", () => {
    expect(isConsoleAccessDisallowed([createRole("post-editor")])).toBe(false);
    expect(
      isConsoleAccessDisallowed([
        createRole("post-editor"),
        createRole("post-author", { disallowAccessConsole: true }),
      ])
    ).toBe(false);
  });

  it("allows access for the super role", () => {
    expect(
      isConsoleAccessDisallowed([
        createRole(SUPER_ROLE_NAME),
        createRole("post-author", { disallowAccessConsole: true }),
      ])
    ).toBe(false);
  });
});

describe("parseRoleDependencies", () => {
  it("parses valid dependency arrays and ignores invalid inputs", () => {
    expect(
      parseRoleDependencies(
        createRole("a", {
          annotations: {
            [rbacAnnotations.DEPENDENCIES]: '["dep-1", "dep-2"]',
          },
        })
      )
    ).toEqual(["dep-1", "dep-2"]);

    expect(
      parseRoleDependencies(
        createRole("b", {
          annotations: {
            [rbacAnnotations.DEPENDENCIES]: "not-json",
          },
        })
      )
    ).toEqual([]);

    expect(
      parseRoleDependencies(
        createRole("c", {
          annotations: {
            [rbacAnnotations.DEPENDENCIES]: '{"foo": "bar"}',
          },
        })
      )
    ).toEqual([]);
  });
});

describe("resolveDeepDependencies & resolveDeepDependents", () => {
  const viewPosts = createRole("role-template-view-posts", {
    annotations: {
      [rbacAnnotations.DEPENDENCIES]: '["role-template-view-tags"]',
    },
  });
  const managePosts = createRole("role-template-manage-posts", {
    annotations: {
      [rbacAnnotations.DEPENDENCIES]:
        '["role-template-view-posts", "role-template-post-author"]',
    },
  });
  const postAuthor = createRole("role-template-post-author", {
    annotations: {
      [rbacAnnotations.DEPENDENCIES]: '["role-template-uc-attachment-manager"]',
    },
  });
  const ucAttachment = createRole("role-template-uc-attachment-manager");
  const templates = [viewPosts, managePosts, postAuthor, ucAttachment];

  it("resolves nested dependencies including hidden templates", () => {
    expect(resolveDeepDependencies(managePosts, templates)).toEqual([
      "role-template-view-posts",
      "role-template-view-tags",
      "role-template-post-author",
      "role-template-uc-attachment-manager",
    ]);
  });

  it("handles cyclic dependencies safely without infinite recursion", () => {
    const a = createRole("a", {
      annotations: { [rbacAnnotations.DEPENDENCIES]: '["b"]' },
    });
    const b = createRole("b", {
      annotations: { [rbacAnnotations.DEPENDENCIES]: '["a"]' },
    });
    expect(resolveDeepDependencies(a, [a, b])).toEqual(["b"]);
    expect(resolveDeepDependents("a", [a, b])).toEqual(["b"]);
  });

  it("resolves direct and transitive reverse dependents", () => {
    expect(
      resolveDeepDependents("role-template-uc-attachment-manager", templates)
    ).toEqual(["role-template-post-author", "role-template-manage-posts"]);
    expect(
      resolveDeepDependents("role-template-view-posts", templates)
    ).toEqual(["role-template-manage-posts"]);
    expect(
      resolveDeepDependents("role-template-manage-posts", templates)
    ).toEqual([]);
  });
});

describe("role template i18n helpers", () => {
  it("resolves description with i18n lookup and graceful fallback", () => {
    const i18n = createMockI18n({
      "core.rbac.descriptions.role-template-view-posts": "查看所有文章",
      "core.rbac.Custom i18n desc": "自定义翻译描述",
    });

    const builtIn = createRole("role-template-view-posts", {
      annotations: {
        [rbacAnnotations.DESCRIPTION]: "View all posts",
      },
    });
    expect(resolveRoleTemplateDescription(builtIn, i18n)).toBe("查看所有文章");

    const directKey = createRole("role-template-plugin-direct", {
      annotations: {
        [rbacAnnotations.DESCRIPTION]: "Custom i18n desc",
      },
    });
    expect(resolveRoleTemplateDescription(directKey, i18n)).toBe(
      "自定义翻译描述"
    );

    const rawFallback = createRole("role-template-plugin-raw", {
      annotations: {
        [rbacAnnotations.DESCRIPTION]: "Manage {orders} & refunds.",
      },
    });
    expect(resolveRoleTemplateDescription(rawFallback, i18n)).toBe(
      "Manage {orders} & refunds."
    );

    const withoutDescription = createRole("role-template-no-desc");
    expect(resolveRoleTemplateDescription(withoutDescription, i18n)).toBe("");
  });

  it("resolves module, display name, and dependency labels with fallback", () => {
    const i18n = createMockI18n({
      "core.rbac.Posts Management": "文章",
      "core.rbac.Post View": "文章查看",
      "core.rbac.role-template-view-tags": "标签查看",
      "core.role.permission_selector.text.other_module": "其他",
    });

    const pluginDep = createRole("role-template-plugin-view", {
      annotations: {
        [rbacAnnotations.DISPLAY_NAME]: "Plugin View Custom",
      },
    });
    const postView = createRole("role-template-view-posts", {
      annotations: {
        [rbacAnnotations.DISPLAY_NAME]: "Post View",
      },
    });

    expect(resolveRoleTemplateModule("Posts Management", i18n)).toBe("文章");
    expect(resolveRoleTemplateModule("Plugin Module", i18n)).toBe(
      "Plugin Module"
    );
    expect(resolveRoleTemplateModule(undefined, i18n)).toBe("其他");
    expect(resolveRoleTemplateDisplayName(postView, i18n)).toBe("文章查看");
    expect(resolveRoleTemplateDisplayName(pluginDep, i18n)).toBe(
      "Plugin View Custom"
    );
    expect(
      resolveRoleDependencyLabel(
        "role-template-view-tags",
        [postView, pluginDep],
        i18n
      )
    ).toBe("标签查看");
    expect(
      resolveRoleDependencyLabel(
        "role-template-plugin-view",
        [postView, pluginDep],
        i18n
      )
    ).toBe("Plugin View Custom");
  });
});
