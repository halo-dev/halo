import { mount } from "@vue/test-utils";
import { describe, expect, it } from "vite-plus/test";
import { VFilterTabs } from "..";
import type { FilterTabItem } from "../types";

const items: FilterTabItem[] = [
  { label: "All", value: "all", count: 12 },
  { label: "Published", value: "published", count: 8 },
  { label: "Draft", value: "draft", count: 3 },
  { label: "Scheduled", value: "scheduled", count: 1, disabled: true },
];

describe("FilterTabs", () => {
  it("renders labels, counts and the selected state", () => {
    const wrapper = mount(VFilterTabs, {
      props: {
        items,
        modelValue: "published",
        label: "Status",
      },
    });

    const buttons = wrapper.findAll("button");

    expect(wrapper.attributes("aria-label")).toBe("Status");
    expect(buttons).toHaveLength(4);
    expect(buttons[0].text()).toContain("All");
    expect(buttons[0].text()).toContain("12");
    expect(buttons[1].attributes("aria-pressed")).toBe("true");
    expect(buttons[0].attributes("aria-pressed")).toBe("false");
    expect(buttons[3].attributes("disabled")).toBeDefined();
  });

  it("emits the value of the clicked tab", async () => {
    const wrapper = mount(VFilterTabs, {
      props: {
        items,
        modelValue: "all",
      },
    });

    await wrapper.findAll("button")[1].trigger("click");

    expect(wrapper.emitted("update:modelValue")).toEqual([["published"]]);
  });

  it("does not emit when the active or a disabled tab is clicked", async () => {
    const wrapper = mount(VFilterTabs, {
      props: {
        items,
        modelValue: "all",
      },
    });

    await wrapper.findAll("button")[0].trigger("click");
    await wrapper.findAll("button")[3].trigger("click");

    expect(wrapper.emitted("update:modelValue")).toBeUndefined();
  });
});
