import type { SettingForm } from "@halo-dev/api-client";
import { IconSettings } from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { computed, markRaw } from "vue";
import { useI18n } from "vue-i18n";
import {
  settingSectionCategories,
  settingSectionDefinitions,
} from "../sections";
import type {
  SettingSection,
  SettingSectionCategory,
  SettingSectionDefinition,
} from "../sections/types";
import { getSchemaFields } from "../utils/schema";
import { useSystemSetting } from "./use-system-config";

const FALLBACK_CATEGORY = "other";
const FALLBACK_PRIORITY = 1000;

interface ResolveOptions {
  forms: SettingForm[];
  definitions: SettingSectionDefinition[];
  categories: SettingSectionCategory[];
  translate: (key: string) => string;
  hasPermission: (permissions: string[]) => boolean;
}

/**
 * Combines the groups of the `system` Setting with their definitions. Every
 * backend group gets a section, in the order of the categories and then of
 * the definitions; groups without a definition follow in backend order.
 */
export function resolveSettingSections({
  forms,
  definitions,
  categories,
  translate,
  hasPermission,
}: ResolveOptions): SettingSection[] {
  const definitionById = new Map(definitions.map((item) => [item.id, item]));
  const categoryById = new Map(categories.map((item) => [item.id, item]));
  const fallbackCategory = categoryById.get(FALLBACK_CATEGORY) ?? {
    id: FALLBACK_CATEGORY,
    label: FALLBACK_CATEGORY,
    priority: Number.MAX_SAFE_INTEGER,
  };

  const isAllowed = (definition?: SettingSectionDefinition) =>
    !definition?.permissions?.length || hasPermission(definition.permissions);

  const entries: { section: SettingSection; priority: number }[] = [];

  forms.forEach((form, index) => {
    const definition = definitionById.get(form.group);
    if (!isAllowed(definition)) {
      return;
    }
    entries.push({
      section: {
        id: form.group,
        title: definition?.title
          ? translate(definition.title)
          : form.label || form.group,
        navTitle: definition?.navTitle
          ? translate(definition.navTitle)
          : undefined,
        icon: definition?.icon ?? markRaw(IconSettings),
        category:
          (definition && categoryById.get(definition.category)) ??
          fallbackCategory,
        definition,
        form,
        fields: getSchemaFields(form.formSchema),
        searchTerms: [
          form.label,
          ...(definition?.keywords ?? []).map(translate),
        ].filter((text): text is string => !!text),
      },
      priority: definition?.priority ?? FALLBACK_PRIORITY + index,
    });
  });

  const groups = new Set(forms.map((form) => form.group));
  definitions
    .filter(
      (definition) =>
        definition.component &&
        !groups.has(definition.id) &&
        isAllowed(definition)
    )
    .forEach((definition) => {
      entries.push({
        section: {
          id: definition.id,
          title: definition.title ? translate(definition.title) : definition.id,
          navTitle: definition.navTitle
            ? translate(definition.navTitle)
            : undefined,
          icon: definition.icon,
          category: categoryById.get(definition.category) ?? fallbackCategory,
          definition,
          fields: [],
          searchTerms: (definition.keywords ?? []).map(translate),
        },
        priority: definition.priority,
      });
    });

  return entries
    .sort(
      (a, b) =>
        a.section.category.priority - b.section.category.priority ||
        a.priority - b.priority
    )
    .map((entry) => entry.section);
}

/** The sections of the settings page the current user may see. */
export function useSettingSections() {
  const { t } = useI18n();
  const { data: setting, isLoading } = useSystemSetting();

  const sections = computed(() =>
    setting.value
      ? resolveSettingSections({
          forms: setting.value.spec.forms,
          definitions: settingSectionDefinitions,
          categories: settingSectionCategories,
          translate: (key) => t(key),
          hasPermission: (permissions) => utils.permission.has(permissions),
        })
      : []
  );

  return { sections, isLoading };
}
