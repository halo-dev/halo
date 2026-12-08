import { enableAutoUnmount, mount } from "@vue/test-utils";
import { afterEach, describe, expect, it, vi } from "vite-plus/test";
import { defineComponent, h, nextTick, ref, type Ref } from "vue";
import { useSectionScrollSpy } from "../composables/use-section-scroll-spy";

enableAutoUnmount(afterEach);

afterEach(() => {
  vi.restoreAllMocks();
});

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

function createElements(entries: [string, number][]) {
  const elements: Record<string, HTMLElement> = {};
  for (const [id, top] of entries) {
    const element = document.createElement("div");
    element.getBoundingClientRect = () => rect(top);
    element.scrollIntoView = vi.fn();
    elements[id] = element;
  }
  return elements;
}

function mountSpy(ids: Ref<string[]>, elements: Record<string, HTMLElement>) {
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
  return () => spy!;
}

describe("useSectionScrollSpy", () => {
  it("re-syncs the active section when the ids change while locked", async () => {
    const elements = createElements([
      ["a", -10],
      ["b", 100],
    ]);
    const ids = ref(["a", "b"]);
    const spy = mountSpy(ids, elements);

    await nextTick();
    expect(spy().activeId.value).toBe("a");

    spy().scrollTo("b");
    expect(spy().activeId.value).toBe("b");

    // A search filters the clicked section out while the scroll is locked.
    ids.value = ["a"];
    await nextTick();

    window.dispatchEvent(new Event("scrollend"));
    await nextTick();

    expect(spy().activeId.value).toBe("a");
  });

  it("keeps the clicked section active when the page cannot scroll further", async () => {
    const elements = createElements([
      ["a", 0],
      ["b", 100],
      ["c", 200],
    ]);

    // A tall viewport already at the bottom of the document: scrolling to a
    // section near the end cannot bring its top to the viewport top.
    vi.spyOn(window, "scrollY", "get").mockReturnValue(500);
    vi.spyOn(window, "innerHeight", "get").mockReturnValue(800);
    vi.spyOn(document.documentElement, "scrollHeight", "get").mockReturnValue(
      1000
    );

    const ids = ref(["a", "b", "c"]);
    const spy = mountSpy(ids, elements);

    await nextTick();
    expect(spy().activeId.value).toBe("c");

    spy().scrollTo("b");
    expect(spy().activeId.value).toBe("b");

    window.dispatchEvent(new Event("scrollend"));
    await nextTick();

    expect(spy().activeId.value).toBe("b");
  });
});
