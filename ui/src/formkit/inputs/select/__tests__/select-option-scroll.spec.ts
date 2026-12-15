import { mount } from "@vue/test-utils";
import { ComboboxRoot } from "reka-ui";
import { describe, expect, it } from "vite-plus/test";
import { h } from "vue";
import SelectOption from "../SelectOption.vue";

const viewportSelector = "[data-reka-scroll-area-viewport]";

function mountSelectOption() {
  const wrapper = mount(ComboboxRoot, {
    slots: {
      default: () =>
        h(SelectOption, {
          options: [{ label: "Option 1", value: "1" }],
          multiple: false,
          maxCount: NaN,
          nextLoading: false,
        }),
    },
  });
  return {
    wrapper,
    element: wrapper.get(viewportSelector).element as HTMLElement,
  };
}

describe("select option scrolling", () => {
  it("loads more as soon as a fast scroll reaches the bottom", () => {
    const { wrapper, element } = mountSelectOption();
    Object.defineProperties(element, {
      clientHeight: { value: 100 },
      scrollHeight: { value: 500 },
    });

    element.scrollTop = 400;
    element.dispatchEvent(new Event("scroll"));
    element.scrollTop = 100;
    element.dispatchEvent(new Event("scroll"));

    expect(
      wrapper.findComponent(SelectOption).emitted("loadMore")
    ).toBeDefined();
    wrapper.unmount();
  });

  it("does not load more at or below halfway", () => {
    const { wrapper, element } = mountSelectOption();
    Object.defineProperties(element, {
      clientHeight: { value: 100 },
      scrollHeight: { value: 500 },
    });

    element.scrollTop = 200;
    element.dispatchEvent(new Event("scroll"));

    expect(
      wrapper.findComponent(SelectOption).emitted("loadMore")
    ).toBeUndefined();
    wrapper.unmount();
  });

  it("does not load more when options do not overflow", () => {
    const { wrapper, element } = mountSelectOption();
    Object.defineProperties(element, {
      clientHeight: { value: 100 },
      scrollHeight: { value: 100 },
    });

    element.scrollTop = 50;
    element.dispatchEvent(new Event("scroll"));

    expect(
      wrapper.findComponent(SelectOption).emitted("loadMore")
    ).toBeUndefined();
    wrapper.unmount();
  });
});
