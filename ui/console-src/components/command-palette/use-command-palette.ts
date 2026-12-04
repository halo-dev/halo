import { coreMenuGroups } from "@console/router/constant";
import { consoleApiClient, type ListedPost } from "@halo-dev/api-client";
import { IconBookRead, IconLink } from "@halo-dev/components";
import { stores, utils } from "@halo-dev/ui-shared";
import { useQuery } from "@tanstack/vue-query";
import { computed, markRaw, type MaybeRefOrGetter, type Ref } from "vue";
import { useI18n } from "vue-i18n";
import { useRoute, useRouter } from "vue-router";
import { useRouteMenuGenerator } from "@/composables/use-route-menu-generator";
import { postLabels } from "@/constants/labels";
import {
  COMMAND_PALETTE_NAVIGATION_LIMIT,
  createDefaultSections,
  groupSearchResults,
  type CommandPaletteSection,
} from "./command-palette-sections";
import type { GlobalSearchProvider, GlobalSearchResult } from "./types";
import { useCommandPaletteHistory } from "./use-command-palette-history";
import { useGlobalSearch } from "./use-global-search";

const RECENT_POST_LIMIT = 5;
const RECENT_POST_STALE_TIME = 60 * 1000;

interface UseCommandPaletteOptions {
  open: Ref<boolean>;
  providers?: GlobalSearchProvider[];
  historyStorageKey?: MaybeRefOrGetter<string>;
}

/**
 * Composes the existing hybrid search with the console command-palette
 * default sections, recent-post query and per-user history.
 */
export function useCommandPalette(options: UseCommandPaletteOptions) {
  const { t } = useI18n();
  const router = useRouter();
  const route = useRoute();
  const search = useGlobalSearch(options.providers);

  const fallbackHistoryStorageKey = computed(() => {
    const currentUserStore = stores.currentUser();
    return `core.console.command-palette.history.${
      currentUserStore.currentUser?.user.metadata.name ?? "anonymous"
    }`;
  });
  const historyStorageKey =
    options.historyStorageKey ?? fallbackHistoryStorageKey;
  const history = useCommandPaletteHistory({
    storageKey: historyStorageKey,
  });

  const { data: menuData, isLoading: isMenuLoading } =
    useRouteMenuGenerator(coreMenuGroups);

  const navigationItems = computed<GlobalSearchResult[]>(() => {
    const items =
      menuData.value?.menus.flatMap((group) => group.items ?? []) ?? [];

    return items.slice(0, COMMAND_PALETTE_NAVIGATION_LIMIT).map((item) => ({
      id: `routes:${item.path}`,
      sourceId: "routes",
      title: t(item.name, item.name),
      icon: item.icon
        ? { component: markRaw(item.icon) }
        : { component: markRaw(IconLink) },
      group: t("core.components.global_search.groups.console"),
      route: item.path,
    }));
  });

  const canReadRecentPosts = computed(() =>
    utils.permission.has(["system:posts:manage"])
  );

  const recentPostsQuery = useQuery<ListedPost[]>({
    queryKey: ["core", "command-palette", "recent-posts"],
    queryFn: async ({ signal }) => {
      const { data } = await consoleApiClient.content.post.listPosts(
        {
          page: 1,
          size: RECENT_POST_LIMIT,
          labelSelector: [`${postLabels.DELETED}=false`],
          sort: ["metadata.creationTimestamp,desc"],
        },
        { signal }
      );
      return data.items;
    },
    enabled: computed(
      () =>
        options.open.value && search.isInitial.value && canReadRecentPosts.value
    ),
    staleTime: RECENT_POST_STALE_TIME,
  });

  const recentPostItems = computed<GlobalSearchResult[]>(() =>
    (recentPostsQuery.data.value ?? []).map(({ post }) => ({
      id: `recent-posts:${post.metadata.name}`,
      sourceId: "posts",
      title: post.spec.title,
      context: post.spec.slug,
      icon: { component: markRaw(IconBookRead) },
      group: t("core.components.global_search.groups.post"),
      route: {
        name: "PostEditor",
        query: { name: post.metadata.name },
      },
    }))
  );

  const defaultSections = computed<CommandPaletteSection[]>(() =>
    createDefaultSections({
      history: history.items.value,
      navigation: navigationItems.value,
      recentPosts: recentPostItems.value,
      labels: {
        history: t("core.components.command_palette.groups.history"),
        navigation: t("core.components.command_palette.groups.navigation"),
        recentPosts: t("core.components.command_palette.groups.recent_posts"),
      },
      clearHistoryLabel: t(
        "core.components.command_palette.actions.clear_history"
      ),
      onClearHistory: history.clear,
    })
  );

  const resultSections = computed<CommandPaletteSection[]>(() =>
    groupSearchResults(search.results.value)
  );

  const sections = computed<CommandPaletteSection[]>(() =>
    search.isInitial.value ? defaultSections.value : resultSections.value
  );

  const flatItems = computed(() =>
    sections.value.flatMap((section) => section.items)
  );

  async function select(item: GlobalSearchResult) {
    history.add(item);

    // Keep the existing behavior for routes whose page reads the query
    // parameter only on mount.
    if (typeof item.route !== "string" && "query" in item.route) {
      if ("name" in item.route && route.name === item.route.name) {
        await router.push(item.route);
        router.go(0);
        return;
      }
    }

    await router.push(item.route);
  }

  return {
    ...search,
    sections,
    flatItems,
    select,
    isPreparingDefaults: computed(
      () =>
        search.isInitial.value &&
        (isMenuLoading.value || recentPostsQuery.isLoading.value)
    ),
    isRecentPostsLoading: recentPostsQuery.isLoading,
  };
}
