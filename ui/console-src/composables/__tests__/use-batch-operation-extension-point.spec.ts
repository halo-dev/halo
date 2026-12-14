/* eslint-disable vue/one-component-per-file -- Test-local components keep the composable test isolated. */
import type {
  BatchOperationContext,
  BatchOperationItem,
} from "@halo-dev/ui-shared";
import { QueryClient, VueQueryPlugin } from "@tanstack/vue-query";
import { flushPromises, mount } from "@vue/test-utils";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
import {
  computed,
  defineComponent,
  h,
  markRaw,
  ref,
  type MaybeRefOrGetter,
} from "vue";
import { useBatchOperationExtensionPoint } from "../use-batch-operation-extension-point";

type TestItem = {
  name: string;
  title?: string;
};

type BatchOperationProvider = (
  context: BatchOperationContext<TestItem>
) => BatchOperationItem<TestItem>[] | Promise<BatchOperationItem<TestItem>[]>;

const pluginState = vi.hoisted(() => ({
  pluginModules: [] as {
    extensionPoints?: Record<string, unknown>;
  }[],
  pluginModuleMap: {} as Record<string, unknown>,
}));

vi.mock("@/stores/plugin", () => ({
  usePluginModuleStore: () => pluginState,
}));

const OperationComponent = markRaw(
  defineComponent({
    template: "<button />",
  })
);

function operation(label: string, priority = 0): BatchOperationItem<TestItem> {
  return {
    priority,
    component: OperationComponent,
    label,
  };
}

const cleanups: (() => void)[] = [];

function mountExtensionPoint(options: {
  items: MaybeRefOrGetter<readonly TestItem[]>;
  selectionKey: MaybeRefOrGetter<readonly string[]>;
  refresh?: () => void | Promise<unknown>;
  clearSelection?: () => void;
}) {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  const refresh = options.refresh ?? vi.fn();
  const clearSelection = options.clearSelection ?? vi.fn();
  let result!: ReturnType<typeof useBatchOperationExtensionPoint<TestItem>>;

  const wrapper = mount(
    defineComponent({
      setup() {
        result = useBatchOperationExtensionPoint<TestItem>({
          extensionPoint: "post:list:batch-operation:create",
          items: options.items,
          selectionKey: options.selectionKey,
          refresh,
          clearSelection,
        });
        return () => h("div");
      },
    }),
    {
      global: {
        plugins: [[VueQueryPlugin, { queryClient: client }]],
      },
    }
  );

  cleanups.push(() => {
    wrapper.unmount();
    client.clear();
  });

  return {
    result,
    refresh,
    clearSelection,
  };
}

function setProviders(providers: BatchOperationProvider[]) {
  pluginState.pluginModules = providers.map((provider) => ({
    extensionPoints: {
      "post:list:batch-operation:create": provider,
    },
  }));
  pluginState.pluginModuleMap = Object.fromEntries(
    providers.map((_, index) => [`plugin-${index}`, {}])
  );
}

beforeEach(() => {
  pluginState.pluginModules = [];
  pluginState.pluginModuleMap = {};
});

afterEach(() => {
  cleanups.splice(0).forEach((cleanup) => cleanup());
  vi.restoreAllMocks();
});

describe("useBatchOperationExtensionPoint", () => {
  it("resolves async providers, sorts by priority and keeps components raw", async () => {
    const provider = vi.fn(async () => [
      operation("Third", 30),
      operation("First", 10),
      operation("Second", 20),
    ]);
    setProviders([provider]);

    const items = ref<TestItem[]>([{ name: "post-1" }]);
    const { result, refresh, clearSelection } = mountExtensionPoint({
      items,
      selectionKey: ref(["post-1"]),
    });
    await flushPromises();

    expect(result.data.value?.map((item) => item.label)).toEqual([
      "First",
      "Second",
      "Third",
    ]);
    expect(provider).toHaveBeenCalledOnce();
    expect(provider).toHaveBeenCalledWith(
      expect.objectContaining({
        items: items.value,
        refresh,
        clearSelection,
      })
    );
    expect(
      (result.data.value?.[0]?.component as { __v_skip?: boolean }).__v_skip
    ).toBe(true);
  });

  it("isolates provider errors and keeps operations from other plugins", async () => {
    const consoleError = vi
      .spyOn(console, "error")
      .mockImplementation(() => {});
    const failingProvider = vi.fn(() => {
      throw new Error("boom");
    });
    const workingProvider = vi.fn(() => [operation("Available")]);
    setProviders([failingProvider, workingProvider]);

    const { result } = mountExtensionPoint({
      items: ref([{ name: "post-1" }]),
      selectionKey: ref(["post-1"]),
    });
    await flushPromises();

    expect(failingProvider).toHaveBeenCalledOnce();
    expect(workingProvider).toHaveBeenCalledOnce();
    expect(result.data.value?.map((item) => item.label)).toEqual(["Available"]);
    expect(consoleError).toHaveBeenCalledOnce();
  });

  it("does not run providers until an item is selected", async () => {
    const provider = vi.fn(() => [operation("Export")]);
    setProviders([provider]);

    const items = ref<TestItem[]>([]);
    const selectionKey = ref<string[]>([]);
    const { result } = mountExtensionPoint({ items, selectionKey });
    await flushPromises();

    expect(provider).not.toHaveBeenCalled();
    expect(result.data.value).toBeUndefined();

    items.value = [{ name: "post-1" }];
    selectionKey.value = ["post-1"];
    await flushPromises();

    expect(provider).toHaveBeenCalledOnce();
    expect(result.data.value?.map((item) => item.label)).toEqual(["Export"]);
  });

  it("does not rerun providers when only selected entity content changes", async () => {
    const provider = vi.fn(() => [operation("Export")]);
    setProviders([provider]);

    const post = ref<TestItem>({ name: "post-1", title: "Original" });
    const items = computed(() => [post.value]);
    const selectionKey = computed(() => [post.value.name]);
    mountExtensionPoint({ items, selectionKey });
    await flushPromises();

    expect(provider).toHaveBeenCalledOnce();

    post.value = { name: "post-1", title: "Updated" };
    await flushPromises();

    expect(provider).toHaveBeenCalledOnce();

    post.value = { name: "post-2", title: "Another" };
    await flushPromises();

    expect(provider).toHaveBeenCalledTimes(2);
    expect(provider).toHaveBeenLastCalledWith(
      expect.objectContaining({
        items: [post.value],
      })
    );
  });
});
