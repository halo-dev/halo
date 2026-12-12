import { stores } from "@halo-dev/ui-shared";
import { createPinia, setActivePinia } from "pinia";
import { beforeEach, describe, expect, it, vi } from "vite-plus/test";
import type { Ref } from "vue";
import { useAppTitle } from "../use-title";

const mocks = vi.hoisted(() => ({
  t: vi.fn((key: string) => (key === "core.post.title" ? "Posts" : key)),
  route: { meta: {} as { title?: string } },
  title: undefined as Ref<string> | undefined,
}));

vi.mock("vue-i18n", () => ({
  useI18n: () => ({ t: mocks.t }),
}));

vi.mock("vue-router", () => ({
  useRoute: () => mocks.route,
}));

vi.mock("@vueuse/core", () => ({
  useTitle: (value: Ref<string>) => {
    mocks.title = value;
  },
}));

describe("useAppTitle", () => {
  beforeEach(() => {
    setActivePinia(createPinia());
    stores.globalInfo().globalInfo = { siteTitle: "Halo" } as never;
    mocks.route.meta = {};
    mocks.title = undefined;
    mocks.t.mockClear();
  });

  it("does not translate an empty title", () => {
    useAppTitle();

    expect(mocks.title?.value).toBe("Halo");
    expect(mocks.t).not.toHaveBeenCalled();
  });

  it("translates the route title", () => {
    mocks.route.meta = { title: "core.post.title" };

    useAppTitle();

    expect(mocks.title?.value).toBe("Posts - Halo");
    expect(mocks.t).toHaveBeenCalledWith("core.post.title");
  });
});
