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
import { defineComponent, h } from "vue";
import { useSystemConfigGroup } from "../composables/use-system-config";

const mocks = vi.hoisted(() => ({
  getSystemConfigByGroup: vi.fn(),
  updateSystemConfigByGroup: vi.fn(),
  fetchGlobalInfo: vi.fn(),
  setLanguage: vi.fn(),
}));

vi.mock("@halo-dev/api-client", () => ({
  consoleApiClient: {
    configMap: {
      system: {
        getSystemConfigByGroup: mocks.getSystemConfigByGroup,
        updateSystemConfigByGroup: mocks.updateSystemConfigByGroup,
      },
    },
  },
  coreApiClient: {},
}));

vi.mock("@halo-dev/ui-shared", () => ({
  stores: { globalInfo: () => ({ fetchGlobalInfo: mocks.fetchGlobalInfo }) },
}));

vi.mock("@/locales", () => ({ setLanguage: mocks.setLanguage }));

let wrapper: ReturnType<typeof mount> | undefined;

function mountGroup(group: string) {
  let api!: ReturnType<typeof useSystemConfigGroup>;
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false, networkMode: "always" } },
    // Failed saves are expected in some cases.
    logger: { log: console.log, warn: console.warn, error: () => undefined },
  });
  wrapper = mount(
    defineComponent({
      setup() {
        api = useSystemConfigGroup(group);
        return () => h("div");
      },
    }),
    { global: { plugins: [[VueQueryPlugin, { queryClient }]] } }
  );
  return { api, queryClient };
}

describe("useSystemConfigGroup", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    document.cookie = "language=; path=/; max-age=0";
  });

  afterEach(() => {
    wrapper?.unmount();
    wrapper = undefined;
  });

  it("merges the edit into the stored group before saving", async () => {
    mocks.getSystemConfigByGroup.mockResolvedValue({
      data: { title: "Old", externalUrl: "https://example.com" },
    });
    mocks.updateSystemConfigByGroup.mockResolvedValue({});

    const { api, queryClient } = mountGroup("basic");
    await flushPromises();

    await api.save({ title: "New", language: "en" });

    expect(mocks.updateSystemConfigByGroup).toHaveBeenCalledWith({
      group: "basic",
      body: {
        title: "New",
        language: "en",
        externalUrl: "https://example.com",
      },
    });
    expect(
      queryClient.getQueryData(["core:system:configMap:group-data", "basic"])
    ).toEqual({
      title: "New",
      language: "en",
      externalUrl: "https://example.com",
    });
    expect(mocks.fetchGlobalInfo).toHaveBeenCalledOnce();
    expect(mocks.setLanguage).toHaveBeenCalledWith("en");
  });

  it("does not read back the group the backend may not have refreshed", async () => {
    // The GET endpoint keeps returning the previous values after an update.
    mocks.getSystemConfigByGroup.mockResolvedValue({ data: { enable: true } });
    mocks.updateSystemConfigByGroup.mockResolvedValue({});

    const { api, queryClient } = mountGroup("comment");
    await flushPromises();

    await api.save({ enable: false });
    await flushPromises();

    expect(mocks.getSystemConfigByGroup).toHaveBeenCalledOnce();
    expect(
      queryClient.getQueryData(["core:system:configMap:group-data", "comment"])
    ).toEqual({ enable: false });
  });

  it("builds consecutive saves of a group on each other", async () => {
    mocks.getSystemConfigByGroup.mockResolvedValue({
      data: { enable: true, requireReviewForNew: false },
    });
    mocks.updateSystemConfigByGroup
      .mockRejectedValueOnce(new Error("failed"))
      .mockResolvedValue({});

    const { api, queryClient } = mountGroup("comment");
    await flushPromises();

    const results = await Promise.allSettled([
      api.save({ systemUserOnly: true }),
      api.save({ enable: false }),
      api.save({ requireReviewForNew: true }),
    ]);

    expect(results.map((result) => result.status)).toEqual([
      "rejected",
      "fulfilled",
      "fulfilled",
    ]);
    expect(mocks.updateSystemConfigByGroup).toHaveBeenLastCalledWith({
      group: "comment",
      body: { enable: false, requireReviewForNew: true },
    });
    expect(
      queryClient.getQueryData(["core:system:configMap:group-data", "comment"])
    ).toEqual({ enable: false, requireReviewForNew: true });
  });

  it("only switches the language when saving the basic group", async () => {
    mocks.getSystemConfigByGroup.mockResolvedValue({ data: { enable: true } });
    mocks.updateSystemConfigByGroup.mockResolvedValue({});

    const { api } = mountGroup("comment");
    await flushPromises();

    await api.save({ enable: false, language: "en" });

    expect(mocks.fetchGlobalInfo).toHaveBeenCalledOnce();
    expect(mocks.setLanguage).not.toHaveBeenCalled();
  });

  it("rejects without side effects when the update fails", async () => {
    mocks.getSystemConfigByGroup.mockResolvedValue({ data: {} });
    mocks.updateSystemConfigByGroup.mockRejectedValue(new Error("failed"));

    const { api } = mountGroup("basic");
    await flushPromises();

    await expect(api.save({ language: "en" })).rejects.toThrow("failed");
    expect(mocks.fetchGlobalInfo).not.toHaveBeenCalled();
    expect(mocks.setLanguage).not.toHaveBeenCalled();
  });
});
