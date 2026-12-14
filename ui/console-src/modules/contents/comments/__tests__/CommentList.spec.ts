/* eslint-disable vue/one-component-per-file -- Test-local stubs keep this integration test isolated. */
import type { ListedComment } from "@halo-dev/api-client";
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
import { defineComponent } from "vue";
import { createI18n } from "vue-i18n";
import { createMemoryHistory, createRouter } from "vue-router";
import CommentList from "../CommentList.vue";

const { commentsState, hasPermission, getCommentStatusCounts } = vi.hoisted(
  () => ({
    commentsState: {
      items: [] as ListedComment[],
    },
    hasPermission: vi.fn(() => true),
    getCommentStatusCounts: vi.fn(),
  })
);

vi.mock("@halo-dev/api-client", () => ({
  consoleApiClient: {
    content: {
      comment: {
        getCommentStatusCounts,
      },
    },
  },
  coreApiClient: {
    content: {
      comment: {
        deleteComment: vi.fn(),
        patchComment: vi.fn(),
      },
    },
  },
}));

vi.mock("@halo-dev/ui-shared", () => ({
  utils: {
    permission: {
      has: hasPermission,
    },
  },
}));

vi.mock("../composables/use-content-provider-extension-point", async () => {
  const { ref } = await import("vue");

  return {
    commentContentProviderKey: Symbol("commentContentProvider"),
    useContentProviderExtensionPoint: () => ({ data: ref(undefined) }),
  };
});

vi.mock("../composables/use-comments-fetch", async () => {
  const { computed } = await import("vue");

  return {
    default: () => ({
      data: computed(() => ({
        items: commentsState.items,
        total: commentsState.items.length,
      })),
      isLoading: computed(() => false),
      isFetching: computed(() => false),
      refetch: vi.fn(),
    }),
  };
});

const SegmentedControlStub = defineComponent({
  props: {
    modelValue: {
      type: String,
      default: "",
    },
    options: {
      type: Array,
      default: () => [],
    },
  },
  template: `
    <div data-segmented :data-value="modelValue">
      <span
        v-for="option in options"
        :key="option.value"
        :data-option="option.value"
      >
        {{ option.label }}
        <span v-if="option.badge !== undefined" data-badge>
          {{ option.badge }}
        </span>
      </span>
    </div>
  `,
});

const CommentListItemStub = defineComponent({
  props: {
    comment: {
      type: Object,
      default: () => ({}),
    },
    isSelected: Boolean,
    defaultExpandReplies: Boolean,
  },
  template: `
    <div
      data-comment
      :data-name="comment.comment.metadata.name"
      :data-expand="String(defaultExpandReplies)"
    />
  `,
});

const cleanups: (() => void)[] = [];

beforeEach(() => {
  commentsState.items = [];
  hasPermission.mockReturnValue(true);
  getCommentStatusCounts.mockReset();
  getCommentStatusCounts.mockImplementation(async () => ({
    data: {
      all: 10,
      approved: 6,
      pending: 4,
    },
  }));
});

afterEach(() => {
  cleanups.splice(0).forEach((cleanup) => cleanup());
  vi.restoreAllMocks();
});

async function mountList(query: Record<string, string> = {}) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: "/comments", component: CommentList }],
  });
  await router.push({ path: "/comments", query });
  await router.isReady();

  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });

  const wrapper = mount(CommentList, {
    global: {
      plugins: [
        router,
        createPinia(),
        [VueQueryPlugin, { queryClient }],
        createI18n({ legacy: false, locale: "en", messages }),
      ],
      stubs: {
        SegmentedControl: SegmentedControlStub,
        CommentListItem: CommentListItemStub,
        SearchInput: { template: "<input data-search />" },
        UserFilterDropdown: true,
        HasPermission: { template: "<div><slot /></div>" },
      },
      directives: {
        permission: () => {},
        tooltip: () => {},
      },
    },
  });

  cleanups.push(() => {
    wrapper.unmount();
    queryClient.clear();
  });

  await flushPromises();

  return { wrapper, router, queryClient };
}

