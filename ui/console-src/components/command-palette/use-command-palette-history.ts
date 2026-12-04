import {
  IconBookRead,
  IconFolder,
  IconLink,
  IconPages,
  IconPalette,
  IconPlug,
  IconSettings,
  IconUserSettings,
} from "@halo-dev/components";
import { useStorage } from "@vueuse/core";
import {
  computed,
  markRaw,
  toValue,
  type Component,
  type MaybeRefOrGetter,
} from "vue";
import type { GlobalSearchResult } from "./types";

const DEFAULT_STORAGE_KEY = "core.console.command-palette.history.anonymous";
const MAX_HISTORY_ENTRIES = 8;

interface StoredHistoryEntry {
  id: string;
  sourceId: string;
  title: string;
  context?: string;
  group: string;
  route: GlobalSearchResult["route"];
  iconSrc?: string;
  visitedAt: number;
}

const SOURCE_ICONS: Record<string, Component> = {
  routes: IconLink,
  posts: IconBookRead,
  "single-pages": IconPages,
  attachments: IconFolder,
  users: IconUserSettings,
  tags: IconBookRead,
  plugins: IconPlug,
  categories: IconBookRead,
  settings: IconSettings,
  "theme-settings": IconPalette,
};

const historySerializer = {
  read(raw: string): StoredHistoryEntry[] {
    try {
      const parsed = JSON.parse(raw) as unknown;
      return Array.isArray(parsed) ? parsed.filter(isStoredHistoryEntry) : [];
    } catch {
      return [];
    }
  },
  write(value: StoredHistoryEntry[]): string {
    return JSON.stringify(value);
  },
};

function isStoredHistoryEntry(value: unknown): value is StoredHistoryEntry {
  if (!value || typeof value !== "object") {
    return false;
  }

  const entry = value as Partial<StoredHistoryEntry>;
  const route = entry.route;
  const isLegacyRouteNameOnly =
    entry.sourceId === "routes" &&
    !!route &&
    typeof route === "object" &&
    "name" in route &&
    !("path" in route) &&
    !("params" in route) &&
    !("query" in route) &&
    !("hash" in route);

  return (
    typeof entry.id === "string" &&
    typeof entry.sourceId === "string" &&
    typeof entry.title === "string" &&
    entry.title.length > 0 &&
    typeof entry.group === "string" &&
    typeof entry.visitedAt === "number" &&
    (typeof route === "string" || (!!route && typeof route === "object")) &&
    !isLegacyRouteNameOnly
  );
}

function resolveIcon(entry: StoredHistoryEntry): GlobalSearchResult["icon"] {
  if (entry.iconSrc) {
    return { src: entry.iconSrc };
  }
  return {
    component: markRaw(SOURCE_ICONS[entry.sourceId] ?? IconLink),
  };
}

interface UseCommandPaletteHistoryOptions {
  storageKey?: MaybeRefOrGetter<string>;
}

/**
 * Persists the results a user opened from the command palette. Entries are
 * isolated by the caller-provided storage key (normally the current user) and
 * capped so the default state stays short.
 */
export function useCommandPaletteHistory(
  options: UseCommandPaletteHistoryOptions = {}
) {
  const storageKey = computed(
    () => toValue(options.storageKey) || DEFAULT_STORAGE_KEY
  );
  const storedEntries = useStorage<StoredHistoryEntry[]>(
    storageKey,
    [],
    undefined,
    {
      serializer: historySerializer,
    }
  );

  const items = computed<GlobalSearchResult[]>(() =>
    storedEntries.value.map((entry) => ({
      id: entry.id,
      sourceId: entry.sourceId,
      title: entry.title,
      context: entry.context,
      icon: resolveIcon(entry),
      group: entry.group,
      route: entry.route,
    }))
  );

  function add(item: GlobalSearchResult) {
    const entry: StoredHistoryEntry = {
      id: item.id,
      sourceId: item.sourceId,
      title: item.title,
      context: item.context,
      group: item.group,
      route: item.route,
      iconSrc: "src" in item.icon ? item.icon.src : undefined,
      visitedAt: Date.now(),
    };

    storedEntries.value = [
      entry,
      ...storedEntries.value.filter(
        (storedEntry) => storedEntry.id !== entry.id
      ),
    ].slice(0, MAX_HISTORY_ENTRIES);
  }

  function clear() {
    storedEntries.value = [];
  }

  return {
    items,
    add,
    clear,
  };
}
