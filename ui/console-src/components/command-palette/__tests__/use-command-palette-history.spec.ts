import { mount } from "@vue/test-utils";
import { afterEach, beforeEach, describe, expect, it } from "vite-plus/test";
import { defineComponent, h, nextTick } from "vue";
import type { GlobalSearchResult } from "../types";
import { useCommandPaletteHistory } from "../use-command-palette-history";

function createResult(
  id: string,
  options: Partial<GlobalSearchResult> = {}
): GlobalSearchResult {
  return {
    id,
    sourceId: "posts",
    title: id,
    icon: { src: "icon.png" },
    group: "Post",
    route: { name: "PostEditor", query: { name: id } },
    ...options,
  };
}

function mountHistory(storageKey: string) {
  let api!: ReturnType<typeof useCommandPaletteHistory>;
  const wrapper = mount(
    defineComponent({
      setup() {
        api = useCommandPaletteHistory({ storageKey });
        return () => h("div");
      },
    })
  );
  return { api, wrapper };
}

describe("useCommandPaletteHistory", () => {
  const wrappers: Array<{ unmount: () => void }> = [];

  beforeEach(() => {
    localStorage.clear();
  });

  afterEach(() => {
    wrappers.splice(0).forEach((wrapper) => wrapper.unmount());
  });

  it("deduplicates entries and keeps the newest first", async () => {
    const { api, wrapper } = mountHistory("history-test");
    wrappers.push(wrapper);

    api.add(createResult("post-1"));
    api.add(createResult("post-2"));
    api.add(createResult("post-1", { title: "Updated title" }));
    await nextTick();

    expect(api.items.value.map((item) => item.id)).toEqual([
      "post-1",
      "post-2",
    ]);
    expect(api.items.value[0].title).toBe("Updated title");
  });

  it("caps the stored history at eight entries", async () => {
    const { api, wrapper } = mountHistory("history-cap");
    wrappers.push(wrapper);

    for (let index = 0; index < 10; index++) {
      api.add(createResult(`post-${index}`));
    }
    await nextTick();

    expect(api.items.value).toHaveLength(8);
    expect(api.items.value[0].id).toBe("post-9");
  });

  it("clears all entries", async () => {
    const { api, wrapper } = mountHistory("history-clear");
    wrappers.push(wrapper);

    api.add(createResult("post-1"));
    api.clear();
    await nextTick();

    expect(api.items.value).toEqual([]);
  });

  it("isolates history by storage key", async () => {
    const first = mountHistory("user-a");
    wrappers.push(first.wrapper);
    first.api.add(createResult("post-a"));
    await nextTick();

    const second = mountHistory("user-b");
    wrappers.push(second.wrapper);

    expect(first.api.items.value.map((item) => item.id)).toEqual(["post-a"]);
    expect(second.api.items.value).toEqual([]);
  });

  it("ignores malformed stored data", () => {
    localStorage.setItem("broken-history", "{not-json");
    const { api, wrapper } = mountHistory("broken-history");
    wrappers.push(wrapper);

    expect(api.items.value).toEqual([]);
  });

  it("drops legacy route history entries that only store a route name", () => {
    localStorage.setItem(
      "legacy-route-history",
      JSON.stringify([
        {
          id: "routes:PluginsRoot",
          sourceId: "routes",
          title: "Plugins",
          group: "Console",
          route: { name: "PluginsRoot" },
          visitedAt: 1,
        },
        {
          id: "routes:/plugins",
          sourceId: "routes",
          title: "Plugins",
          group: "Console",
          route: "/plugins",
          visitedAt: 2,
        },
      ])
    );
    const { api, wrapper } = mountHistory("legacy-route-history");
    wrappers.push(wrapper);

    expect(api.items.value.map((item) => item.id)).toEqual(["routes:/plugins"]);
  });

  it("restores remote image icons and falls back to a source icon", async () => {
    const { api, wrapper } = mountHistory("history-icons");
    wrappers.push(wrapper);

    api.add(createResult("post-image", { icon: { src: "logo.png" } }));
    api.add(
      createResult("post-component", {
        icon: { component: { render: () => null } },
      })
    );
    await nextTick();

    expect("component" in api.items.value[0].icon).toBe(true);
    expect(api.items.value[1].icon).toEqual({ src: "logo.png" });
  });
});