describe("CommentList", () => {
  it("shows real status counts and maps legacy approved URLs to tabs", async () => {
    commentsState.items = [
      {
        comment: {
          metadata: { name: "comment-1" },
          spec: { approved: false },
        },
      } as unknown as ListedComment,
    ];

    const { wrapper } = await mountList({ approved: "false" });

    const segmented = wrapper.get("[data-segmented]");
    expect(segmented.attributes("data-value")).toBe("pending");
    expect(segmented.get('[data-option="all"] [data-badge]').text()).toBe("10");
    expect(segmented.get('[data-option="approved"] [data-badge]').text()).toBe(
      "6"
    );
    expect(segmented.get('[data-option="pending"] [data-badge]').text()).toBe(
      "4"
    );
    expect(wrapper.get("[data-comment]").attributes("data-expand")).toBe(
      "true"
    );
  });

  it("renders long comment pages in batches", async () => {
    const renderCallbacks: FrameRequestCallback[] = [];
    vi.spyOn(window, "requestAnimationFrame").mockImplementation((callback) => {
      renderCallbacks.push(callback);
      return renderCallbacks.length;
    });
    vi.spyOn(window, "cancelAnimationFrame").mockImplementation(() => {});

    commentsState.items = Array.from({ length: 25 }, (_, index) => ({
      comment: {
        metadata: { name: `comment-${index}` },
        spec: { approved: false },
      },
    })) as unknown as ListedComment[];

    const { wrapper } = await mountList();

    expect(wrapper.findAll("[data-comment]")).toHaveLength(10);

    while (renderCallbacks.length) {
      renderCallbacks.shift()?.(0);
      await flushPromises();
    }

    expect(wrapper.findAll("[data-comment]")).toHaveLength(25);
  });

  it("refreshes status counts when the comment list is invalidated", async () => {
    getCommentStatusCounts
      .mockImplementationOnce(async () => ({
        data: { all: 2, approved: 1, pending: 1 },
      }))
      .mockImplementationOnce(async () => ({
        data: { all: 2, approved: 2, pending: 0 },
      }));

    const { wrapper, queryClient } = await mountList();

    const segmented = wrapper.get("[data-segmented]");
    expect(segmented.get('[data-option="pending"] [data-badge]').text()).toBe(
      "1"
    );

    // Approving, replying to or deleting a comment invalidates the list query
    // key only, so the status counts must be nested under that key to refresh.
    await queryClient.invalidateQueries({ queryKey: ["core:comments"] });
    await flushPromises();

    expect(getCommentStatusCounts).toHaveBeenCalledTimes(2);
    expect(segmented.get('[data-option="pending"] [data-badge]').text()).toBe(
      "0"
    );
  });

  it.each(["sort", "keyword"])(
    "treats %s as an active filter in the empty state",
    async (filter) => {
      const { wrapper } = await mountList({
        [filter]:
          filter === "sort" ? "status.replyCount,desc" : "missing-comment",
      });

      expect(wrapper.get(".empty-title").text()).toBe(
        "No comments match the current filters."
      );
      expect(wrapper.get(".empty-actions").text()).toBe("Clear filters");
    }
  );

  it("keeps the refresh action when no filters are active", async () => {
    const { wrapper } = await mountList();

    expect(wrapper.get(".empty-title").text()).toBe(
      "There are no comments currently."
    );
    expect(wrapper.get(".empty-actions").text()).toBe("Refresh");
  });

  it("clears every filter from the filtered empty state", async () => {
    const { wrapper, router } = await mountList({
      sort: "status.replyCount,desc",
    });

    await wrapper.get(".empty-actions button").trigger("click");
    await flushPromises();

    expect(router.currentRoute.value.query.sort).toBeUndefined();
    expect(wrapper.get(".empty-title").text()).toBe(
      "There are no comments currently."
    );
  });

  it("only offers select-all and batch actions with manage permission", async () => {
    commentsState.items = [
      {
        comment: {
          metadata: { name: "comment-1" },
          spec: { approved: false },
        },
      } as unknown as ListedComment,
    ];

    const { wrapper: allowed } = await mountList();
    const selectAll = allowed.get('[data-list-toolbar] input[type="checkbox"]');
    await selectAll.setValue(true);
    await flushPromises();

    const actionBar = document.querySelector(".action-bar");
    expect(actionBar).not.toBeNull();
    const toolbarButtons = Array.from(
      actionBar?.querySelectorAll('[role="toolbar"] button') ?? []
    ).map((button) => button.textContent?.trim());
    expect(toolbarButtons).toContain("Approve");
    expect(toolbarButtons).toContain("Delete");

    allowed.unmount();
    hasPermission.mockReturnValue(false);

    const { wrapper: denied } = await mountList();
    expect(
      denied.find('[data-list-toolbar] input[type="checkbox"]').exists()
    ).toBe(false);
  });
});
