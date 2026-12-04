import type { GlobalSearchResult } from "./types";

export const COMMAND_PALETTE_NAVIGATION_LIMIT = 5;
export const COMMAND_PALETTE_HISTORY_LIMIT = 5;

export interface CommandPaletteSectionAction {
  label: string;
  onSelect: () => void;
}

export interface CommandPaletteSection {
  id: string;
  label: string;
  items: GlobalSearchResult[];
  action?: CommandPaletteSectionAction;
}

const RESULT_SOURCE_ORDER = [
  "routes",
  "posts",
  "single-pages",
  "attachments",
  "users",
  "tags",
  "plugins",
  "categories",
  "settings",
  "theme-settings",
] as const;

function sourcePriority(sourceId: string) {
  const index = RESULT_SOURCE_ORDER.indexOf(
    sourceId as (typeof RESULT_SOURCE_ORDER)[number]
  );
  return index === -1 ? RESULT_SOURCE_ORDER.length : index;
}

/**
 * Groups the flat result list by provider while preserving a stable source
 * order. Sections use the localized group label of their first item.
 */
export function groupSearchResults(
  results: GlobalSearchResult[]
): CommandPaletteSection[] {
  const groups = new Map<string, GlobalSearchResult[]>();

  for (const result of results) {
    const items = groups.get(result.sourceId);
    if (items) {
      items.push(result);
    } else {
      groups.set(result.sourceId, [result]);
    }
  }

  return [...groups.entries()]
    .sort(([left], [right]) => sourcePriority(left) - sourcePriority(right))
    .map(([sourceId, items]) => ({
      id: `results:${sourceId}`,
      label: items[0].group,
      items,
    }));
}

interface CreateDefaultSectionsOptions {
  history: GlobalSearchResult[];
  navigation: GlobalSearchResult[];
  recentPosts: GlobalSearchResult[];
  labels: {
    history: string;
    navigation: string;
    recentPosts: string;
  };
  clearHistoryLabel: string;
  onClearHistory: () => void;
}

/**
 * Builds the sections shown before the user types. Empty sections are omitted
 * so the palette never renders a heading without content.
 */
export function createDefaultSections(
  options: CreateDefaultSectionsOptions
): CommandPaletteSection[] {
  const sections: CommandPaletteSection[] = [];

  if (options.history.length) {
    sections.push({
      id: "history",
      label: options.labels.history,
      items: options.history.slice(0, COMMAND_PALETTE_HISTORY_LIMIT),
      action: {
        label: options.clearHistoryLabel,
        onSelect: options.onClearHistory,
      },
    });
  }

  if (options.navigation.length) {
    sections.push({
      id: "navigation",
      label: options.labels.navigation,
      items: options.navigation,
    });
  }

  if (options.recentPosts.length) {
    sections.push({
      id: "recent-posts",
      label: options.labels.recentPosts,
      items: options.recentPosts,
    });
  }

  return sections;
}
