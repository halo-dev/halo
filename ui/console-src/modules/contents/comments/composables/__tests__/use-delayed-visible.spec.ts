import { flushPromises, mount } from "@vue/test-utils";
import { afterEach, expect, it, vi } from "vite-plus/test";
import { defineComponent, h, ref } from "vue";
import { useDelayedVisible } from "../use-delayed-visible";

const mocks = vi.hoisted(() => ({
  callback: undefined as IntersectionObserverCallback | undefined,
  observe: vi.fn(),
  disconnect: vi.fn(),
}));

vi.stubGlobal(
  "IntersectionObserver",
  class {
    constructor(callback: IntersectionObserverCallback) {
      mocks.callback = callback;
    }
    observe = mocks.observe;
    disconnect = mocks.disconnect;
    unobserve = vi.fn();
    takeRecords = () => [];
    root = null;
    rootMargin = "";
    thresholds = [];
  }
);

afterEach(() => {
  mocks.callback = undefined;
  mocks.observe.mockClear();
  mocks.disconnect.mockClear();
});

it("becomes visible only after the target intersects", async () => {
  const wrapper = mount(
    defineComponent({
      setup() {
        const target = ref<HTMLElement>();
        const visible = useDelayedVisible(target);

        return () =>
          h("div", {
            ref: target,
            "data-visible": String(visible.value),
          });
      },
    })
  );

  try {
    await flushPromises();
    expect(wrapper.get("div").attributes("data-visible")).toBe("false");

    mocks.callback?.(
      [
        {
          isIntersecting: true,
          target: wrapper.get("div").element,
        } as IntersectionObserverEntry,
      ],
      {} as IntersectionObserver
    );
    await flushPromises();

    expect(wrapper.get("div").attributes("data-visible")).toBe("true");
  } finally {
    wrapper.unmount();
  }
});
