import { VCard, VFilterDropdown, VListToolbar } from "@halo-dev/components";
import messages from "@intlify/unplugin-vue-i18n/messages";
import { flushPromises, mount } from "@vue/test-utils";
import { afterEach, describe, expect, it, vi } from "vite-plus/test";
import { ref } from "vue";
import { createI18n } from "vue-i18n";
import SubjectQueryCommentList from "../SubjectQueryCommentList.vue";

const { useCommentsFetch, refetch } = vi.hoisted(() => ({
  useCommentsFetch: vi.fn(),
  refetch: vi.fn(),
}));

vi.mock("../../composables/use-comments-fetch", () => ({
  default: useCommentsFetch,
}));

function mountList() {
  return mount(SubjectQueryCommentList, {
    props: { subjectRefKey: "post-1" },
    global: {
      plugins: [createI18n({ legacy: false, locale: "en", messages })],
      stubs: {
        SearchInput: {
          props: ["modelValue"],
          emits: ["update:modelValue"],
          template:
            '<input data-search :value="modelValue" @input="$emit(\'update:modelValue\', $event.target.value)" />',
        },
        HasPermission: { template: "<div><slot /></div>" },
        UserFilterDropdown: true,
        CommentListItem: true,
      },
    },
  });
}

function setEmptyComments() {
  useCommentsFetch.mockReturnValue({
    data: ref({ items: [], total: 0 }),
    isLoading: ref(false),
    isFetching: ref(false),
    refetch,
  });
}

afterEach(() => {
  vi.clearAllMocks();
});

describe("SubjectQueryCommentList", () => {
  it("uses a single-line toolbar without rendering default filter values", () => {
    setEmptyComments();

    const wrapper = mountList();
    const toolbar = wrapper.getComponent(VListToolbar);
    const filters = wrapper.findAllComponents(VFilterDropdown);

    expect(toolbar.props("selectable")).toBe(false);
    expect(wrapper.getComponent(VCard).exists()).toBe(true);
    expect(filters).toHaveLength(2);
    expect(wrapper.find("[data-filter-trigger-value]").exists()).toBe(false);
    expect(useCommentsFetch).toHaveBeenCalledWith(
      "core:comments:with-subject",
      expect.anything(),
      expect.anything(),
      expect.anything(),
      expect.anything(),
      expect.anything(),
      expect.anything(),
      expect.objectContaining({ value: "post-1" })
    );
  });

  it("renders selected filter values as pills", async () => {
    setEmptyComments();

    const wrapper = mountList();
    const statusFilter = wrapper.findAllComponents(VFilterDropdown)[0];

    await statusFilter.vm.$emit("update:modelValue", "true");
    await flushPromises();

    expect(wrapper.get("[data-filter-trigger-value]").text()).toBe("Approved");
  });

  it("shows only a primary clear action for a filtered empty state", async () => {
    setEmptyComments();

    const wrapper = mountList();
    const statusFilter = wrapper.findAllComponents(VFilterDropdown)[0];

    expect(wrapper.text()).toContain("There are no comments currently.");
    expect(
      wrapper.findAll("button").some((button) => button.text() === "Refresh")
    ).toBe(true);

    await statusFilter.vm.$emit("update:modelValue", "false");
    await flushPromises();

    const clearButton = wrapper
      .findAll("button")
      .find(
        (button) =>
          button.text() === "Clear filters" &&
          button.classes().includes("btn-primary")
      );

    expect(clearButton).toBeDefined();
    expect(wrapper.text()).toContain("No comments match the current filters.");
    expect(
      wrapper.findAll("button").some((button) => button.text() === "Refresh")
    ).toBe(false);

    await clearButton!.trigger("click");
    await flushPromises();

    expect(statusFilter.props("modelValue")).toBeUndefined();
    expect(wrapper.text()).toContain("There are no comments currently.");
  });
});
