import { mount } from "@vue/test-utils";
import { afterEach, describe, expect, it, vi } from "vite-plus/test";
import { markRaw, nextTick } from "vue";
import { IconComputer } from "../../../icons/icons";
import { setComponentsLocale } from "../../../locales";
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
    size: "xs" | "sm" | "md";
    itemAlign: "start" | "center" | "end";
    trackPadding: number;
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

function mockControlOffsets(
  orientation: "horizontal" | "vertical" = "horizontal"
) {
  const size = {
    width: orientation === "horizontal" ? 64 : 196,
    height: 32,
  };
  const getIndex = (element: HTMLElement) => {
    const parent = element.parentElement;

    if (!parent?.classList.contains("segmented-control")) {
      return -1;
    }

    return Array.from(parent.querySelectorAll('[role="radio"]')).indexOf(
      element
    );
  };

  vi.spyOn(HTMLElement.prototype, "offsetLeft", "get").mockImplementation(
    function (this: HTMLElement) {
      const index = getIndex(this);

      if (index < 0) {
        return 0;
      }

      return orientation === "horizontal" ? 2 + index * 66 : 2;
    }
  );
  vi.spyOn(HTMLElement.prototype, "offsetTop", "get").mockImplementation(
    function (this: HTMLElement) {
      const index = getIndex(this);

      if (index < 0) {
        return 0;
      }

      return orientation === "horizontal" ? 2 : 2 + index * 34;
    }
  );
  vi.spyOn(HTMLElement.prototype, "offsetWidth", "get").mockImplementation(
    function (this: HTMLElement) {
      return getIndex(this) < 0 ? 0 : size.width;
    }
  );
  vi.spyOn(HTMLElement.prototype, "offsetHeight", "get").mockImplementation(
    function (this: HTMLElement) {
      return getIndex(this) < 0 ? 0 : size.height;
    }
  );

  return size;
}

describe("SegmentedControl", () => {
  afterEach(() => {
    setComponentsLocale("en");
    vi.restoreAllMocks();
  });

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

  it("renders optional badges next to the labels", () => {
    const wrapper = mountControl({
      options: [
        { value: "all", label: "全部", badge: 12_345 },
        { value: "scheduled", label: "计划发布", badge: 9_999 },
        { value: "published", label: "已发布", badge: 0 },
        { value: "draft", label: "草稿", badge: "New" },
        { value: "archived", label: "已归档", badge: "" },
      ],
    });
    const badges = wrapper.findAll(".segmented-control-item-badge");

    expect(badges).toHaveLength(4);
    expect(badges[0].text()).toBe("12.3K");
    expect(badges[1].text()).toBe("9,999");
    expect(badges[2].text()).toBe("0");
    expect(badges[3].text()).toBe("New");
    expect(badges[0].attributes("aria-hidden")).toBe("true");

    wrapper.unmount();
  });

  it("formats numeric badges with the components locale", () => {
    setComponentsLocale("zh-CN");

    const wrapper = mountControl({
      options: [{ value: "all", label: "全部", badge: 12_345 }],
    });

    expect(wrapper.get(".segmented-control-item-badge").text()).toBe("1.2万");

    wrapper.unmount();
  });

  it("exposes the complete numeric badge value as a tooltip when abbreviated", () => {
    const wrapper = mountControl({
      options: [{ value: "all", label: "全部", badge: 12_345 }],
    });
    const radio = wrapper.get('[role="radio"]');
    const element = radio.element as HTMLElement & {
      $_popper?: { options: { content?: unknown } };
    };

    expect(radio.attributes("aria-label")).toBeUndefined();
    expect(radio.classes()).toContain("v-popper--has-tooltip");
    expect(element.$_popper?.options.content).toBe("12,345");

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

  it("positions the sliding indicator on the selected option", async () => {
    mockControlOffsets();
    const wrapper = mountControl();
    await nextTick();
    await nextTick();

    const indicator = wrapper.get(".segmented-control-indicator")
      .element as HTMLElement;

    expect(indicator.getAttribute("aria-hidden")).toBe("true");
    expect(indicator.style.width).toBe("64px");
    expect(indicator.style.height).toBe("32px");
    expect(indicator.style.transform).toContain("2px, 2px");

    await wrapper.setProps({ modelValue: "published" });
    await nextTick();
    await nextTick();

    expect(indicator.style.transform).toContain("68px, 2px");
    wrapper.unmount();
  });

  it("positions the sliding indicator in vertical orientation", async () => {
    mockControlOffsets("vertical");
    const wrapper = mountControl({ orientation: "vertical" });
    await nextTick();
    await nextTick();

    const indicator = wrapper.get(".segmented-control-indicator")
      .element as HTMLElement;

    expect(indicator.style.width).toBe("196px");
    expect(indicator.style.transform).toContain("2px, 2px");

    await wrapper.setProps({ modelValue: "draft" });
    await nextTick();
    await nextTick();

    expect(indicator.style.transform).toContain("2px, 70px");
    wrapper.unmount();
  });

  it("waits for a non-zero layout box before showing the indicator", async () => {
    const size = mockControlOffsets();
    size.width = 0;
    size.height = 0;

    const wrapper = mountControl();
    await nextTick();
    await nextTick();

    const indicator = wrapper.get(".segmented-control-indicator")
      .element as HTMLElement;

    expect(indicator.style.opacity).toBe("0");

    size.width = 64;
    size.height = 32;

    await wrapper.setProps({ modelValue: "published" });
    await nextTick();
    await nextTick();

    expect(indicator.style.opacity).toBe("1");
    expect(indicator.style.width).toBe("64px");
    expect(indicator.style.height).toBe("32px");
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

    const extraSmall = mountControl({ size: "xs" });
    expect(extraSmall.classes()).toContain("segmented-control-xs");
    extraSmall.unmount();
  });

  it("applies a custom track padding through a CSS variable", () => {
    const wrapper = mountControl({ trackPadding: 6 });

    expect(wrapper.get('[role="radiogroup"]').attributes("style")).toContain(
      "--v-segmented-control-track-padding: 6px"
    );

    wrapper.unmount();
  });

  it("falls back to the size-specific track padding by default", () => {
    const wrapper = mountControl();
    const style = wrapper.get('[role="radiogroup"]').attributes("style") ?? "";

    expect(style).not.toContain("--v-segmented-control-track-padding");

    wrapper.unmount();
  });

  it("clamps a negative track padding to zero", () => {
    const wrapper = mountControl({ trackPadding: -4 });

    expect(wrapper.get('[role="radiogroup"]').attributes("style")).toContain(
      "--v-segmented-control-track-padding: 0px"
    );

    wrapper.unmount();
  });

  it("aligns item content based on orientation and itemAlign", () => {
    const horizontal = mountControl();
    expect(horizontal.classes()).toContain(
      "segmented-control-item-align-center"
    );
    horizontal.unmount();

    const vertical = mountControl({ orientation: "vertical" });
    expect(vertical.classes()).toContain("segmented-control-item-align-start");
    vertical.unmount();

    const centered = mountControl({
      orientation: "vertical",
      itemAlign: "center",
    });
    expect(centered.classes()).toContain("segmented-control-item-align-center");
    centered.unmount();

    const end = mountControl({ itemAlign: "end" });
    expect(end.classes()).toContain("segmented-control-item-align-end");
    end.unmount();
  });
});
