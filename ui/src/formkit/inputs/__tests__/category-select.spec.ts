import { utils } from "@halo-dev/ui-shared";
import { flushPromises, mount } from "@vue/test-utils";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
import { defineComponent, h, reactive } from "vue";
import { createI18n } from "vue-i18n";
import HasPermission from "@/components/permission/HasPermission.vue";
import CategorySelect from "../category-select/CategorySelect.vue";

class ResizeObserverMock {
  observe() {}
  unobserve() {}
  disconnect() {}
}

vi.mock("@/locales", () => ({
  i18n: { global: { t: (key: string) => key } },
}));

vi.mock(
  "@console/modules/contents/posts/categories/composables/use-post-category",
  () => ({
    usePostCategory: vi.fn(() => ({
      categories: { value: [] },
      categoriesTree: { value: [] },
      handleFetchCategories: vi.fn(),
    })),
  })
);

// Render the trigger and panel in place so the panel content is queryable
// without teleporting, and expose the props the component passes to VPopover.
const PopoverStub = defineComponent({
  name: "Popover",
  props: {
    open: {
      type: Boolean,
      default: false,
    },
    disabled: {
      type: Boolean,
      default: false,
    },
  },
  emits: ["update:open", "open-auto-focus"],
  setup(_, { slots }) {
    return () => h("div", [slots.default?.(), slots.content?.()]);
  },
});

const messages = {
  "core.formkit.category_select.creation_label": "Create {text}",
};

function mountCategorySelect() {
  const context = reactive({
    _value: undefined,
    attrs: {},
    classes: {
      "post-categories-wrapper": "wrapper",
      "post-categories": "categories",
      input: "input",
      "post-categories-button": "button",
      "dropdown-wrapper": "dropdown w-full bg-surface",
      "dropdown-viewport": "max-h-96",
    },
    multiple: false,
    excludedNames: [],
    allowCreate: true,
    options: [],
    node: {
      input: vi.fn(),
      props: { disabled: false } as Record<string, unknown>,
      context: undefined,
    },
  });
  context.node.context = context;

  const wrapper = mount(CategorySelect, {
    props: { context },
    global: {
      plugins: [
        createI18n({
          legacy: false,
          locale: "en",
          messages: { en: messages },
        }),
      ],
      components: { HasPermission },
      // VPopover resolves to its component name, so the stub key is `Popover`.
      stubs: { Popover: PopoverStub },
    },
  });

  return wrapper;
}

function popoverDisabled(wrapper: ReturnType<typeof mountCategorySelect>) {
  return wrapper.findComponent(PopoverStub).props("disabled");
}

describe("CategorySelect", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.stubGlobal("ResizeObserver", ResizeObserverMock);
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("offers to create a category only with category manage permission", async () => {
    utils.permission.setUserPermissions(["system:categories:view"]);

    const wrapper = mountCategorySelect();
    await wrapper.find("input").setValue("new category");
    await flushPromises();

    expect(wrapper.find("#category-create").exists()).toBe(false);
    wrapper.unmount();
  });

  it("renders the create item when category manage permission is present", async () => {
    utils.permission.setUserPermissions([
      "system:categories:view",
      "system:categories:manage",
    ]);

    const wrapper = mountCategorySelect();
    await wrapper.find("input").setValue("new category");
    await flushPromises();

    expect(wrapper.find("#category-create").exists()).toBe(true);
    expect(popoverDisabled(wrapper)).toBe(false);
    wrapper.unmount();
  });

  it("disables the input and skips loading when category view permission is missing", async () => {
    utils.permission.setUserPermissions([]);

    const wrapper = mountCategorySelect();
    await flushPromises();

    expect(wrapper.find("input").attributes("disabled")).toBeDefined();
    expect(wrapper.find("input").attributes("placeholder")).toBeTruthy();
    expect(popoverDisabled(wrapper)).toBe(true);
    wrapper.unmount();
  });

  it("renders options in the scroll area viewport with the height cap on the viewport", async () => {
    utils.permission.setUserPermissions(["system:categories:view"]);

    const wrapper = mountCategorySelect();
    await flushPromises();

    const scrollArea = wrapper.get(".v-scroll-area");
    expect(scrollArea.classes()).toEqual(
      expect.arrayContaining(["dropdown", "w-full", "bg-surface"])
    );
    expect(scrollArea.classes()).not.toContain("max-h-96");

    const viewport = scrollArea.get("[data-reka-scroll-area-viewport]");
    expect(viewport.classes()).toContain("max-h-96");
    expect(viewport.find('[role="listbox"]').exists()).toBe(true);
    wrapper.unmount();
  });

  it("prevents the popover from moving focus into the option panel", () => {
    utils.permission.setUserPermissions(["system:categories:view"]);

    const wrapper = mountCategorySelect();
    const event = {
      defaultPrevented: false,
      preventDefault() {
        this.defaultPrevented = true;
      },
    };

    wrapper.findComponent(PopoverStub).vm.$emit("open-auto-focus", event);

    expect(event.defaultPrevented).toBe(true);
    wrapper.unmount();
  });
});
