import { QueryClient, VueQueryPlugin } from "@tanstack/vue-query";
import { flushPromises, mount } from "@vue/test-utils";
import { createPinia } from "pinia";
import { beforeEach, describe, expect, it, vi } from "vite-plus/test";
import { ref } from "vue";
import { createI18n } from "vue-i18n";
import { createMemoryHistory, createRouter } from "vue-router";
import AttachmentList from "../AttachmentList.vue";

const attachmentState = vi.hoisted(() => ({}) as Record<string, unknown>);

vi.mock("@halo-dev/ui-shared", () => ({
  utils: { permission: { has: () => true } },
}));
vi.mock("../composables/use-attachment", () => ({
  useAttachmentControl: () => attachmentState,
}));
vi.mock("../composables/use-attachment-group", async () => {
  const { ref: createRef } = await import("vue");
  return {
    useFetchAttachmentGroup: () => ({ groups: createRef([]) }),
  };
});
vi.mock("../composables/use-attachment-policy", async () => {
  const { ref: createRef } = await import("vue");
  return {
    useFetchAttachmentPolicy: () => ({ data: createRef([]) }),
  };
});
vi.mock("../components/AttachmentDetailModal.vue", () => ({
  default: { template: "<div />" },
}));
vi.mock("../components/AttachmentPoliciesModal.vue", () => ({
  default: { template: "<div />" },
}));
vi.mock("../components/AttachmentUploadModal.vue", () => ({
  default: { template: "<div />" },
}));
vi.mock("../components/AttachmentGroupList.vue", () => ({
  default: { template: "<div />" },
}));
vi.mock("../components/AttachmentListItem.vue", () => ({
  default: { template: "<div />" },
}));
vi.mock("@/components/attachment/AttachmentGridListItem.vue", () => ({
  default: { template: "<div />" },
}));
vi.mock("@/components/filter/UserFilterDropdown.vue", () => ({
  default: { template: "<div />" },
}));

const i18n = createI18n({
  legacy: false,
  missingWarn: false,
  fallbackWarn: false,
});

beforeEach(() => {
  Object.assign(attachmentState, {
    attachments: ref([]),
    selectedAttachments: ref([]),
    selectedAttachment: ref(),
    selectedAttachmentNames: ref(new Set<string>()),
    isLoading: ref(false),
    isFetching: ref(false),
    total: ref(0),
    handleFetchAttachments: vi.fn(),
    handleSelectNext: vi.fn(),
    handleSelectPrevious: vi.fn(),
    handleDeleteInBatch: vi.fn(),
    handleCheckAll: vi.fn(),
    handleSelect: vi.fn(),
    isChecked: vi.fn(() => false),
    handleReset: vi.fn(),
  });
});

async function mountList(query: Record<string, string> = {}) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: "/attachments", component: AttachmentList }],
  });
  await router.push({ path: "/attachments", query });
  await router.isReady();

  const wrapper = mount(AttachmentList, {
    global: {
      plugins: [
        router,
        createPinia(),
        [
          VueQueryPlugin,
          {
            queryClient: new QueryClient({
              defaultOptions: { queries: { retry: false } },
            }),
          },
        ],
        i18n,
      ],
      stubs: {
        HasPermission: { template: "<div><slot /></div>" },
        SearchInput: true,
      },
      directives: { permission: () => {}, tooltip: () => {} },
    },
  });
  await wrapper.vm.$nextTick();

  return { wrapper, router };
}

describe("AttachmentList filters", () => {
  it("does not render default filter values", async () => {
    const { wrapper } = await mountList();

    expect(wrapper.find("[data-list-toolbar]").exists()).toBe(true);
    expect(wrapper.findAll("[data-filter-trigger-value]")).toHaveLength(0);
    expect(wrapper.get('input[type="checkbox"]').attributes("aria-label")).toBe(
      "core.attachment.select_modal.operations.select_page.button"
    );
  });

  it("shows the selected filter value", async () => {
    const { wrapper } = await mountList({
      sort: "metadata.creationTimestamp,desc",
    });

    expect(wrapper.get("[data-filter-trigger-value]").text()).toBe(
      "core.attachment.filters.sort.items.create_time_desc"
    );
  });

  it.each([
    ["keyword", "attachment"],
    ["sort", "metadata.creationTimestamp,desc"],
    ["policy", "default-policy"],
    ["accepts", "image/*"],
    ["user", "admin"],
  ])("treats %s as an active filter", async (key, value) => {
    const { wrapper } = await mountList({ [key]: value });

    expect(wrapper.text()).toContain("core.attachment.empty.filtered.title");
    expect(wrapper.text()).toContain("core.attachment.empty.clear_filters");
    expect(wrapper.text()).not.toContain(
      "core.attachment.empty.actions.upload"
    );
  });

  it("keeps the upload entry point when no filter is active", async () => {
    const { wrapper } = await mountList();

    expect(wrapper.text()).toContain("core.attachment.empty.title");
    expect(wrapper.text()).toContain("core.attachment.empty.actions.upload");
    expect(wrapper.text()).not.toContain("core.attachment.empty.clear_filters");
  });

  it("clears all filters from the empty state", async () => {
    const { wrapper, router } = await mountList({
      keyword: "attachment",
      sort: "metadata.creationTimestamp,desc",
      policy: "default-policy",
      accepts: "image/*",
      user: "admin",
    });

    await wrapper
      .findAll("button")
      .find((button) =>
        button.text().includes("core.attachment.empty.clear_filters")
      )!
      .trigger("click");
    await flushPromises();

    expect(router.currentRoute.value.query).toEqual({});
  });
});
