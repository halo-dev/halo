import { mount } from "@vue/test-utils";
import { describe, expect, it, vi } from "vite-plus/test";
import { markRaw, nextTick } from "vue";
import { IconComputer } from "../../../icons/icons";
import { VSegmentedControl } from "../index";
import type { SegmentedControlOption } from "../types";

const options: SegmentedControlOption<string>[] = [
  { value: "all", label: "全部" },
  { value: "published", label: "已发布" },
  { value: "draft", label: "草稿" },
];

function mountControl(
  props: Partial<{
    modelValue: string | number;
    options: readonly SegmentedControlOption<never>[];
    orientation: "horizontal" | "vertical";
    size: "md" | "sm";
    block: boolean;
    disabled: boolean;
    ariaLabel: string;
  }> = {}
) {
  return mount(VSegmentedControl, {
    attachTo: document.body,
    props: {
      modelValue: "all",
      options,
      ariaLabel: "内容状态",
      ...props,
    },
  });
}

describe("SegmentedControl", () => {
  it("renders a radiogroup with radio options", () => {
    const wrapper = mountControl();
    const group = wrapper.get('[role="radiogroup"]');
    const radios = wrapper.findAll('[role="radio"]');

    expect(group.attributes("aria-label")).toBe("内容状态");
    expect(group.attributes("aria-orientation")).toBe("horizontal");
    expect(radios).toHaveLength(3);
    expect(radios[0].attributes("aria-checked")).toBe("true");
    expect(radios[1].attributes("aria-checked")).toBe("false");
    expect(radios[2].attributes("aria-checked")).toBe("false");

    wrapper.unmount();
  });

  it("emits the next value when another option is clicked", async () => {
    const wrapper = mountControl();
    const radios = wrapper.findAll('[role="radio"]');

    await radios[1].trigger("click");

    expect(wrapper.emitted("update:modelValue")).toEqual([["published"]]);
    expect(wrapper.emitted("change")).toEqual([["published"]]);
    wrapper.unmount();
  });

  it("keeps the value controlled when the parent does not update it", async () => {
    const wrapper = mountControl();
    const radios = wrapper.findAll('[role="radio"]');

    await radios[1].trigger("click");

    expect(wrapper.emitted("update:modelValue")).toEqual([["published"]]);
    expect(radios[0].attributes("aria-checked")).toBe("true");
    expect(radios[1].attributes("aria-checked")).toBe("false");
    wrapper.unmount();
  });

  it("updates the selected option when the parent updates the value", async () => {
    const wrapper = mountControl();

    await wrapper.setProps({ modelValue: "published" });
    expect(
      wrapper.findAll('[role="radio"]')[1].attributes("aria-checked")
    ).toBe("true");
    wrapper.unmount();
  });

  it("does not emit again when the selected option is clicked", async () => {
    const wrapper = mountControl();

    await wrapper.findAll('[role="radio"]')[0].trigger("click");

    expect(wrapper.emitted("update:modelValue")).toBeUndefined();
    expect(wrapper.emitted("change")).toBeUndefined();
    wrapper.unmount();
  });

  it("treats an empty string and zero as valid values", async () => {
    const empty = mountControl({
      modelValue: "",
      options: [
        { value: "", label: "全部" },
        { value: "published", label: "已发布" },
      ] as SegmentedControlOption<string>[],
    });

    expect(empty.findAll('[role="radio"]')[0].attributes("aria-checked")).toBe(
      "true"
    );
    empty.unmount();

    const zero = mountControl({
      modelValue: 0,
      options: [
        { value: 0, label: "零" },
        { value: 1, label: "一" },
      ] as SegmentedControlOption<number>[],
    });

    expect(zero.findAll('[role="radio"]')[0].attributes("aria-checked")).toBe(
      "true"
    );

    await zero.findAll('[role="radio"]')[1].trigger("click");
    expect(zero.emitted("update:modelValue")).toEqual([[1]]);
    zero.unmount();
  });

  it("does not select disabled options", async () => {
    const wrapper = mountControl({
      options: [
        { value: "all", label: "全部" },
        { value: "published", label: "已发布", disabled: true },
      ],
    });
    const radios = wrapper.findAll('[role="radio"]');

    expect(radios[1].attributes("disabled")).toBeDefined();
    await radios[1].trigger("click");

    expect(wrapper.emitted("update:modelValue")).toBeUndefined();
    wrapper.unmount();
  });

  it("disables every option when the control is disabled", async () => {
    const wrapper = mountControl({ disabled: true });
    const radios = wrapper.findAll('[role="radio"]');

    expect(wrapper.classes()).toContain("is-disabled");
    expect(
      radios.every((radio) => radio.attributes("disabled") !== undefined)
    ).toBe(true);

    await radios[1].trigger("click");
    expect(wrapper.emitted("update:modelValue")).toBeUndefined();
    wrapper.unmount();
  });

  it("moves the selection with the keyboard", async () => {
    const wrapper = mountControl();
    await nextTick();
    const radios = wrapper.findAll('[role="radio"]');

    await radios[0].trigger("keydown", { key: "ArrowRight" });
    await new Promise((resolve) => setTimeout(resolve, 0));
    await nextTick();

    expect(wrapper.emitted("update:modelValue")?.at(-1)).toEqual(["published"]);
    expect(document.activeElement).toBe(radios[1].element);
    wrapper.unmount();
  });

  it("supports vertical orientation", async () => {
    const wrapper = mountControl({ orientation: "vertical" });
    const group = wrapper.get('[role="radiogroup"]');
    const radios = wrapper.findAll('[role="radio"]');

    expect(group.attributes("aria-orientation")).toBe("vertical");
    expect(wrapper.classes()).toContain("is-vertical");

    await nextTick();
    await radios[0].trigger("keydown", { key: "ArrowDown" });
    await new Promise((resolve) => setTimeout(resolve, 0));
    await nextTick();

    expect(wrapper.emitted("update:modelValue")?.at(-1)).toEqual(["published"]);
    expect(document.activeElement).toBe(radios[1].element);
    wrapper.unmount();
  });

  it("supports icon-only options with an accessible name", () => {
    const wrapper = mountControl({
      options: [
        {
          value: "desktop",
          icon: markRaw(IconComputer),
          ariaLabel: "桌面端",
        },
      ],
    });
    const radio = wrapper.get('[role="radio"]');

    expect(radio.attributes("aria-label")).toBe("桌面端");
    expect(
      wrapper.get(".segmented-control-item-icon").attributes("aria-hidden")
    ).toBe("true");
    expect(wrapper.find(".segmented-control-item-icon svg").exists()).toBe(
      true
    );

    wrapper.unmount();
  });

  it("warns about icon-only options without an accessible name", () => {
    const warn = vi.spyOn(console, "warn").mockImplementation(() => {});
    const wrapper = mountControl({
      options: [{ value: "desktop", icon: markRaw(IconComputer) }],
    });

    expect(warn).toHaveBeenCalledWith(
      "[VSegmentedControl] An icon-only option must have an accessible name. Add `ariaLabel`."
    );

    wrapper.unmount();
    warn.mockRestore();
  });

  it("warns about duplicate option values in development", () => {
    const warn = vi.spyOn(console, "warn").mockImplementation(() => {});
    const wrapper = mountControl({
      options: [
        { value: "all", label: "全部" },
        { value: "all", label: "全部（重复）" },
      ],
    });

    expect(warn).toHaveBeenCalledWith(
      "[VSegmentedControl] Duplicate option values: all"
    );

    wrapper.unmount();
    warn.mockRestore();
  });

  it("applies the size and block classes", () => {
    const wrapper = mountControl({
      size: "sm",
      block: true,
      orientation: "vertical",
    });

    expect(wrapper.classes()).toContain("segmented-control-sm");
    expect(wrapper.classes()).toContain("is-block");
    expect(wrapper.classes()).toContain("is-vertical");

    wrapper.unmount();
  });
});
