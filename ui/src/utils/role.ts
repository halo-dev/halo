import type { Role } from "@halo-dev/api-client";
import { rbacAnnotations } from "@/constants/annotations";
import { SUPER_ROLE_NAME } from "@/constants/constants";

export interface RoleTemplateI18n {
  t: (key: string) => string;
  te: (key: string, locale?: string) => boolean;
}

export function isConsoleAccessDisallowed(roles?: Role[]): boolean {
  if (roles?.some((role) => role.metadata.name === SUPER_ROLE_NAME)) {
    return false;
  }

  return (
    !!roles?.length &&
    roles.every(
      (role) =>
        role.metadata.annotations?.[rbacAnnotations.DISALLOW_ACCESS_CONSOLE] ===
        "true"
    )
  );
}

export function parseRoleDependencies(role?: Role): string[] {
  const raw = role?.metadata.annotations?.[rbacAnnotations.DEPENDENCIES];
  if (!raw) {
    return [];
  }

  try {
    const parsed = JSON.parse(raw);
    if (!Array.isArray(parsed)) {
      return [];
    }
    return parsed.filter((item): item is string => typeof item === "string");
  } catch {
    return [];
  }
}

export function resolveDeepDependencies(
  role: Role,
  roleTemplates: Role[],
  visited = new Set<string>()
): string[] {
  if (!role) {
    return [];
  }

  const result: string[] = [];
  const roleByName = new Map(
    roleTemplates.map((item) => [item.metadata.name, item])
  );

  const collect = (current: Role) => {
    const dependencies = parseRoleDependencies(current);
    for (const depName of dependencies) {
      if (visited.has(depName)) {
        continue;
      }
      visited.add(depName);
      result.push(depName);

      const dep = roleByName.get(depName);
      if (dep) {
        collect(dep);
      }
    }
  };

  if (role.metadata.name) {
    visited.add(role.metadata.name);
  }
  collect(role);

  return result;
}

export function resolveDeepDependents(
  roleName: string,
  roleTemplates: Role[]
): string[] {
  if (!roleName || !roleTemplates.length) {
    return [];
  }

  const reverseGraph = new Map<string, string[]>();
  for (const template of roleTemplates) {
    const templateName = template.metadata.name;
    for (const depName of parseRoleDependencies(template)) {
      const dependents = reverseGraph.get(depName) || [];
      dependents.push(templateName);
      reverseGraph.set(depName, dependents);
    }
  }

  const visited = new Set<string>([roleName]);
  const result: string[] = [];
  const queue = [roleName];

  while (queue.length > 0) {
    const current = queue.shift()!;
    const directDependents = reverseGraph.get(current) || [];
    for (const dependent of directDependents) {
      if (visited.has(dependent)) {
        continue;
      }
      visited.add(dependent);
      result.push(dependent);
      queue.push(dependent);
    }
  }

  return result;
}

function hasTranslation(i18n: RoleTemplateI18n, key: string): boolean {
  return i18n.te(key) || i18n.te(key, "en");
}

function resolveTranslatedText(
  i18n: RoleTemplateI18n,
  candidateKeys: string[],
  fallback: string
): string {
  for (const key of candidateKeys) {
    if (hasTranslation(i18n, key)) {
      return i18n.t(key);
    }
  }
  return fallback;
}

export function resolveRoleTemplateModule(
  module: string | null | undefined,
  i18n: RoleTemplateI18n
): string {
  const trimmed = module?.trim();
  if (!trimmed) {
    return i18n.t("core.role.permission_selector.text.other_module");
  }
  return resolveTranslatedText(
    i18n,
    [`core.rbac.${trimmed}`, trimmed],
    trimmed
  );
}

export function resolveRoleTemplateDisplayName(
  role: Role,
  i18n: RoleTemplateI18n
): string {
  const displayName =
    role.metadata.annotations?.[rbacAnnotations.DISPLAY_NAME]?.trim();
  const roleName = role.metadata.name;

  if (displayName) {
    return resolveTranslatedText(
      i18n,
      [`core.rbac.${displayName}`, `core.rbac.${roleName}`, displayName],
      displayName
    );
  }

  return resolveTranslatedText(i18n, [`core.rbac.${roleName}`], roleName);
}

export function resolveRoleTemplateDescription(
  role: Role,
  i18n: RoleTemplateI18n
): string {
  const description =
    role.metadata.annotations?.[rbacAnnotations.DESCRIPTION]?.trim();
  if (!description) {
    return "";
  }

  return resolveTranslatedText(
    i18n,
    [
      `core.rbac.${description}`,
      `core.rbac.descriptions.${role.metadata.name}`,
      description,
    ],
    description
  );
}

export function resolveRoleDependencyLabel(
  dependencyName: string,
  roleTemplates: Role[],
  i18n: RoleTemplateI18n
): string {
  const directKey = `core.rbac.${dependencyName}`;
  if (hasTranslation(i18n, directKey)) {
    return i18n.t(directKey);
  }

  const depRole = roleTemplates.find(
    (item) => item.metadata.name === dependencyName
  );
  if (depRole) {
    return resolveRoleTemplateDisplayName(depRole, i18n);
  }

  return dependencyName;
}
