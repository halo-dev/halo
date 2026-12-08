import { computed, toValue, type MaybeRefOrGetter } from "vue";
import type { SettingSection } from "../sections/types";
import type { SettingSchemaField } from "../utils/schema";

function includes(text: string | undefined, keyword: string) {
  return !!text && text.toLowerCase().includes(keyword);
}

function findFieldHits(
  fields: SettingSchemaField[],
  keyword: string,
  parent?: string
): string[] {
  return fields.flatMap((field) => {
    const label = field.label || field.name;
    const path = parent ? `${parent} / ${label}` : label;
    const childHits = findFieldHits(field.children, keyword, path);
    if (childHits.length) {
      return childHits;
    }
    return includes(field.label, keyword) ||
      includes(field.help, keyword) ||
      includes(field.name, keyword)
      ? [path]
      : [];
  });
}

/**
 * Matches a section against the search keyword. Returns the labels of the
 * matching fields, an empty list when the section matches as a whole, or
 * `undefined` when it does not match.
 */
export function searchSettingSection(
  section: SettingSection,
  keyword: string
): string[] | undefined {
  const normalized = keyword.trim().toLowerCase();
  if (!normalized) {
    return [];
  }

  const hits = findFieldHits(section.fields, normalized);
  if (hits.length) {
    return hits;
  }

  const matched = [section.title, ...section.searchTerms].some((text) =>
    includes(text, normalized)
  );
  return matched ? [] : undefined;
}

export interface SettingSearchResult {
  section: SettingSection;
  hits: string[];
  matched: boolean;
}

export function useSettingsSearch(
  sections: MaybeRefOrGetter<SettingSection[]>,
  keyword: MaybeRefOrGetter<string>
) {
  const results = computed<SettingSearchResult[]>(() =>
    toValue(sections).map((section) => {
      const hits = searchSettingSection(section, toValue(keyword));
      return { section, hits: hits ?? [], matched: hits !== undefined };
    })
  );

  return { results };
}
