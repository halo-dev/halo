import type { SettingForm } from "@halo-dev/api-client";
import { describe, expect, it } from "vite-plus/test";
import { defineComponent, h } from "vue";
import { resolveSettingSections } from "../composables/use-setting-sections";
import { searchSettingSection } from "../composables/use-settings-search";
import {
  settingSectionCategories,
  settingSectionDefinitions,
} from "../sections";
import type {
  SettingSectionCategory,
  SettingSectionDefinition,
} from "../sections/types";

const Icon = defineComponent(() => () => h("i"));
const Standalone = defineComponent(() => () => h("div"));

const categories: SettingSectionCategory[] = [
  { id: "site", label: "categories.site", priority: 10 },
  { id: "user", label: "categories.user", priority: 30 },
  { id: "other", label: "categories.other", priority: 1000 },
];

function form(group: string, formSchema: unknown[] = []): SettingForm {
  return { group, label: `${group} label`, formSchema };
}

function resolve(
  forms: SettingForm[],
  definitions: SettingSectionDefinition[],
  permissions: string[] = []
) {
  return resolveSettingSections({
    forms,
    definitions,
    categories,
    translate: (key) => `t(${key})`,
    hasPermission: (required) =>
      required.every((item) => permissions.includes(item)),
  });
}

describe("resolveSettingSections", () => {
  const definitions: SettingSectionDefinition[] = [
    {
      id: "basic",
      title: "basic.title",
      icon: Icon,
      category: "site",
      priority: 10,
      keywords: ["basic.keywords"],
    },
    { id: "seo", icon: Icon, category: "site", priority: 5 },
    {
      id: "notification",
      title: "notification.title",
      icon: Icon,
      category: "user",
      priority: 10,
      permissions: ["notifier"],
      component: Standalone,
    },
    { id: "absent", icon: Icon, category: "site", priority: 1 },
  ];

  it("orders by category and priority, with unknown groups last", () => {
    const sections = resolve(
      [form("pro"), form("basic"), form("seo"), form("pro2")],
      definitions,
      ["notifier"]
    );

    expect(sections.map((section) => section.id)).toEqual([
      "seo",
      "basic",
      "notification",
      "pro",
      "pro2",
    ]);
  });

  it("gives a group without a definition a generic section", () => {
    const [section] = resolve(
      [form("pro", [{ $formkit: "text", name: "key", label: "Key" }])],
      []
    );

    expect(section.title).toBe("pro label");
    expect(section.category.id).toBe("other");
    expect(section.definition).toBeUndefined();
    expect(section.fields.map((field) => field.name)).toEqual(["key"]);
  });

  it("translates titles and keywords of defined groups", () => {
    const [section] = resolve([form("basic")], definitions);

    expect(section.title).toBe("t(basic.title)");
    expect(section.searchTerms).toEqual(["basic label", "t(basic.keywords)"]);
  });

  it("hides sections the user lacks permissions for", () => {
    expect(
      resolve([form("basic")], definitions).map((section) => section.id)
    ).toEqual(["basic"]);
  });

  it("skips definitions without a backend group or component", () => {
    expect(
      resolve([], definitions, ["notifier"]).map((section) => section.id)
    ).toEqual(["notification"]);
  });
});

describe("settingSectionDefinitions", () => {
  it("only references known categories, once per id", () => {
    const categoryIds = settingSectionCategories.map((item) => item.id);
    const ids = settingSectionDefinitions.map((item) => item.id);

    expect(new Set(ids).size).toBe(ids.length);
    for (const definition of settingSectionDefinitions) {
      expect(categoryIds).toContain(definition.category);
    }
  });
});

describe("searchSettingSection", () => {
  const [section] = resolve(
    [
      form("attachment", [
        {
          $formkit: "group",
          name: "console",
          label: "Console",
          help: "Default policy for the console",
          children: [
            {
              $formkit: "attachmentPolicySelect",
              name: "policyName",
              label: "Storage policy",
            },
          ],
        },
        {
          $formkit: "text",
          name: "other",
          label: "Other",
          help: "Policy help",
        },
      ]),
    ],
    [
      {
        id: "attachment",
        title: "Attachments",
        icon: Icon,
        category: "site",
        priority: 1,
        keywords: ["upload"],
      },
    ]
  );

  it("matches everything for an empty keyword", () => {
    expect(searchSettingSection(section, "  ")).toEqual([]);
  });

  it("reports matching fields with their group path", () => {
    expect(searchSettingSection(section, "POLICY")).toEqual([
      "Console / Storage policy",
      "Other",
    ]);
  });

  it("reports a group only when none of its fields match", () => {
    expect(searchSettingSection(section, "console")).toEqual(["Console"]);
  });

  it("matches field names as well as labels", () => {
    expect(searchSettingSection(section, "policyname")).toEqual([
      "Console / Storage policy",
    ]);
  });

  it("matches the title and keywords without field hits", () => {
    expect(searchSettingSection(section, "t(attachments)")).toEqual([]);
    expect(searchSettingSection(section, "upload")).toEqual([]);
  });

  it("does not match unrelated keywords", () => {
    expect(searchSettingSection(section, "smtp")).toBeUndefined();
  });
});
