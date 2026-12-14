import messages from "@intlify/unplugin-vue-i18n/messages";
import { mount } from "@vue/test-utils";
import { describe, expect, it } from "vite-plus/test";
import { createI18n } from "vue-i18n";
import SchemaSummary from "../components/SchemaSummary.vue";
import { getSchemaFields } from "../utils/schema";

function mountSummary(schema: unknown[], data: Record<string, unknown> = {}) {
  return mount(SchemaSummary, {
    props: { fields: getSchemaFields(schema), data },
    global: {
      plugins: [createI18n({ legacy: false, locale: "en", messages })],
    },
  });
}

describe("SchemaSummary", () => {
  const schema = [
    { $formkit: "text", name: "title", label: "Title" },
    {
      $formkit: "group",
      name: "console",
      label: "Console",
      children: [
        { $formkit: "text", name: "policyName", label: "Storage policy" },
        { $formkit: "checkbox", name: "enable", label: "Enable" },
      ],
    },
  ];

  it("lists the fields of a group under its own header", () => {
    const wrapper = mountSummary(schema, {
      title: "Halo",
      console: { policyName: "default", enable: true },
    });

    expect(wrapper.findAll("dl")).toHaveLength(1);
    expect(wrapper.find("dd dl").exists()).toBe(false);
    expect(wrapper.findAll("dt").map((node) => node.text())).toEqual([
      "Title",
      "Storage policy",
      "Enable",
    ]);

    const header = wrapper
      .findAll("dl > div")
      .find((node) => node.text() === "Console");
    expect(header).toBeDefined();
  });

  it("skips a group without fields to show", () => {
    const wrapper = mountSummary([
      { $formkit: "text", name: "title", label: "Title" },
      { $formkit: "group", name: "empty", label: "Empty group", children: [] },
    ]);

    expect(wrapper.text()).not.toContain("Empty group");
    expect(wrapper.findAll("dt").map((node) => node.text())).toEqual(["Title"]);
  });

  it("hides a conditional field until its condition holds", () => {
    const conditional = [
      {
        $formkit: "checkbox",
        name: "allowRegistration",
        label: "Registration",
        value: false,
      },
      {
        $formkit: "text",
        name: "defaultRole",
        label: "Default role",
        if: "$get(allowRegistration).value === true",
      },
    ];

    expect(
      mountSummary(conditional, {})
        .findAll("dt")
        .map((node) => node.text())
    ).toEqual(["Registration"]);
    expect(
      mountSummary(conditional, {
        allowRegistration: true,
        defaultRole: "guest",
      })
        .findAll("dt")
        .map((node) => node.text())
    ).toEqual(["Registration", "Default role"]);
  });

  it("shows an empty value as muted and unemphasized", () => {
    const wrapper = mountSummary([
      { $formkit: "text", name: "title", label: "Title" },
    ]);
    const value = wrapper.get("dd span");

    expect(value.text()).toBe("Not set");
    expect(value.classes()).toContain("text-foreground-subtle");
    expect(value.classes()).toContain("font-normal");
  });

  it("aligns a multi-line value to the top of its row", () => {
    const wrapper = mountSummary(
      [{ $formkit: "textarea", name: "description", label: "Description" }],
      { description: "First line\nSecond line" }
    );

    expect(wrapper.get("dl > div").classes()).toContain("sm:items-start!");
  });
});
