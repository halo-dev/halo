import type { Tag } from "@halo-dev/api-client";
import { utils } from "@halo-dev/ui-shared";
import messages from "@intlify/unplugin-vue-i18n/messages";
import { QueryClient, VueQueryPlugin } from "@tanstack/vue-query";
import { flushPromises, mount } from "@vue/test-utils";
import { createPinia } from "pinia";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
import { createI18n } from "vue-i18n";
import { createMemoryHistory, createRouter } from "vue-router";
import TagList from "../TagList.vue";

const { listPostTags } = vi.hoisted(() => ({
  listPostTags: vi.fn(),
}));

vi.mock("@halo-dev/api-client", () => ({
  consoleApiClient: {
    content: {
      tag: {
        listPostTags,
      },
    },
  },
  coreApiClient: {
    content: {
      tag: {
        getTag: vi.fn(),
        deleteTag: vi.fn(),
      },
    },
  },
  paginate: vi.fn(),
}));

vi.mock("../components/TagEditingModal.vue", () => ({
  default: { template: "<div />" },
}));

vi.mock("../components/TagListItem.vue", () => ({
  default: {
    props: ["tag", "isSelected"],
    template:
      '<div :data-tag="tag.metadata.name"><slot name="checkbox" /></div>',
  },
}));

function tag(name: string): Tag {
  return {
    apiVersion: "content.halo.run/v1alpha1",
    kind: "Tag",
    metadata: {
      name,
      creationTimestamp: "2026-01-01T00:00:00Z",
    },
    spec: {
      displayName: name,
      slug: name,
    },
    status: {
      permalink: `/tags/${name}`,
      postCount: 1,
    },
  } as Tag;
}

function listResponse(items: Tag[]) {
  return {
    data: {
      items,
      total: items.length,
      hasNext: false,
      hasPrevious: false,
    },
  };
}

const cleanups: (() => void)[] = [];

async function mountTagList(query: Record<string, string | null> = {}) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: "/tags", component: TagList }],
  });
  await router.push({ path: "/tags", query });
  await router.isReady();

  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  const wrapper = mount(TagList, {
    global: {
      plugins: [
        router,
        createPinia(),
        [VueQueryPlugin, { queryClient }],
        createI18n({
          legacy: false,
          locale: "en",
          messages,
          missingWarn: false,
          fallbackWarn: false,
        }),
      ],
      stubs: {
        SearchInput: {
          props: ["modelValue"],
          emits: ["update:modelValue"],
          template: "<input data-search-input />",
        },
      },
      directives: {
        permission: () => {},
      },
    },
  });

  cleanups.push(() => {
    wrapper.unmount();
    queryClient.clear();
  });
  await flushPromises();

  return { wrapper, router };
}

beforeEach(() => {
  utils.permission.setUserPermissions(["*"]);
  listPostTags.mockReset();
  listPostTags.mockResolvedValue(listResponse([]));
});

afterEach(() => {
  cleanups.splice(0).forEach((cleanup) => cleanup());
  vi.restoreAllMocks();
});

describe("TagList filters", () => {
  it("treats the keyword as an active filter and clears it from the empty state", async () => {
    const { wrapper, router } = await mountTagList({ keyword: "missing" });

    expect(wrapper.get(".empty-title").text()).toBe(
      "No tags match the current filters."
    );
    const actions = wrapper.get(".empty-actions");
    expect(actions.text()).toContain("Clear filters");
    expect(actions.text()).not.toContain("New");

    await actions.get("button").trigger("click");
    await flushPromises();

    expect(router.currentRoute.value.query.keyword).toBeUndefined();
    expect(wrapper.get(".empty-title").text()).toBe(
      "There are no tags currently."
    );
    expect(wrapper.get(".empty-actions").text()).toContain("New");
  });

  it("treats the sort as an active filter", async () => {
    const { wrapper } = await mountTagList({
      sort: "spec.displayName,asc",
    });

    expect(wrapper.get(".empty-title").text()).toBe(
      "No tags match the current filters."
    );
    expect(wrapper.get(".empty-actions").text()).toContain("Clear filters");
  });

  it("keeps the create entry when no filter is active", async () => {
    const { wrapper } = await mountTagList();

    expect(wrapper.get(".empty-title").text()).toBe(
      "There are no tags currently."
    );
    expect(wrapper.get(".empty-actions").text()).toContain("New");
    expect(wrapper.get(".empty-actions").text()).not.toContain("Clear filters");
  });

  it("does not treat a valueless keyword query as an active filter", async () => {
    const { wrapper } = await mountTagList({ keyword: "" });

    expect(wrapper.get(".empty-title").text()).toBe(
      "There are no tags currently."
    );
  });

  it("exposes the batch delete action after selecting all visible tags", async () => {
    listPostTags.mockResolvedValue(listResponse([tag("alpha"), tag("beta")]));
    const { wrapper } = await mountTagList();

    await wrapper
      .get('[data-list-toolbar-selection] input[type="checkbox"]')
      .setValue(true);
    await flushPromises();

    const toolbarButtons = Array.from(
      document.querySelectorAll('.action-bar [role="toolbar"] button')
    ).map((button) => button.textContent?.trim());
    expect(toolbarButtons).toContain("Delete");
    expect(
      wrapper.find("[data-list-toolbar] [data-search-input]").exists()
    ).toBe(true);
  });
});
