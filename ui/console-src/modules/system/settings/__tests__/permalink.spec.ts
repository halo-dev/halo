import { describe, expect, it } from "vite-plus/test";
import {
  renderPermalinkExample,
  splitPermalinkPattern,
  transformRouteRulesSchema,
} from "../sections/permalink";

const date = new Date(2026, 0, 5);

describe("splitPermalinkPattern", () => {
  it("separates the placeholders from the plain text", () => {
    expect(splitPermalinkPattern("/archives/{slug}")).toEqual([
      { text: "/archives/", token: false },
      { text: "{slug}", token: true },
    ]);
  });

  it("keeps placeholders that carry a regular expression", () => {
    expect(splitPermalinkPattern("/{year:\\d{4}}/{slug}")).toEqual([
      { text: "/", token: false },
      { text: "{year:\\d{4}}", token: true },
      { text: "/", token: false },
      { text: "{slug}", token: true },
    ]);
  });

  it("returns a single segment for a pattern without placeholders", () => {
    expect(splitPermalinkPattern("/archives/hello-halo")).toEqual([
      { text: "/archives/hello-halo", token: false },
    ]);
  });
});

describe("renderPermalinkExample", () => {
  it("fills the known tokens", () => {
    expect(renderPermalinkExample("/archives/{slug}", date)).toBe(
      "/archives/hello-halo"
    );
    expect(renderPermalinkExample("/{year}/{month}/{day}/{slug}", date)).toBe(
      "/2026/01/05/hello-halo"
    );
    expect(
      renderPermalinkExample("/archives/{categorySlug}/{slug}", date)
    ).toBe("/archives/default/hello-halo");
  });

  it("supports tokens with regular expressions", () => {
    expect(
      renderPermalinkExample("/{year:\\d{4}}/{month:\\d{2}}/{slug}", date)
    ).toBe("/2026/01/hello-halo");
  });

  it("keeps unknown tokens", () => {
    expect(renderPermalinkExample("/p/{unknown}", date)).toBe("/p/{unknown}");
  });
});

describe("transformRouteRulesSchema", () => {
  it("turns the post select into radio options with examples", () => {
    const [post, other] = transformRouteRulesSchema([
      {
        $formkit: "select",
        name: "post",
        options: [{ label: "/archives/{slug}", value: "/archives/{slug}" }],
      },
      { $formkit: "text", name: "tags" },
    ]);

    expect(post.$formkit).toBe("radio");
    expect(post.options).toEqual([
      {
        label: "/archives/{slug}",
        value: "/archives/{slug}",
        help: "/archives/hello-halo",
      },
    ]);
    expect(other).toEqual({ $formkit: "text", name: "tags" });
  });

  it("leaves a changed post input untouched", () => {
    const node = { $formkit: "text", name: "post" };
    expect(transformRouteRulesSchema([node])).toEqual([node]);
  });
});
