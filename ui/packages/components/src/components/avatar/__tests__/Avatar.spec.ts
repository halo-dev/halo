import { mount } from "@vue/test-utils";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
import { h, nextTick } from "vue";
import { VAvatar, VAvatarGroup } from "..";

class MockImage {
  static instances: MockImage[] = [];

  complete = false;
  naturalWidth = 0;
  referrerPolicy = "";
  crossOrigin: string | null = null;
  private source = "";

  private listeners = new Map<string, Set<EventListener>>();

  constructor() {
    MockImage.instances.push(this);
  }

  get src() {
    return this.source;
  }

  set src(value: string) {
    if (this.source !== value) {
      this.complete = false;
      this.naturalWidth = 0;
    }

    this.source = value;
  }

  addEventListener(type: string, listener: EventListener) {
    const listeners = this.listeners.get(type) ?? new Set<EventListener>();
    listeners.add(listener);
    this.listeners.set(type, listeners);
  }

  removeEventListener(type: string, listener: EventListener) {
    this.listeners.get(type)?.delete(listener);
  }

  emit(type: "load" | "error") {
    if (type === "load") {
      this.complete = true;
      this.naturalWidth = 1;
    }

    this.listeners.get(type)?.forEach((listener) => listener(new Event(type)));
  }
}

function lastImage() {
  const image = MockImage.instances.at(-1);

  if (!image) {
    throw new Error("Expected the avatar to preload an image");
  }

  return image;
}

function mountAvatar(props: Record<string, unknown>) {
  return mount(VAvatar, {
    props,
    attachTo: document.body,
  });
}

// Reka's loading status changes run through watchers and need a tick to settle.
async function settle() {
  await nextTick();
  await nextTick();
}

beforeEach(() => {
  MockImage.instances = [];
  vi.stubGlobal("Image", MockImage);
});

afterEach(() => {
  document.body.innerHTML = "";
  vi.unstubAllGlobals();
});

