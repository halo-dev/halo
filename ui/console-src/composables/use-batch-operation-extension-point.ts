import type {
  BatchOperationContext,
  BatchOperationItem,
} from "@halo-dev/ui-shared";
import { useQuery } from "@tanstack/vue-query";
import {
  computed,
  getCurrentInstance,
  markRaw,
  toValue,
  type MaybeRefOrGetter,
} from "vue";
import { usePluginModuleStore } from "@/stores/plugin";

export type BatchOperationExtensionPointName =
  | "post:list:batch-operation:create"
  | "single-page:list:batch-operation:create"
  | "comment:list:batch-operation:create"
  | "attachment:list:batch-operation:create"
  | "user:list:batch-operation:create"
  | "plugin:list:batch-operation:create"
  | "theme:list:batch-operation:create"
  | "tag:list:batch-operation:create";

interface UseBatchOperationExtensionPointOptions<T> {
  extensionPoint: BatchOperationExtensionPointName;
  items: MaybeRefOrGetter<readonly T[]>;
  selectionKey: MaybeRefOrGetter<readonly string[]>;
  refresh: () => void | Promise<unknown>;
  clearSelection: () => void;
}

let fallbackInstanceId = 0;

function markRawComponents<T>(items: BatchOperationItem<T>[]) {
  for (const item of items) {
    markRaw(item.component);
  }
}

export function useBatchOperationExtensionPoint<T>(
  options: UseBatchOperationExtensionPointOptions<T>
) {
  const { pluginModules, pluginModuleMap } = usePluginModuleStore();
  const instanceId =
    getCurrentInstance()?.uid ?? `batch-operation-${++fallbackInstanceId}`;
  const pluginModuleNames = computed(() => Object.keys(pluginModuleMap).sort());

  const context = computed<BatchOperationContext<T>>(() => ({
    items: toValue(options.items),
    refresh: options.refresh,
    clearSelection: options.clearSelection,
  }));

  const query = useQuery({
    // Deep structural sharing would clone component definitions and lose markRaw.
    structuralSharing: false,
    queryKey: computed(() => [
      "core:extension-points:batch-operations",
      options.extensionPoint,
      instanceId,
      [...toValue(options.selectionKey)].sort(),
      ...pluginModuleNames.value,
    ]),
    queryFn: async () => {
      const operations: BatchOperationItem<T>[] = [];

      for (const pluginModule of pluginModules) {
        const extensionPoint = pluginModule.extensionPoints?.[
          options.extensionPoint
        ] as
          | ((
              context: BatchOperationContext<T>
            ) => BatchOperationItem<T>[] | Promise<BatchOperationItem<T>[]>)
          | undefined;

        if (typeof extensionPoint !== "function") {
          continue;
        }

        try {
          const items = await extensionPoint(context.value);

          if (!Array.isArray(items)) {
            continue;
          }

          markRawComponents(items);
          operations.push(...items);
        } catch (error) {
          console.error(
            `Error processing batch operation extension point ${options.extensionPoint}:`,
            error
          );
        }
      }

      return operations.sort((a, b) => a.priority - b.priority);
    },
    enabled: computed(() => context.value.items.length > 0),
  });

  return {
    ...query,
    context,
  };
}
