import type { Block, Template } from "@halo-dev/api-client";
import { consoleApiClient } from "@halo-dev/api-client";
import { flushPromises, mount } from "@vue/test-utils";
import { AxiosError } from "axios";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
import { defineComponent, h, nextTick, ref } from "vue";
import { useThemeVisualEditor } from "../use-theme-visual-editor";

vi.mock("@halo-dev/api-client", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@halo-dev/api-client")>()),
  consoleApiClient: {
    theme: {
      visual: {
        fetchThemeVisualDocument: vi.fn(),
        saveThemeVisualDocument: vi.fn(),
      },
    },
  },
}));

function template(name: string): Template {
  return {
    name,
    label: name,
    storage: { type: "theme-visual", key: name },
    sections: ["hero"],
  };
}

function document(templateName: string, title: string) {
  return {
    schemaVersion: 1,
    template: templateName,
    sections: [
      {
        id: `${templateName}-section`,
        type: "hero",
        settings: { title },
        blocks: [],
      },
    ],
  };
}

function httpError(status: number) {
  return new AxiosError("request failed", undefined, undefined, undefined, {
    status,
  } as never);
}

const home = template("index");
const about = template("about");
const slide: Block = {
  type: "slide",
  label: "Slide",
  limit: 2,
  fields: [{ $formkit: "text", name: "title", value: "Slide title" }],
  defaultItems: [{ title: "First slide" }, { title: "Second slide" }],
};
const cleanups: (() => void)[] = [];

afterEach(() => {
  cleanups.splice(0).forEach((cleanup) => cleanup());
});

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(
    consoleApiClient.theme.visual.fetchThemeVisualDocument
  ).mockImplementation(async ({ templateName }) => {
    return {
      data: {
        template: templateName === "index" ? home : about,
        revision: templateName === "index" ? "1" : "10",
        document: document(templateName, `${templateName} title`),
      },
    } as never;
  });
  vi.mocked(
    consoleApiClient.theme.visual.saveThemeVisualDocument
  ).mockResolvedValue({
    data: {
      template: home,
      revision: "2",
      document: document("index", "updated title"),
    },
  } as never);
});

async function setup() {
  let editor!: ReturnType<typeof useThemeVisualEditor>;
  const wrapper = mount(
    defineComponent({
      setup() {
        editor = useThemeVisualEditor(ref("earth"));
        return () => h("div");
      },
    })
  );
  cleanups.push(() => wrapper.unmount());
  return { editor, wrapper };
}

describe("useThemeVisualEditor", () => {
  it("isolates dirty state, history, and selection by page", async () => {
    const { editor } = await setup();
    await editor.loadDocument(home);
    await editor.loadDocument(about);
    await flushPromises();

    expect(editor.states.index.loaded).toBe(true);
    expect(editor.states.about.loaded).toBe(true);
    expect(editor.states.index.selectedSectionId).toBe("index-section");
    expect(editor.states.about.selectedSectionId).toBe("about-section");

    editor.updateSettings("index", "index-section", {
      title: "changed",
    });
    await nextTick();
    expect(editor.isDirty("index")).toBe(true);
    expect(editor.isDirty("about")).toBe(false);

    editor.pushHistory("index");
    editor.undo("index");
    expect(editor.states.index.document.sections[0].settings.title).toBe(
      "index title"
    );
    expect(editor.states.about.document.sections[0].settings.title).toBe(
      "about title"
    );
  });

  it("saves one page with its revision and clears only that page's dirty state", async () => {
    const { editor } = await setup();
    await editor.loadDocument(home);
    await editor.loadDocument(about);
    editor.updateSettings("index", "index-section", {
      title: "updated title",
    });
    editor.updateSettings("about", "about-section", {
      title: "about changed",
    });
    await nextTick();

    await expect(editor.saveDocument("index")).resolves.toBe(true);
    expect(
      consoleApiClient.theme.visual.saveThemeVisualDocument
    ).toHaveBeenCalledWith(
      expect.objectContaining({
        templateName: "index",
        saveThemeVisualDocumentRequest: expect.objectContaining({
          expectedRevision: "1",
        }),
      })
    );
    expect(editor.states.index.revision).toBe("2");
    expect(editor.isDirty("index")).toBe(false);
    expect(editor.isDirty("about")).toBe(true);
  });

  it("keeps dirty data and exposes conflict errors when saving fails", async () => {
    vi.mocked(
      consoleApiClient.theme.visual.saveThemeVisualDocument
    ).mockRejectedValueOnce(httpError(409));
    const { editor } = await setup();
    await editor.loadDocument(home);
    editor.updateSettings("index", "index-section", {
      title: "changed",
    });
    await nextTick();

    await expect(editor.saveDocument("index")).resolves.toBe(false);
    expect(editor.states.index.error?.status).toBe(409);
    expect(editor.isDirty("index")).toBe(true);
  });

  it("uses same-type block counts for default items and limits", async () => {
    const { editor } = await setup();
    await editor.loadDocument(home);

    editor.addBlock("index", "index-section", slide);
    editor.addBlock("index", "index-section", slide);
    editor.addBlock("index", "index-section", slide);

    expect(
      editor.states.index.document.sections[0].blocks.map(
        (block) => block.settings.title
      )
    ).toEqual(["First slide", "Second slide"]);
  });

  it("reorders sections and blocks to a target index", async () => {
    const { editor } = await setup();
    await editor.loadDocument(home);
    editor.states.index.document.sections = [
      {
        id: "section-1",
        type: "hero",
        settings: { title: "One" },
        blocks: [
          { id: "block-1", type: "slide", settings: { title: "First" } },
          { id: "block-2", type: "slide", settings: { title: "Second" } },
          { id: "block-3", type: "slide", settings: { title: "Third" } },
        ],
      },
      {
        id: "section-2",
        type: "hero",
        settings: { title: "Two" },
        blocks: [],
      },
      {
        id: "section-3",
        type: "hero",
        settings: { title: "Three" },
        blocks: [],
      },
    ];

    editor.reorderSections("index", "section-3", 0);
    expect(
      editor.states.index.document.sections.map((section) => section.id)
    ).toEqual(["section-3", "section-1", "section-2"]);

    editor.reorderBlocks("index", "section-1", "block-3", 0);
    expect(
      editor.states.index.document.sections
        .find((section) => section.id === "section-1")
        ?.blocks.map((block) => block.id)
    ).toEqual(["block-3", "block-1", "block-2"]);
    expect(editor.isDirty("index")).toBe(true);
  });
});