describe("Avatar", () => {
  it("shows the image only after it loads", async () => {
    const wrapper = mountAvatar({ src: "/avatar.png", alt: "Halo Admin" });
    await settle();

    const image = wrapper.get("img");

    expect(wrapper.get(".avatar-fallback").exists()).toBe(true);
    expect(wrapper.get(".avatar-loading").exists()).toBe(true);
    expect(image.attributes("src")).toBe("/avatar.png");
    expect(image.attributes("alt")).toBe("Halo Admin");
    expect(image.isVisible()).toBe(false);

    lastImage().emit("load");
    await settle();

    expect(image.isVisible()).toBe(true);
    expect(wrapper.find(".avatar-fallback").exists()).toBe(false);
  });

  it("falls back to initials when the image fails and alt is set", async () => {
    const wrapper = mountAvatar({ src: "/missing.png", alt: "Halo Admin" });
    await settle();

    lastImage().emit("error");
    await settle();

    expect(wrapper.get(".avatar-placeholder").text()).toBe("HA");
    expect(wrapper.find(".avatar-error").exists()).toBe(false);
    expect(wrapper.get("img").isVisible()).toBe(false);
  });

  it("shows the error icon when the image fails without alt", async () => {
    const wrapper = mountAvatar({ src: "/missing.png" });
    await settle();

    lastImage().emit("error");
    await settle();

    expect(wrapper.find(".avatar-placeholder").exists()).toBe(false);
    expect(wrapper.get(".avatar-error").exists()).toBe(true);
  });

  it("falls back immediately when src is empty", async () => {
    const wrapper = mountAvatar({ src: "", alt: "Halo" });
    await settle();

    expect(wrapper.find("img").exists()).toBe(false);
    expect(wrapper.find(".avatar-loading").exists()).toBe(false);
    expect(wrapper.get(".avatar-placeholder").text()).toBe("H");
    expect(MockImage.instances).toHaveLength(0);
  });

  it("applies the default size and shape", async () => {
    const wrapper = mountAvatar({ alt: "Halo" });
    await settle();

    expect(wrapper.get(".avatar-wrapper").classes()).toEqual(
      expect.arrayContaining(["avatar-square", "avatar-md"])
    );
  });

  it("applies size, shape and dimension props", async () => {
    const wrapper = mountAvatar({
      alt: "Halo",
      size: "lg",
      circle: true,
      width: "48px",
      height: "40px",
    });
    await settle();

    const root = wrapper.get(".avatar-wrapper");

    expect(root.classes()).toEqual(
      expect.arrayContaining(["avatar-circle", "avatar-lg"])
    );
    expect(root.element.style.width).toBe("48px");
    expect(root.element.style.height).toBe("40px");
  });

  it("inherits size, shape and dimensions from AvatarGroup", async () => {
    const wrapper = mount(VAvatarGroup, {
      props: {
        size: "xs",
        circle: true,
        width: "24px",
        height: "24px",
      },
      slots: {
        default: () => h(VAvatar, { alt: "Halo" }),
      },
      attachTo: document.body,
    });
    await settle();

    const avatar = wrapper.get(".avatar-wrapper");

    expect(avatar.classes()).toEqual(
      expect.arrayContaining(["avatar-circle", "avatar-xs"])
    );
    expect(avatar.element.style.width).toBe("24px");
    expect(avatar.element.style.height).toBe("24px");
  });

  it("lets child avatars override AvatarGroup configuration", async () => {
    const wrapper = mount(VAvatarGroup, {
      props: {
        size: "xs",
        circle: true,
        width: "24px",
        height: "24px",
      },
      slots: {
        default: () => [
          h(VAvatar, { alt: "Inherited" }),
          h(VAvatar, {
            alt: "Custom",
            size: "lg",
            circle: false,
            width: "48px",
            height: "40px",
          }),
        ],
      },
      attachTo: document.body,
    });
    await settle();

    const avatars = wrapper.findAll(".avatar-wrapper");
    expect(avatars).toHaveLength(2);
    expect(avatars[0].classes()).toEqual(
      expect.arrayContaining(["avatar-circle", "avatar-xs"])
    );
    expect(avatars[0].element.style.width).toBe("24px");
    expect(avatars[0].element.style.height).toBe("24px");
    expect(avatars[1].classes()).toEqual(
      expect.arrayContaining(["avatar-square", "avatar-lg"])
    );
    expect(avatars[1].classes()).not.toContain("avatar-xs");
    expect(avatars[1].element.style.width).toBe("48px");
    expect(avatars[1].element.style.height).toBe("40px");
  });

  it("keeps child configuration when AvatarGroup props are omitted", async () => {
    const wrapper = mount(VAvatarGroup, {
      slots: {
        default: () =>
          h(VAvatar, {
            alt: "Halo",
            size: "lg",
            circle: true,
            width: "48px",
            height: "40px",
          }),
      },
      attachTo: document.body,
    });
    await settle();

    const avatar = wrapper.get(".avatar-wrapper");
    expect(avatar.classes()).toEqual(
      expect.arrayContaining(["avatar-circle", "avatar-lg"])
    );
    expect(avatar.element.style.width).toBe("48px");
    expect(avatar.element.style.height).toBe("40px");
  });

  it("falls back to avatar defaults when neither child nor group sets them", async () => {
    const wrapper = mount(VAvatarGroup, {
      slots: {
        default: () => h(VAvatar, { alt: "Halo" }),
      },
      attachTo: document.body,
    });
    await settle();

    const avatar = wrapper.get(".avatar-wrapper");
    expect(avatar.classes()).toEqual(
      expect.arrayContaining(["avatar-square", "avatar-md"])
    );
  });

  it("resets the loading state when src changes and when it is cleared", async () => {
    const wrapper = mountAvatar({ src: "/one.png", alt: "Halo" });
    await settle();

    lastImage().emit("load");
    await settle();

    expect(wrapper.get("img").isVisible()).toBe(true);

    await wrapper.setProps({ src: "/two.png" });
    await settle();

    expect(wrapper.get(".avatar-loading").exists()).toBe(true);
    expect(wrapper.get("img").attributes("src")).toBe("/two.png");
    expect(wrapper.get("img").isVisible()).toBe(false);

    lastImage().emit("load");
    await settle();

    expect(wrapper.get("img").isVisible()).toBe(true);

    await wrapper.setProps({ src: "" });
    await settle();

    expect(wrapper.find("img").exists()).toBe(false);
    expect(wrapper.get(".avatar-placeholder").text()).toBe("H");
  });

  it("keeps root attributes and listeners when src presence changes", async () => {
    const onClick = vi.fn();
    const wrapper = mount(VAvatar, {
      props: { src: "/avatar.png", alt: "Halo" },
      attrs: {
        class: "custom-avatar",
        "data-testid": "avatar",
        onClick,
      },
      attachTo: document.body,
    });
    await settle();

    expect(wrapper.get(".avatar-wrapper").classes()).toContain("custom-avatar");
    expect(wrapper.get(".avatar-wrapper").attributes("data-testid")).toBe(
      "avatar"
    );

    await wrapper.setProps({ src: "" });
    await settle();

    const root = wrapper.get(".avatar-wrapper");

    expect(root.classes()).toContain("custom-avatar");
    expect(root.attributes("data-testid")).toBe("avatar");

    await root.trigger("click");
    expect(onClick).toHaveBeenCalledTimes(1);
  });
});
