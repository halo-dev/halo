import {
  coreApiClient,
  type Tokens,
  type UITheme,
  type UIThemeOverride,
} from "@halo-dev/api-client";
import { useQuery } from "@tanstack/vue-query";
import {
  getThemeDisplayName,
  getThemePluginName,
  isBuiltinTheme,
  mergeThemeTokenGroups,
} from "@/utils/ui-theme";

export const UI_THEME_QUERY_KEY = ["ui-themes"];

export interface UIThemeEntry {
  theme: UITheme;
  override?: UIThemeOverride;
  tokens: Tokens;
}

function themeRank(theme: UITheme) {
  if (theme.metadata.name === "default") {
    return 0;
  }
  if (isBuiltinTheme(theme)) {
    return 1;
  }
  if (getThemePluginName(theme)) {
    return 3;
  }
  return 2;
}

export function sortUIThemeEntries(entries: UIThemeEntry[]) {
  return [...entries].sort((first, second) => {
    const rank = themeRank(first.theme) - themeRank(second.theme);
    if (rank !== 0) {
      return rank;
    }
    return getThemeDisplayName(first.theme).localeCompare(
      getThemeDisplayName(second.theme)
    );
  });
}

export function useUIThemes() {
  return useQuery({
    queryKey: UI_THEME_QUERY_KEY,
    queryFn: async () => {
      const [{ data: themeList }, { data: overrideList }] = await Promise.all([
        coreApiClient.ui.theme.listUITheme({ page: 0, size: 1000 }),
        coreApiClient.ui.themeOverride.listUIThemeOverride({
          page: 0,
          size: 1000,
        }),
      ]);
      const overrides = new Map(
        (overrideList.items ?? []).map((override) => [
          override.metadata.name,
          override,
        ])
      );
      const entries = (themeList.items ?? []).map<UIThemeEntry>((theme) => {
        const override = overrides.get(theme.metadata.name);
        return {
          theme,
          override,
          tokens: mergeThemeTokenGroups(
            theme.spec?.tokens,
            override?.spec?.tokens
          ),
        };
      });
      return sortUIThemeEntries(entries);
    },
  });
}
