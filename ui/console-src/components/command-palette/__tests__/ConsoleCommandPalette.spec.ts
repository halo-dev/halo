/* eslint-disable vue/one-component-per-file -- Test-local dialog stubs keep the palette integration isolated. */
import messages from "@intlify/unplugin-vue-i18n/messages";
import { flushPromises, mount } from "@vue/test-utils";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
import { defineComponent, h, ref } from "vue";
import { createI18n } from "vue-i18n";
import type { CommandPaletteSection } from "../command-palette-sections";
import ConsoleCommandPalette from "../ConsoleCommandPalette.vue";
import type { GlobalSearchResult } from "../types";
import { useCommandPalette } from "../use-command-palette";

vi.mock("../use-command-palette", () => ({
  useCommandPalette: vi.fn(),
}));

const useCommandPaletteMock = vi.mocked(useCommandPalette);

function createResult(
  id: string,
  title = id,
  options: Partial<GlobalSearchResult> = {}
): GlobalSearchResult {
  return {
    id,
    sourceId: id.split(":")[0],
    title,
    icon: { src: "icon.png" },
    group: "group",
    route: { name: "Somewhere" },
    ...options,
  };
}

function createSection(
  id: string,
  label: string,
  items: GlobalSearchResult[],
  action?: CommandPaletteSection["action"]
): CommandPaletteSection {
  return { id, label, items, action };
}

function createState() {
  return {
    keyword: ref(""),
    normalizedKeyword: ref(""),
    sections: ref<CommandPaletteSection[]>([]),
    flatItems: ref<GlobalSearchResult[]>([]),
    select: vi.fn().mockResolvedValue(undefined),
    isInitial: ref(true),
    isSearching: ref(false),
    hasPartialFailure: ref(false),
    isPreparingDefaults: ref(false),
    isRecentPostsLoading: ref(false),
  };
}

function setupState(overrides: Partial<ReturnType<typeof createState>> = {}) {
  const state = createState();
  Object.assign(state, overrides);
  useCommandPaletteMock.mockReturnValue(
    state as unknown as ReturnType<typeof useCommandPalette>
  );
  return state;
}

function slotStub(name: string) {
  return defineComponent({
    name,
    inheritAttrs: false,
    setup(_, { slots, attrs }) {
      return () => h("div", attrs, slots.default?.());
    },
  });
}

const DialogRootStub = defineComponent({
  name: "DialogRoot",
  props: {
    open: Boolean,
  },
  emits: ["update:open"],
  setup(_, { slots }) {
    return () => h("div", slots.default?.());
  },
});

const mountedWrappers: Array<{ unmount: () => void }> = [];

function mountPalette() {
  const wrapper = mount(ConsoleCommandPalette, {
    attachTo: document.body,
    global: {
      plugins: [createI18n({ legacy: false, locale: "en", messages })],
      stubs: {
        DialogRoot: DialogRootStub,
        DialogPortal: slotStub("DialogPortal"),
        DialogOverlay: true,
        DialogContent: slotStub("DialogContent"),
        DialogTitle: slotStub("DialogTitle"),
        DialogDescription: slotStub("DialogDescription"),
        VisuallyHidden: slotStub("VisuallyHidden"),
      },
    },
  });
  mountedWrappers.push(wrapper);
  return wrapper;
}

describe("ConsoleCommandPalette", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    HTMLElement.prototype.scrollIntoView = vi.fn();
  });

  afterEach(() => {
    mountedWrappers.splice(0).forEach((wrapper) => wrapper.unmount());
  });

  it("renders the default sections and clears history", async () => {
    const onClearHistory = vi.fn();
    const history = createResult("posts:1", "History post");
    const navigation = createResult("routes:dashboard", "Dashboard");
    const recentPost = createResult("posts:2", "Recent post");
    setupState({
      sections: ref([
        createSection("history", "Recently visited", [history], {
          label: "Clear",
          onSelect: onClearHistory,
        }),
        createSection("navigation", "Quick navigation", [navigation]),
        createSection("recent-posts", "Recent posts", [recentPost]),
      ]),
      flatItems: ref([history, navigation, recentPost]),
    });

    const wrapper = mountPalette();

    expect(wrapper.text()).toContain("Recently visited");
    expect(wrapper.text()).toContain("Quick navigation");
    expect(wrapper.text()).toContain("Recent posts");
    expect(wrapper.findAll('[role="option"]')).toHaveLength(3);

    const clearButton = wrapper
      .findAll("button")
      .find((button) => button.text() === "Clear");
    await clearButton?.trigger("click");
    expect(onClearHistory).toHaveBeenCalledTimes(1);
  });

  it("marks the dialog content as a halo overlay", () => {
    setupState();
    const wrapper = mountPalette();

    const content = wrapper.find('[data-halo-overlay="dialog"]');
    expect(content.exists()).toBe(true);
    expect(content.attributes("data-testid")).toBe("command-palette");
  });

  it("renders grouped results and highlights the matched text", () => {
    const item = createResult("posts:1", "Hello world", {
      context: "hello-slug",
      group: "Post",
    });
    setupState({
      sections: ref([createSection("results:posts", "Post", [item])]),
      flatItems: ref([item]),
      isInitial: ref(false),
      normalizedKeyword: ref("hello"),
      keyword: ref("hello"),
    });

    const wrapper = mountPalette();
    const marks = wrapper.findAll("mark");

    expect(wrapper.text()).toContain("Hello world");
    expect(marks.map((mark) => mark.text())).toEqual(["Hello", "hello"]);
  });

  it("shows a skeleton while the first search is loading", () => {
    setupState({
      isInitial: ref(false),
      isSearching: ref(true),
    });

    const wrapper = mountPalette();

    expect(wrapper.findAll(".animate-pulse")).toHaveLength(4);
    expect(wrapper.text()).not.toContain("No results");
  });

  it("shows the no-results state with the current keyword", () => {
    setupState({
      isInitial: ref(false),
      normalizedKeyword: ref("missing"),
      keyword: ref("missing"),
    });

    const wrapper = mountPalette();

    expect(wrapper.text()).toContain("No results for");
    expect(wrapper.text()).toContain("missing");
    expect(wrapper.text()).toContain("Try a different keyword");
  });

  it("keeps results visible when one source fails", () => {
    const item = createResult("posts:1", "Visible result");
    setupState({
      sections: ref([createSection("results:posts", "Post", [item])]),
      flatItems: ref([item]),
      isInitial: ref(false),
      hasPartialFailure: ref(true),
    });

    const wrapper = mountPalette();

    expect(wrapper.text()).toContain("Visible result");
    expect(wrapper.text()).toContain(
      "Some search results are temporarily unavailable"
    );
  });

  it("updates the keyword from the input", async () => {
    const state = setupState();
    const wrapper = mountPalette();

    await wrapper.find("input").setValue("halo");

    expect(state.keyword.value).toBe("halo");
  });

  it("selects an item when clicked", async () => {
    const item = createResult("posts:1", "Open me");
    const state = setupState({
      sections: ref([createSection("results:posts", "Post", [item])]),
      flatItems: ref([item]),
      isInitial: ref(false),
    });
    const wrapper = mountPalette();

    await wrapper.find('[role="option"]').trigger("click");
    await flushPromises();

    expect(state.select).toHaveBeenCalledWith(item);
    expect(wrapper.emitted("close")).toHaveLength(1);
  });

  it("shows the initial hint when no default items are available", () => {
    setupState();
    const wrapper = mountPalette();

    expect(wrapper.text()).toContain("Enter keywords to start searching");
    expect(wrapper.text()).toContain("Try a post title");
  });
});
