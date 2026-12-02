import { describe, expect, it, vi } from "vite-plus/test";
import {
  createDefaultSections,
  groupSearchResults,
} from "../command-palette-sections";
import type { GlobalSearchResult } from "../types";

function createResult(
  sourceId: string,
  id: string,
  title = id
): GlobalSearchResult {
  return {
    id: `${sourceId}:${id}`,
    sourceId,
    title,
    icon: { src: "icon.png" },
    group: sourceId,
    route: { name: "Route" },
  };
}

describe("groupSearchResults", () => {
  it("groups results by source and keeps the provider order stable", () => {
    const sections = groupSearchResults([
      createResult("tags", "1"),
      createResult("posts", "1"),
      createResult("routes", "1"),
      createResult("posts", "2"),
      createResult("routes", "2"),
    ]);

    expect(sections.map((section) => section.id)).toEqual([
      "results:routes",
      "results:posts",
      "results:tags",
    ]);
    expect(sections[0].items.map((item) => item.id)).toEqual([
      "routes:1",
      "routes:2",
    ]);
    expect(sections[1].items.map((item) => item.id)).toEqual([
      "posts:1",
      "posts:2",
    ]);
  });

  it("uses the localized group label of the first item", () => {
    const sections = groupSearchResults([
      {
        ...createResult("posts", "1"),
        group: "文章",
      },
    ]);

    expect(sections[0].label).toBe("文章");
  });

  it("returns no sections for an empty result list", () => {
    expect(groupSearchResults([])).toEqual([]);
  });
});

describe("createDefaultSections", () => {
  it("omits empty sections", () => {
    const sections = createDefaultSections({
      history: [],
      navigation: [],
      recentPosts: [],
      labels: {
        history: "history",
        navigation: "navigation",
        recentPosts: "recent posts",
      },
      clearHistoryLabel: "clear",
      onClearHistory: vi.fn(),
    });

    expect(sections).toEqual([]);
  });

  it("caps recent history and attaches a clear action", () => {
    const onClearHistory = vi.fn();
    const sections = createDefaultSections({
      history: Array.from({ length: 8 }, (_, index) =>
        createResult("posts", String(index))
      ),
      navigation: [createResult("routes", "dashboard")],
      recentPosts: [createResult("posts", "recent")],
      labels: {
        history: "history",
        navigation: "navigation",
        recentPosts: "recent posts",
      },
      clearHistoryLabel: "clear",
      onClearHistory,
    });

    expect(sections.map((section) => section.id)).toEqual([
      "history",
      "navigation",
      "recent-posts",
    ]);
    expect(sections[0].items).toHaveLength(5);
    sections[0].action?.onSelect();
    expect(onClearHistory).toHaveBeenCalledTimes(1);
  });
});
