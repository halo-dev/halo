import { describe, expect, it } from "vite-plus/test";
import {
  countLines,
  getSchemaFields,
  getSummaryItems,
  mergeConfig,
} from "../utils/schema";

describe("mergeConfig", () => {
  it("keeps stored keys the form does not render", () => {
    expect(
      mergeConfig(
        { title: "Old", externalUrl: "https://example.com" },
        { title: "New" }
      )
    ).toEqual({ title: "New", externalUrl: "https://example.com" });
  });

  it("merges nested groups and replaces arrays", () => {
    expect(
      mergeConfig(
        {
          console: { policyName: "default", groupName: "a", extra: 1 },
          pages: ["a", "b"],
        },
        { console: { groupName: "b" }, pages: ["c"] }
      )
    ).toEqual({
      console: { policyName: "default", groupName: "b", extra: 1 },
      pages: ["c"],
    });
  });

  it("lets an explicit undefined clear a stored value", () => {
    expect(mergeConfig({ groupName: "a" }, { groupName: undefined })).toEqual({
      groupName: undefined,
    });
  });

  it("does not mutate its inputs", () => {
    const base = { console: { policyName: "default" } };
    mergeConfig(base, { console: { policyName: "s3" } });
    expect(base).toEqual({ console: { policyName: "default" } });
  });
});

describe("getSchemaFields", () => {
  const schema = [
    { $formkit: "text", name: "title", label: "Title", help: "Site title" },
    {
      $el: "div",
      children: [{ $formkit: "checkbox", name: "enable", label: "Enable" }],
    },
    {
      $formkit: "group",
      name: "console",
      label: "Console",
      children: [
        { $formkit: "attachmentPolicySelect", name: "policyName", label: "P" },
      ],
    },
    {
      $formkit: "textarea",
      name: "protectedUsernames",
      if: "$get(allowRegistration).value === true",
    },
    { $formkit: "text" },
    "not a node",
  ];

  it("flattens layout wrappers and keeps group children", () => {
    const fields = getSchemaFields(schema);
    expect(fields.map((field) => field.name)).toEqual([
      "title",
      "enable",
      "console",
      "protectedUsernames",
    ]);
    expect(fields[2].children.map((field) => field.name)).toEqual([
      "policyName",
    ]);
    expect(fields[3].conditional).toBe(true);
  });

  it("returns nothing for a missing schema", () => {
    expect(getSchemaFields(undefined)).toEqual([]);
  });
});

describe("getSummaryItems", () => {
  const fields = getSchemaFields([
    { $formkit: "checkbox", name: "allowRegistration", value: false },
    { $formkit: "text", name: "defaultRole", if: "$get(x)" },
    { $formkit: "text", name: "title" },
  ]);

  it("uses schema defaults and hides empty conditional fields", () => {
    expect(
      getSummaryItems(fields, {}).map(({ field, value }) => [field.name, value])
    ).toEqual([
      ["allowRegistration", false],
      ["title", undefined],
    ]);
  });

  it("shows conditional fields holding a value and honors exclude", () => {
    expect(
      getSummaryItems(fields, { defaultRole: "guest" }, ["title"]).map(
        ({ field }) => field.name
      )
    ).toEqual(["allowRegistration", "defaultRole"]);
  });
});

describe("getSummaryItems conditions", () => {
  const fields = getSchemaFields([
    { $formkit: "checkbox", name: "enabled", id: "enabled", value: false },
    {
      $formkit: "select",
      name: "provider",
      id: "provider",
      if: "$get(enabled).value",
      value: "ALTCHA",
    },
    {
      $formkit: "group",
      name: "altcha",
      id: "altcha",
      if: "$get(enabled).value && $get(provider).value === 'ALTCHA'",
      children: [{ $formkit: "number", name: "maxCounter", value: 10000 }],
    },
  ]);

  const names = (data: Record<string, unknown>) =>
    getSummaryItems(fields, data).map(({ field }) => field.name);

  it("hides conditional fields when their condition is false", () => {
    expect(
      names({
        enabled: false,
        provider: "ALTCHA",
        altcha: { maxCounter: 5000 },
      })
    ).toEqual(["enabled"]);
  });

  it("uses schema defaults when evaluating conditions", () => {
    expect(names({})).toEqual(["enabled"]);
  });

  it("shows conditional fields when their condition is true", () => {
    expect(names({ enabled: true })).toEqual(["enabled", "provider", "altcha"]);
  });
});

describe("countLines", () => {
  it("counts non-empty code lines", () => {
    expect(countLines("<script></script>\n<style></style>\n")).toBe(2);
    expect(countLines("  \n ")).toBe(0);
    expect(countLines(undefined)).toBe(0);
  });
});
