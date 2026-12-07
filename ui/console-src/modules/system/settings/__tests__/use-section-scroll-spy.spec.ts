import { enableAutoUnmount, mount } from "@vue/test-utils";
import { afterEach, describe, expect, it, vi } from "vite-plus/test";
import { defineComponent, h, nextTick, ref } from "vue";
import { useSectionScrollSpy } from "../composables/use-section-scroll-spy";

enableAutoUnmount(afterEach);

function rect(top: number) {
  return {
    top,
    bottom: top,
    left: 0,
    right: 0,
    width: 0,
    height: 0,
    x: 0,
    y: top,
    toJSON: () => ({}),
  } as DOMRect;
}

describe("useSectionScrollSpy", () => {
  it("re-syncs the active section when the ids change while locked", async () => {
    const elements: Record<string, HTMLElement> = {};
    for (const [id, top] of [
      ["a", -10],
      ["b", 100],
    ] as const) {
      const element = document.createElement("div");
      element.getBoundingClientRect = () => rect(top);
      element.scrollIntoView = vi.fn();
      elements[id] = element;
    }

    const ids = ref(["a", "b"]);
    let spy: ReturnType<typeof useSectionScrollSpy>;

    const TestComponent = defineComponent({
      setup() {
        spy = useSectionScrollSpy(() => ids.value, {
          getElement: (id) => elements[id],
          offset: 0,
        });
        return {};
      },
      render: () => h("div"),
    });

    mount(TestComponent);
    await nextTick();
    expect(spy!.activeId.value).toBe("a");

    spy!.scrollTo("b");
    expect(spy!.activeId.value).toBe("b");

    // A search filters the clicked section out while the scroll is locked.
    ids.value = ["a"];
    await nextTick();

    window.dispatchEvent(new Event("scrollend"));
    await nextTick();

    expect(spy!.activeId.value).toBe("a");
  });
});
