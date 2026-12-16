import type { CustomTemplates, TemplateDescriptor } from "@halo-dev/api-client";

export type ThemeCustomTemplateType = "post" | "category" | "page";

export interface ThemeCustomTemplateGroup {
  type: ThemeCustomTemplateType;
  labelKey: string;
  summaryKey: string;
  templates: TemplateDescriptor[];
}

interface CustomTemplateGroupDefinition {
  type: ThemeCustomTemplateType;
  labelKey: string;
  summaryKey: string;
}

const CUSTOM_TEMPLATE_GROUP_DEFINITIONS: readonly CustomTemplateGroupDefinition[] =
  [
    {
      type: "post",
      labelKey: /* @x18n-key */ "core.theme.detail.custom_templates.types.post",
      summaryKey:
        /* @x18n-key */ "core.theme.detail.custom_templates.summary.post",
    },
    {
      type: "category",
      labelKey:
        /* @x18n-key */ "core.theme.detail.custom_templates.types.category",
      summaryKey:
        /* @x18n-key */ "core.theme.detail.custom_templates.summary.category",
    },
    {
      type: "page",
      labelKey: /* @x18n-key */ "core.theme.detail.custom_templates.types.page",
      summaryKey:
        /* @x18n-key */ "core.theme.detail.custom_templates.summary.page",
    },
  ];

/**
 * Returns non-empty custom template groups in canonical content-type order:
 * posts, categories, and single pages.
 */
export function getThemeCustomTemplateGroups(
  customTemplates?: CustomTemplates
): ThemeCustomTemplateGroup[] {
  if (!customTemplates) {
    return [];
  }

  const groups: ThemeCustomTemplateGroup[] = [];

  for (const definition of CUSTOM_TEMPLATE_GROUP_DEFINITIONS) {
    const rawTemplates = customTemplates[definition.type];
    if (!rawTemplates || rawTemplates.length === 0) {
      continue;
    }

    const validTemplates = rawTemplates.filter(
      (template) => Boolean(template?.file) || Boolean(template?.name)
    );

    if (validTemplates.length === 0) {
      continue;
    }

    groups.push({
      type: definition.type,
      labelKey: definition.labelKey,
      summaryKey: definition.summaryKey,
      templates: validTemplates,
    });
  }

  return groups;
}

/**
 * Counts the total number of custom templates across all groups.
 */
export function getThemeCustomTemplateCount(
  groups: readonly ThemeCustomTemplateGroup[]
): number {
  return groups.reduce((total, group) => total + group.templates.length, 0);
}
