import { enableAutoUnmount, mount } from "@vue/test-utils";
import { afterEach, describe, expect, it, vi } from "vite-plus/test";
import { defineComponent, h, nextTick } from "vue";
import SettingSectionCard from "../components/SettingSectionCard.vue";

enableAutoUnmount(afterEach);

const Icon = defineComponent({ render: () => h("i") });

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

describe("SettingSectionCard", () => {
  it("lifts the editing header only while it is pinned", async () => {
    const wrapper = mount(SettingSectionCard, {
      props: { title: "General", icon: Icon },
    });
    const header = wrapper.get(".card-header").element as HTMLElement;
    const headerRect = vi.spyOn(header, "getBoundingClientRect");

    // jsdom has no layout, so the header reports its own top.
    headerRect.mockReturnValue(rect(100));
    await wrapper.setProps({ editing: true });
    await nextTick();
    expect(wrapper.classes()).toContain("setting-section-card--editing");
    expect(wrapper.classes()).not.toContain("setting-section-card--stuck");

    headerRect.mockReturnValue(rect(0));
    window.dispatchEvent(new Event("scroll"));
    await nextTick();
    expect(wrapper.classes()).toContain("setting-section-card--stuck");

    // Once the card's bottom pushes the header out, it is no longer pinned.
    headerRect.mockReturnValue(rect(-20));
    window.dispatchEvent(new Event("scroll"));
    await nextTick();
    expect(wrapper.classes()).not.toContain("setting-section-card--stuck");
  });
});
