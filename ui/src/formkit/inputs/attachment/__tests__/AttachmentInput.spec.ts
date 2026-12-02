/* eslint-disable vue/one-component-per-file -- Test-local stubs keep the attachment flow isolated. */
import type { FormKitFrameworkContext } from "@formkit/core";
import { utils } from "@halo-dev/ui-shared";
import { mount } from "@vue/test-utils";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
import { defineComponent, nextTick } from "vue";
import AttachmentInput from "../AttachmentInput.vue";

vi.mock("vue-draggable-plus", () => ({
  useDraggable: vi.fn(),
}));

class ResizeObserverMock {
  constructor(readonly callback: ResizeObserverCallback) {}

  observe() {
    this.callback([], this as unknown as ResizeObserver);
  }

  unobserve() {}

  disconnect() {}
}

const AttachmentSelectorModal = defineComponent({
  name: "AttachmentSelectorModal",
  props: {
    max: {
      type: Number,
      default: undefined,
    },
    accepts: {
      type: Array,
      default: () => [],
    },
  },
  emits: ["select", "close"],
  template:
    '<div data-testid="attachment-selector-modal" :data-max="max ?? \'unset\'" />',
});

const AttachmentPreview = defineComponent({
  name: "AttachmentPreview",
  props: {
    url: {
      type: String,
      default: "",
    },
  },
  template: "<div />",
});

async function settle() {
  await nextTick();
  await nextTick();
}

function getMenuItems() {
  return Array.from(
    document.body.querySelectorAll<HTMLElement>("[role='menuitem']")
  );
}

function findSelectItem() {
  return getMenuItems().find((element) =>
    element.textContent?.includes("core.formkit.attachment.operations.select")
  );
}

async function clickSelectItem() {
  const item = findSelectItem();

  expect(item).toBeTruthy();

  item?.dispatchEvent(new MouseEvent("click", { bubbles: true }));
  await settle();
}

function mountInput(value: string[] = []) {
  const input = vi.fn();

  const wrapper = mount(AttachmentInput, {
    attachTo: document.body,
    props: {
      context: {
        _value: value,
        multiple: true,
        width: "96px",
        aspectRatio: "1 / 1",
        accepts: ["image/*"],
        node: {
          input,
        },
      } as unknown as FormKitFrameworkContext,
    },
    global: {
      stubs: {
        AttachmentFileTypeIcon: true,
        AttachmentPreview,
        AttachmentSelectorModal,
        CustomLinkDropdownItem: true,
        FormKit: true,
      },
      mocks: {
        $t: (key: string) => key,
      },
    },
  });

  return { wrapper, input };
}

describe("AttachmentInput", () => {
  beforeEach(() => {
    utils.permission.setUserPermissions([
      "*",
      "system:attachments:view",
      "system:attachments:manage",
    ]);
    vi.stubGlobal("ResizeObserver", ResizeObserverMock);
  });

  afterEach(() => {
    document.body.innerHTML = "";
    vi.unstubAllGlobals();
  });

  it("keeps the attachment selector open after choosing it from the add menu", async () => {
    const { wrapper } = mountInput();

    await wrapper.get("button.border-dashed").trigger("click");
    await settle();

    await clickSelectItem();

    const modal = document.body.querySelector(
      "[data-testid='attachment-selector-modal']"
    );

    expect(modal).not.toBeNull();
    expect(modal?.getAttribute("data-max")).toBe("unset");

    wrapper.unmount();
  });

  it("keeps the attachment selector open after choosing it from an item menu", async () => {
    const { wrapper } = mountInput(["https://example.com/a.png"]);

    await wrapper.get("[data-draggable='true'] button").trigger("click");
    await settle();

    await clickSelectItem();

    const modal = document.body.querySelector(
      "[data-testid='attachment-selector-modal']"
    );

    expect(modal).not.toBeNull();
    expect(modal?.getAttribute("data-max")).toBe("1");

    wrapper.unmount();
  });
});
