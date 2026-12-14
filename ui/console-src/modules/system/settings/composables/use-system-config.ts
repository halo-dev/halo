import { consoleApiClient, coreApiClient } from "@halo-dev/api-client";
import { stores } from "@halo-dev/ui-shared";
import { useMutation, useQuery, useQueryClient } from "@tanstack/vue-query";
import { computed, toValue, type MaybeRefOrGetter } from "vue";
import { setLanguage } from "@/locales";
import { mergeConfig } from "../utils/schema";

export const SYSTEM_SETTING_QUERY_KEY = ["system-setting"];
export const SYSTEM_CONFIG_GROUP_QUERY_KEY = "core:system:configMap:group-data";

/** The `system` Setting that declares the groups and their form schemas. */
export function useSystemSetting() {
  return useQuery({
    queryKey: SYSTEM_SETTING_QUERY_KEY,
    queryFn: async () => {
      const { data } = await coreApiClient.setting.getSetting({
        name: "system",
      });
      return data;
    },
  });
}

async function fetchGroup(group: string) {
  const { data } =
    await consoleApiClient.configMap.system.getSystemConfigByGroup({ group });
  return (data ?? {}) as Record<string, unknown>;
}

const saveQueues = new Map<string, Promise<unknown>>();

/** Runs the saves of one group one after another. */
function enqueueSave<T>(group: string, task: () => Promise<T>): Promise<T> {
  const next = (saveQueues.get(group) ?? Promise.resolve())
    .catch(() => undefined)
    .then(task);
  saveQueues.set(group, next);
  const cleanup = () => {
    if (saveQueues.get(group) === next) {
      saveQueues.delete(group);
    }
  };
  next.then(cleanup, cleanup);
  return next;
}

/**
 * Reads and saves one group of the system config.
 *
 * Saving merges the edited values into the stored group before the full-group
 * PUT, then applies the side effects every system config change needs:
 * refreshing the global info and, for `basic`, the language cookie.
 *
 * The cached group is the merge base and is replaced by what was written,
 * without an immediate refetch: the GET endpoint reads a cache that the
 * backend refreshes asynchronously after an update, so reading back right
 * away can return the previous values. Saves of a group run one at a time so
 * quick consecutive changes build on each other.
 */
export function useSystemConfigGroup(group: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient();

  const query = useQuery({
    queryKey: computed(() => [SYSTEM_CONFIG_GROUP_QUERY_KEY, toValue(group)]),
    queryFn: () => fetchGroup(toValue(group)),
    enabled: computed(() => !!toValue(group)),
  });

  const mutation = useMutation({
    mutationFn: (patch: Record<string, unknown>) => {
      const name = toValue(group);
      const queryKey = [SYSTEM_CONFIG_GROUP_QUERY_KEY, name];
      return enqueueSave(name, async () => {
        const stored =
          queryClient.getQueryData<Record<string, unknown>>(queryKey) ??
          (await fetchGroup(name));
        const body = mergeConfig(stored, patch);
        await consoleApiClient.configMap.system.updateSystemConfigByGroup({
          group: name,
          body,
        });
        await queryClient.cancelQueries({ queryKey });
        queryClient.setQueryData(queryKey, body);
        return body;
      });
    },
    async onSuccess(body) {
      const name = toValue(group);

      await stores.globalInfo().fetchGlobalInfo();

      if (name === "basic" && typeof body.language === "string") {
        document.cookie = `language=${body.language}; path=/; SameSite=Lax; Secure`;
        await setLanguage(body.language);
      }
    },
  });

  return {
    ...query,
    save: mutation.mutateAsync,
    isSaving: mutation.isLoading,
  };
}
