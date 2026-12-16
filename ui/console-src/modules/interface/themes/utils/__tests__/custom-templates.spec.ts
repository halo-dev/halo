import { describe, expect, it } from "vite-plus/test";
import {
  getThemeCustomTemplateCount,
  getThemeCustomTemplateGroups,
} from "../custom-templates";

describe("custom-templates", () => {
  it("returns an empty list when customTemplates is absent or empty", () => {
    expect(getThemeCustomTemplateGroups(undefined)).toEqual([]);
    expect(
      getThemeCustomTemplateGroups({ post: [], category: [], page: [] })
    ).toEqual([]);
    expect(getThemeCustomTemplateCount([])).toBe(0);
  });

  it("groups templates in post, category, page order and omits empty types", () => {
    const groups = getThemeCustomTemplateGroups({
      page: [{ name: "About", file: "page_about.html" }],
      category: [],
      post: [
        {
          name: "Wide Post",
          file: "post_wide.html",
          description: "Full width layout",
        },
        { name: "Gallery", file: "post_gallery.html" },
      ],
    });

    expect(groups.map((group) => group.type)).toEqual(["post", "page"]);
    expect(groups[0].labelKey).toBe(
      "core.theme.detail.custom_templates.types.post"
    );
    expect(groups[0].summaryKey).toBe(
      "core.theme.detail.custom_templates.summary.post"
    );
    expect(groups[0].templates).toHaveLength(2);
    expect(groups[1].templates).toHaveLength(1);
    expect(getThemeCustomTemplateCount(groups)).toBe(3);
  });

  it("filters out entries without name or file", () => {
    const groups = getThemeCustomTemplateGroups({
      category: [
        { name: "", file: "" },
        { name: "Grid", file: "category_grid.html" },
      ],
    });

    expect(groups).toHaveLength(1);
    expect(groups[0].templates).toEqual([
      { name: "Grid", file: "category_grid.html" },
    ]);
  });
});
