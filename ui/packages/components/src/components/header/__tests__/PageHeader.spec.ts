import { enableAutoUnmount, mount } from "@vue/test-utils";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
import { h, nextTick } from "vue";
import { setComponentsLocale } from "../../../locales";
import { VPageHeader } from "../index";

enableAutoUnmount(afterEach);

function setWindowScrollY(value: number, target: Window = window) {
  Object.defineProperty(target, "scrollY", {
    configurable: true,
    value,
  });
}

function rectWithTop(top: number) {
  return {
    x: 0,
    y: top,
    top,
    left: 0,
    right: 100,
    bottom: top + 56,
    width: 100,
    height: 56,
    toJSON: () => ({}),
  } as DOMRect;
}

beforeEach(() => {
  setComponentsLocale("en");
  setWindowScrollY(0);
});

afterEach(() => {
  setComponentsLocale("en");
  setWindowScrollY(0);
  vi.restoreAllMocks();
});

describe("PageHeader", () => {
  it("renders the title as the top-level heading", () => {
    const wrapper = mount(VPageHeader, {
      props: { title: "Posts" },
    });

    expect(wrapper.element.tagName).toBe("HEADER");
    expect(wrapper.get("h1.page-header__title").text()).toBe("Posts");
    expect(wrapper.get("h1").attributes("title")).toBe("Posts");
  });

  it("renders the subtitle, icon and actions", () => {
    const wrapper = mount(VPageHeader, {
      props: { title: "Posts", subtitle: "128 items" },
      slots: {
        icon: () => h("span", { class: "my-icon" }),
        actions: () => h("button", { class: "my-action" }, "New"),
      },
    });

    expect(wrapper.get(".page-header__subtitle").text()).toBe("128 items");
    expect(wrapper.get(".page-header__icon").attributes("aria-hidden")).toBe(
      "true"
    );
    expect(wrapper.get(".my-icon").exists()).toBe(true);
    expect(wrapper.get(".page-header__actions").attributes("aria-label")).toBe(
      "Page actions"
    );
    expect(wrapper.get(".my-action").text()).toBe("New");
  });

  it("does not render an empty actions row", () => {
    const wrapper = mount(VPageHeader, {
      props: { title: "Posts" },
    });

    expect(wrapper.find(".page-header__actions").exists()).toBe(false);
  });

  it("renders a center slot between the title and actions", () => {
    const wrapper = mount(VPageHeader, {
      props: { title: "Posts" },
      slots: {
        center: () => h("div", { class: "my-center" }, "Center"),
        actions: () => h("button", { class: "my-action" }, "New"),
      },
    });

    expect(wrapper.classes()).toContain("page-header--has-center");
    expect(wrapper.get(".page-header__center .my-center").text()).toBe(
      "Center"
    );
  });

  it("shows skeletons and disables the actions while loading", () => {
    const wrapper = mount(VPageHeader, {
      props: { title: "Posts", subtitle: "128 items", loading: true },
      slots: {
        actions: () => h("button", { class: "my-action" }, "New"),
      },
    });

    expect(wrapper.attributes("aria-busy")).toBe("true");
    expect(wrapper.findAll(".page-header__skeleton")).toHaveLength(2);
    expect(wrapper.findAll(".skeleton--shimmer")).toHaveLength(2);
    expect(wrapper.find(".page-header__title").exists()).toBe(false);
    expect(
      wrapper.get(".page-header__actions").attributes("inert")
    ).toBeDefined();
  });

  it("implies a border when sticky and tracks the stuck state on window scroll", async () => {
    const wrapper = mount(VPageHeader, {
      props: { title: "Posts", sticky: true },
    });

    expect(wrapper.classes()).toContain("page-header--sticky");
    expect(wrapper.classes()).toContain("page-header--bordered");
    expect(wrapper.classes()).not.toContain("page-header--stuck");

    const rect = vi
      .spyOn(wrapper.element, "getBoundingClientRect")
      .mockReturnValue(rectWithTop(12));
    setWindowScrollY(24);
    window.dispatchEvent(new Event("scroll"));
    await nextTick();

    expect(wrapper.classes()).not.toContain("page-header--stuck");

    rect.mockReturnValue(rectWithTop(0));
    window.dispatchEvent(new Event("scroll"));
    await nextTick();

    expect(wrapper.classes()).toContain("page-header--stuck");

    setWindowScrollY(0);
    window.dispatchEvent(new Event("scroll"));
    await nextTick();

    expect(wrapper.classes()).not.toContain("page-header--stuck");
  });

  it("tracks the nearest scrollable ancestor container", async () => {
    setWindowScrollY(24);
    const container = document.createElement("div");
    container.style.overflowY = "auto";
    const content = document.createElement("div");
    container.append(content);
    document.body.append(container);

    const wrapper = mount(VPageHeader, {
      props: { title: "Posts", sticky: true },
      attachTo: content,
    });

    try {
      const containerRect = vi
        .spyOn(container, "getBoundingClientRect")
        .mockReturnValue(rectWithTop(100));
      const headerRect = vi
        .spyOn(wrapper.element, "getBoundingClientRect")
        .mockReturnValue(rectWithTop(120));
      Object.defineProperty(container, "scrollTop", {
        configurable: true,
        writable: true,
        value: 20,
      });

      container.dispatchEvent(new Event("scroll"));
      await nextTick();

      expect(wrapper.classes()).not.toContain("page-header--stuck");

      container.scrollTop = 80;
      headerRect.mockReturnValue(rectWithTop(100));
      container.dispatchEvent(new Event("scroll"));
      await nextTick();

      expect(wrapper.classes()).toContain("page-header--stuck");

      container.scrollTop = 0;
      headerRect.mockReturnValue(rectWithTop(120));
      container.dispatchEvent(new Event("scroll"));
      await nextTick();

      expect(wrapper.classes()).not.toContain("page-header--stuck");
      expect(containerRect).toHaveBeenCalled();
    } finally {
      wrapper.unmount();
      container.remove();
    }
  });

  it("tracks a body scroll container when html overflow is not visible", async () => {
    const { body, documentElement } = document;
    const previousBodyOverflow = body.style.overflowY;
    const previousHtmlOverflow = documentElement.style.overflowY;
    const previousBodyScrollTop = Object.getOwnPropertyDescriptor(
      body,
      "scrollTop"
    );

    documentElement.style.overflowY = "hidden";
    body.style.overflowY = "auto";
    const wrapper = mount(VPageHeader, {
      props: { title: "Posts", sticky: true },
      attachTo: body,
    });

    try {
      vi.spyOn(body, "getBoundingClientRect").mockReturnValue(rectWithTop(40));
      vi.spyOn(wrapper.element, "getBoundingClientRect").mockReturnValue(
        rectWithTop(40)
      );
      Object.defineProperty(body, "scrollTop", {
        configurable: true,
        writable: true,
        value: 80,
      });

      body.dispatchEvent(new Event("scroll"));
      await nextTick();

      expect(wrapper.classes()).toContain("page-header--stuck");
    } finally {
      wrapper.unmount();
      documentElement.style.overflowY = previousHtmlOverflow;
      body.style.overflowY = previousBodyOverflow;
      if (previousBodyScrollTop) {
        Object.defineProperty(body, "scrollTop", previousBodyScrollTop);
      } else {
        delete (body as unknown as { scrollTop?: number }).scrollTop;
      }
    }
  });

  it("tracks scrolling in the element's own document window", async () => {
    const iframe = document.createElement("iframe");
    document.body.append(iframe);
    const frameWindow = iframe.contentWindow;
    const frameDocument = iframe.contentDocument;

    if (!frameWindow || !frameDocument) {
      iframe.remove();
      throw new Error("Expected the test iframe to provide a document window");
    }

    try {
      setWindowScrollY(24, frameWindow);
      const wrapper = mount(VPageHeader, {
        props: { title: "Posts", sticky: true },
        attachTo: frameDocument.body,
      });

      try {
        frameWindow.dispatchEvent(new frameWindow.Event("scroll"));
        await nextTick();

        expect(wrapper.element.ownerDocument).toBe(frameDocument);
        expect(wrapper.classes()).toContain("page-header--stuck");
      } finally {
        wrapper.unmount();
      }
    } finally {
      iframe.remove();
    }
  });

  it("starts and stops tracking when sticky is toggled", async () => {
    setWindowScrollY(24);
    const wrapper = mount(VPageHeader, {
      props: { title: "Posts", sticky: false, bordered: false },
    });

    vi.spyOn(wrapper.element, "getBoundingClientRect").mockReturnValue(
      rectWithTop(0)
    );

    expect(wrapper.classes()).not.toContain("page-header--sticky");
    expect(wrapper.classes()).not.toContain("page-header--bordered");
    expect(wrapper.classes()).not.toContain("page-header--stuck");

    await wrapper.setProps({ sticky: true });

    expect(wrapper.classes()).toContain("page-header--sticky");
    expect(wrapper.classes()).toContain("page-header--bordered");
    expect(wrapper.classes()).toContain("page-header--stuck");

    await wrapper.setProps({ sticky: false });

    expect(wrapper.classes()).not.toContain("page-header--sticky");
    expect(wrapper.classes()).not.toContain("page-header--bordered");
    expect(wrapper.classes()).not.toContain("page-header--stuck");
  });

  it("removes scroll and resize listeners on unmount", () => {
    const addEventListener = vi.spyOn(window, "addEventListener");
    const removeEventListener = vi.spyOn(window, "removeEventListener");
    const wrapper = mount(VPageHeader, {
      props: { title: "Posts", sticky: true },
    });

    const scrollAdd = addEventListener.mock.calls.find(
      ([type]) => type === "scroll"
    );
    const resizeAdd = addEventListener.mock.calls.find(
      ([type]) => type === "resize"
    );

    expect(scrollAdd?.[1]).toBeTypeOf("function");
    expect(scrollAdd?.[2]).toMatchObject({ capture: true, passive: true });
    expect(resizeAdd?.[1]).toBeTypeOf("function");
    expect(resizeAdd?.[2]).toMatchObject({ passive: true });

    wrapper.unmount();

    expect(removeEventListener).toHaveBeenCalledWith(
      "scroll",
      scrollAdd?.[1],
      true
    );
    expect(removeEventListener).toHaveBeenCalledWith("resize", resizeAdd?.[1]);
  });

  it("is bordered by default and can opt out", () => {
    const bordered = mount(VPageHeader, {
      props: { title: "Posts" },
    });
    expect(bordered.classes()).toContain("page-header--bordered");

    const plain = mount(VPageHeader, {
      props: { title: "Posts", bordered: false },
    });
    expect(plain.classes()).not.toContain("page-header--bordered");
  });

  it("allows the title to wrap when truncate is false", () => {
    const wrapper = mount(VPageHeader, {
      props: { title: "A very long title", truncate: false },
    });

    expect(wrapper.classes()).toContain("page-header--wrapped");
  });

  it("renders the title, subtitle and tags slots", () => {
    const wrapper = mount(VPageHeader, {
      slots: {
        title: () => h("span", { class: "custom-title" }, "Rich title"),
        subtitle: () =>
          h("span", { class: "custom-subtitle" }, "Rich subtitle"),
        tags: () => h("span", { class: "custom-tag" }, "Active"),
      },
    });

    expect(wrapper.get("h1 .custom-title").text()).toBe("Rich title");
    expect(wrapper.get(".custom-subtitle").text()).toBe("Rich subtitle");
    expect(wrapper.get(".page-header__tags .custom-tag").text()).toBe("Active");
    expect(wrapper.get("h1").attributes("title")).toBeUndefined();
  });

  it("keeps consumer classes on the root element", () => {
    const wrapper = mount(VPageHeader, {
      props: { title: "Posts" },
      attrs: { class: "border-b" },
    });

    expect(wrapper.classes()).toContain("page-header");
    expect(wrapper.classes()).toContain("border-b");
  });
});
