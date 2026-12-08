import type { CommentContentProvider } from "@halo-dev/ui-shared";
import { useQuery } from "@tanstack/vue-query";
import { inject, markRaw, type InjectionKey, type Ref } from "vue";
import { usePluginModuleStore } from "@/stores/plugin";
import DefaultCommentContent from "../components/DefaultCommentContent.vue";

export const commentContentProviderKey: InjectionKey<
  Ref<CommentContentProvider | undefined>
> = Symbol("commentContentProvider");

export function useContentProviderExtensionPoint() {
  const injectedProvider = inject(commentContentProviderKey, undefined);
  if (injectedProvider) {
    return { data: injectedProvider };
  }

  const defaultProvider: CommentContentProvider = {
    component: markRaw(DefaultCommentContent),
  };

  const { pluginModules } = usePluginModuleStore();

  return useQuery({
    // Deep structural sharing would clone component definitions and lose markRaw.
    structuralSharing: false,
    queryKey: ["core:comment:list-item:content:provider"],
    queryFn: async () => {
      const result: CommentContentProvider[] = [];
      for (const pluginModule of pluginModules) {
        const callbackFunction =
          pluginModule?.extensionPoints?.["comment:list-item:content:replace"];

        if (typeof callbackFunction !== "function") {
          continue;
        }

        const item = await callbackFunction();

        markRaw(item.component);
        result.push(item);
      }

      if (result.length) {
        return result[0];
      }

      return defaultProvider;
    },
  });
}
