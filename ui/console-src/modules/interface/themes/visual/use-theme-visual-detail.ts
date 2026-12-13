import type { ThemeVisualDetail } from "@halo-dev/api-client";
import { consoleApiClient } from "@halo-dev/api-client";
import { utils } from "@halo-dev/ui-shared";
import { useQuery } from "@tanstack/vue-query";
import { computed, type Ref } from "vue";

export const THEME_VISUAL_DETAIL_QUERY_KEY = "theme-visual-detail";

export function useThemeVisualDetail(themeName: Ref<string | undefined>) {
  const query = useQuery<ThemeVisualDetail>({
    queryKey: [THEME_VISUAL_DETAIL_QUERY_KEY, themeName],
    queryFn: async () => {
      const { data } = await consoleApiClient.theme.visual.fetchThemeVisual({
        name: themeName.value as string,
      });
      return data;
    },
    enabled: computed(
      () => !!themeName.value && utils.permission.has(["system:themes:view"])
    ),
    retry: false,
  });

  const templates = computed(
    () =>
      query.data.value?.templates?.filter(
        (template) => template.storage?.type === "theme-visual"
      ) || []
  );

  const hasVisual = computed(() => templates.value.length > 0);

  return {
    ...query,
    templates,
    hasVisual,
  };
}
