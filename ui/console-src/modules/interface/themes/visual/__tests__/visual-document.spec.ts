import type {
  Block,
  Section,
  SectionInstance,
  Template,
} from "@halo-dev/api-client";
import { describe, expect, it } from "vite-plus/test";
import {
  allowedSectionDefinitions,
  canAddBlock,
  canAddSection,
  effectiveSectionSettings,
  moveItem,
  newBlock,
  newSection,
  newSectionsFromPreset,
  normalizeDocument,
  sectionFieldDefaults,
} from "../visual-document";

const heroFields = [
  {
    $formkit: "text",
    name: "title",
    value: "Default title",
  },
  {
    $formkit: "text",
    name: "eyebrow",
    value: "Default eyebrow",
    variants: ["split"],
  },
];

const hero: Section = {
  type: "hero",
  label: "Hero",
  defaultVariant: "split",
  variants: [
    { value: "split", label: "Split" },
    { value: "centered", label: "Centered" },
  ],
  fields: heroFields,
};

const slide: Block = {
  type: "slide",
  label: "Slide",
  limit: 2,
  fields: [
    {
      $formkit: "text",
      name: "title",
      value: "Slide title",
    },
  ],
  defaultItems: [{ title: "First slide" }, { title: "Second slide" }],
};

const template: Template = {
  name: "index",
  label: "Home",
  route: "/",
  storage: {
    type: "theme-visual",
    key: "index",
  },
  sections: ["hero"],
};

describe("visual document helpers", () => {
  it("normalizes a document while preserving unknown data", () => {
    const document = normalizeDocument(
      {
        schemaVersion: 1,
        template: "ignored",
        future: { keep: true },
        sections: [
          {
            id: "section-1",
            type: "hero",
            variant: "split",
            hidden: true,
            futureSection: "keep",
            settings: {
              title: "Stored title",
              futureSetting: "keep",
            },
            blocks: [
              {
                id: "block-1",
                type: "slide",
                settings: { title: "Stored slide" },
                futureBlock: "keep",
              },
            ],
          },
        ],
      },
      "index"
    );

    expect(document.template).toBe("index");
    expect(document.future).toEqual({ keep: true });
    expect(document.sections[0].futureSection).toBe("keep");
    expect(document.sections[0].settings.futureSetting).toBe("keep");
    expect(document.sections[0].blocks[0].futureBlock).toBe("keep");
  });

  it("applies only defaults for the active variant", () => {
    const defaults = sectionFieldDefaults(heroFields as never, "centered");
    expect(defaults).toEqual({ title: "Default title" });
    expect(
      effectiveSectionSettings(
        heroFields as never,
        { title: "Stored title" },
        "split"
      )
    ).toEqual({
      title: "Stored title",
      eyebrow: "Default eyebrow",
    });
  });

  it("creates sections and blocks with merged defaults and stable IDs", () => {
    const section = newSection(hero, undefined, { eyebrow: "Custom" }, [
      newBlock(slide, 1),
    ]);
    expect(section.variant).toBe("split");
    expect(section.settings).toEqual({
      title: "Default title",
      eyebrow: "Custom",
    });
    expect(section.blocks[0].id).toBeTruthy();
    expect(section.blocks[0].settings).toEqual({ title: "Second slide" });
  });

  it("preserves unknown sections and blocks when applying presets", () => {
    const instances: SectionInstance[] = [
      {
        type: "unknown-section",
        settings: { future: true },
        blocks: [{ type: "unknown-block", settings: { keep: true } }],
      },
    ];
    const sections = newSectionsFromPreset(instances, [hero]);
    expect(sections[0].type).toBe("unknown-section");
    expect(sections[0].settings).toEqual({ future: true });
    expect(sections[0].blocks[0].type).toBe("unknown-block");
    expect(sections[0].blocks[0].settings).toEqual({ keep: true });
  });

  it("counts preset blocks by type when applying default items", () => {
    const sections = newSectionsFromPreset(
      [
        {
          type: "hero",
          blocks: [
            { type: "slide", settings: {} },
            { type: "slide", settings: {} },
          ],
        },
      ],
      [{ ...hero, blocks: [slide] }]
    );
    expect(sections[0].blocks.map((block) => block.settings.title)).toEqual([
      "First slide",
      "Second slide",
    ]);
  });

  it("respects template section allow lists and manifest limits", () => {
    const limited = { ...hero, limit: 1 };
    expect(
      allowedSectionDefinitions(template, [
        limited,
        { type: "posts", label: "Posts" },
      ])
    ).toEqual([limited]);
    const document = normalizeDocument(
      {
        sections: [{ id: "one", type: "hero", settings: {}, blocks: [] }],
      },
      "index"
    );
    expect(canAddSection(document, limited)).toBe(false);
    const section = document.sections[0];
    section.blocks = [
      { id: "a", type: "slide", settings: {} },
      { id: "b", type: "slide", settings: {} },
    ];
    expect(canAddBlock(section, slide)).toBe(false);
  });

  it("moves only valid list indexes", () => {
    const items = ["a", "b", "c"];
    expect(moveItem(items, 2, -1)).toBe(true);
    expect(items).toEqual(["a", "c", "b"]);
    expect(moveItem(items, 0, -1)).toBe(false);
    expect(moveItem(items, 2, 1)).toBe(false);
  });
});
