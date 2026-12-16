import { mount } from "@vue/test-utils";
import { describe, expect, it, vi } from "vite-plus/test";
import { VTag } from "../index";

describe("Tag", () => {
  it("should render with defaults", () => {
    const tag = mount(VTag, { slots: { default: "草稿" } });

    expect(tag.classes()).toContain("tag-neutral");
    expect(tag.classes()).toContain("tag-outline");
    expect(tag.classes()).toContain("tag-md");
    expect(tag.classes()).not.toContain("tag-soft");
    expect(tag.classes()).not.toContain("tag-solid");
    expect(tag.text()).toBe("草稿");
  });

  it("should work with theme prop", () => {
    (
      [
        "default",
        "primary",
        "secondary",
        "danger",
        "success",
        "warning",
        "info",
      ] as const
    ).forEach((theme) => {
      const tag = mount(VTag, { props: { theme } });
      const expected =
        theme === "default" || theme === "secondary" ? "neutral" : theme;
      expect(tag.classes()).toContain(`tag-${expected}`);
      tag.unmount();
    });
  });

  it("should work with color prop", () => {
    (
      [
        "default",
        "primary",
        "secondary",
        "danger",
        "success",
        "warning",
        "info",
      ] as const
    ).forEach((color) => {
      const tag = mount(VTag, { props: { color } });
      const expected =
        color === "default" || color === "secondary" ? "neutral" : color;
      expect(tag.classes()).toContain(`tag-${expected}`);
      tag.unmount();
    });
  });

  it("should resolve the default variant from the color", () => {
    const neutral = mount(VTag);
    expect(neutral.classes()).toContain("tag-outline");
    expect(neutral.classes()).not.toContain("tag-solid");

    const primary = mount(VTag, { props: { color: "primary" } });
    expect(primary.classes()).toContain("tag-solid");
    expect(primary.classes()).not.toContain("tag-outline");

    const secondary = mount(VTag, { props: { color: "secondary" } });
    expect(secondary.classes()).toContain("tag-neutral");
    expect(secondary.classes()).toContain("tag-solid");
  });

  it("should prefer a semantic color over the deprecated theme prop", () => {
    const tag = mount(VTag, {
      props: { color: "danger", theme: "primary" },
    });

    expect(tag.classes()).toContain("tag-danger");
    expect(tag.classes()).not.toContain("tag-primary");
  });

  it("should work with size prop", () => {
    (["xs", "sm", "md", "lg", "xl"] as const).forEach((size) => {
      const tag = mount(VTag, { props: { size } });
      expect(tag.classes()).toContain(`tag-${size}`);
      tag.unmount();
    });
  });

  it("should work with variant and rounded props", () => {
    const tag = mount(VTag, { props: { variant: "soft", rounded: true } });

    expect(tag.classes()).toContain("tag-soft");
    expect(tag.classes()).toContain("tag-rounded");

    const outline = mount(VTag, { props: { variant: "outline" } });
    expect(outline.classes()).toContain("tag-outline");
  });

  it("should render a decorative status dot", () => {
    const tag = mount(VTag, {
      props: { dot: true, color: "success", variant: "soft" },
      slots: { default: "已发布" },
    });

    const dot = tag.find(".tag-dot-indicator");
    expect(dot.exists()).toBe(true);
    expect(dot.attributes("aria-hidden")).toBe("true");
    expect(tag.text()).toBe("已发布");
  });

  it("should ignore the soft variant for custom colors", () => {
    const tag = mount(VTag, {
      props: { variant: "soft", color: "#4CCBA0" },
    });

    expect(tag.classes()).not.toContain("tag-soft");
    expect(tag.classes()).toContain("tag-custom");
  });

  it("should not apply a semantic fallback class to custom colors", () => {
    const tag = mount(VTag, {
      props: { color: "#4CCBA0", clickable: true, checkable: true },
    });

    expect(tag.classes()).toContain("tag-custom");
    expect(tag.classes()).not.toContain("tag-neutral");
  });

  it("should support customColor and keep the legacy color overload", () => {
    const current = mount(VTag, { props: { customColor: "#4CCBA0" } });
    expect(current.element.style.getPropertyValue("--tag-custom-bg")).toBe(
      "#4CCBA0"
    );
    expect(current.classes()).toContain("tag-custom");

    const legacy = mount(VTag, { props: { color: "#FDE68A" } });
    expect(legacy.element.style.getPropertyValue("--tag-custom-bg")).toBe(
      "#FDE68A"
    );
    expect(legacy.classes()).toContain("tag-custom");
  });

  it("should render icon slots", () => {
    const tag = mount(VTag, {
      slots: {
        default: "标签",
        leftIcon: '<i class="left-icon" />',
        rightIcon: '<i class="right-icon" />',
      },
    });

    expect(tag.find(".tag-left-icon .left-icon").exists()).toBe(true);
    expect(tag.find(".tag-right-icon .right-icon").exists()).toBe(true);
    expect(tag.find(".tag-left-icon").attributes("aria-hidden")).toBe("true");
  });

  it("should apply maxWidth and styles", () => {
    const tag = mount(VTag, {
      props: { maxWidth: "240px", styles: { opacity: "0.8" } },
    });

    expect(tag.element.style.getPropertyValue("--tag-max-width")).toBe("240px");
    expect(tag.element.style.opacity).toBe("0.8");
  });

  it("should derive a readable foreground for custom colors", () => {
    const light = mount(VTag, { props: { color: "#FDE68A" } });
    expect(light.element.style.getPropertyValue("--tag-custom-bg")).toBe(
      "#FDE68A"
    );
    expect(light.element.style.getPropertyValue("--tag-custom-fg")).toBe(
      "#0e1731"
    );

    const dark = mount(VTag, { props: { color: "#312E81" } });
    expect(dark.element.style.getPropertyValue("--tag-custom-fg")).toBe(
      "#ffffff"
    );
  });

  it("should defer to contrast-color for non-hex colors", () => {
    const tag = mount(VTag, { props: { color: "rgb(0, 0, 0)" } });

    expect(tag.element.style.getPropertyValue("--tag-custom-fg")).toBe("");
  });

  it("should emit close from the close button", async () => {
    const onClick = vi.fn();
    const tag = mount(VTag, {
      props: { closable: true },
      attrs: { onClick },
    });

    expect(tag.find(".tag-close").attributes("aria-label")).toBe("Close");

    await tag.find(".tag-close").trigger("click");

    expect(tag.emitted("close")).toHaveLength(1);
    expect(onClick).not.toHaveBeenCalled();
  });

  it("should only be interactive when requested", async () => {
    const plain = mount(VTag);
    expect(plain.attributes("role")).toBeUndefined();
    expect(plain.attributes("tabindex")).toBeUndefined();
    expect(plain.classes()).not.toContain("tag-interactive");

    const clickable = mount(VTag, { props: { clickable: true } });
    expect(clickable.attributes("role")).toBe("button");
    expect(clickable.attributes("tabindex")).toBe("0");
    expect(clickable.classes()).toContain("tag-interactive");

    await clickable.trigger("click");
    expect(clickable.emitted("click")).toHaveLength(1);

    await clickable.trigger("keydown", { key: "Enter" });
    expect(clickable.emitted("click")).toHaveLength(2);
  });

  it("should ignore interactions when disabled", async () => {
    const onClick = vi.fn();
    const tag = mount(VTag, {
      props: { clickable: true, disabled: true },
      attrs: { onClick },
    });

    expect(tag.attributes("aria-disabled")).toBe("true");
    expect(tag.attributes("tabindex")).toBeUndefined();
    expect(tag.classes()).toContain("tag-disabled");

    await tag.trigger("click");

    expect(tag.emitted("click")).toBeUndefined();
    expect(onClick).not.toHaveBeenCalled();
  });

  it("should toggle checkable tags", async () => {
    const tag = mount(VTag, { props: { checkable: true } });

    expect(tag.attributes("aria-pressed")).toBe("false");

    await tag.trigger("click");

    expect(tag.emitted("update:checked")).toEqual([[true]]);
    expect(tag.emitted("change")).toEqual([[true]]);
    expect(tag.classes()).toContain("tag-checked");
    expect(tag.attributes("aria-pressed")).toBe("true");

    await tag.trigger("click");

    expect(tag.emitted("update:checked")).toEqual([[true], [false]]);
    expect(tag.classes()).not.toContain("tag-checked");
  });

  it("should support a controlled checked state", async () => {
    const tag = mount(VTag, {
      props: { checkable: true, checked: false },
    });

    await tag.trigger("click");

    expect(tag.emitted("update:checked")).toEqual([[true]]);
    expect(tag.classes()).not.toContain("tag-checked");
  });

  it("should respect defaultChecked", () => {
    const tag = mount(VTag, {
      props: { checkable: true, defaultChecked: true },
    });

    expect(tag.classes()).toContain("tag-checked");
    expect(tag.attributes("aria-pressed")).toBe("true");
  });

  it("should use the tooltip directive instead of a native title", () => {
    const tag = mount(VTag, { props: { title: "完整名称" } });

    expect(tag.attributes("title")).toBeUndefined();
    expect(tag.classes()).toContain("v-popper--has-tooltip");
  });

  it("should not attach a tooltip without a title or truncation", () => {
    const tag = mount(VTag, { slots: { default: "草稿" } });

    expect(tag.classes()).not.toContain("v-popper--has-tooltip");
  });

  it("splits the interactive body from the close button when both are enabled", async () => {
    const onClick = vi.fn();
    const tag = mount(VTag, {
      props: { closable: true, clickable: true },
      attrs: { onClick },
      slots: { default: "草稿" },
    });

    const root = tag.get(".tag-wrapper");
    const trigger = tag.get(".tag-trigger");
    const close = tag.get(".tag-close");

    expect(root.attributes("role")).toBeUndefined();
    expect(root.attributes("tabindex")).toBeUndefined();
    expect(trigger.attributes("role")).toBe("button");
    expect(trigger.attributes("tabindex")).toBe("0");
    expect(trigger.text()).toBe("草稿");
    expect(tag.find('[role="button"] .tag-close').exists()).toBe(false);
    expect(close.element.closest('[role="button"]')).toBeNull();

    await trigger.trigger("click");
    expect(tag.emitted("click")).toHaveLength(1);
    expect(onClick).toHaveBeenCalledTimes(1);

    await close.trigger("click");
    expect(tag.emitted("close")).toHaveLength(1);
    expect(tag.emitted("click")).toHaveLength(1);
    expect(onClick).toHaveBeenCalledTimes(1);
  });

  it("keeps keyboard activation and checkable state on the split interactive body", async () => {
    const tag = mount(VTag, {
      props: { closable: true, checkable: true },
      slots: { default: "草稿" },
    });

    const trigger = tag.get(".tag-trigger");
    const close = tag.get(".tag-close");

    expect(trigger.attributes("aria-pressed")).toBe("false");
    expect(close.element.closest('[role="button"]')).toBeNull();

    await trigger.trigger("keydown", { key: "Enter" });
    expect(tag.emitted("click")).toHaveLength(1);
    expect(tag.emitted("update:checked")).toEqual([[true]]);
    expect(tag.emitted("change")).toEqual([[true]]);
    expect(trigger.attributes("aria-pressed")).toBe("true");

    await trigger.trigger("keydown", { key: " " });
    expect(tag.emitted("click")).toHaveLength(2);
    expect(tag.emitted("update:checked")).toEqual([[true], [false]]);
    expect(trigger.attributes("aria-pressed")).toBe("false");

    await close.trigger("click");
    expect(tag.emitted("close")).toHaveLength(1);
    expect(tag.emitted("click")).toHaveLength(2);
    expect(tag.emitted("update:checked")).toEqual([[true], [false]]);
  });

  it("disables the split trigger and close button", async () => {
    const tag = mount(VTag, {
      props: {
        closable: true,
        clickable: true,
        checkable: true,
        disabled: true,
      },
      slots: { default: "草稿" },
    });

    const root = tag.get(".tag-wrapper");
    const trigger = tag.get(".tag-trigger");
    const close = tag.get(".tag-close");

    expect(root.classes()).toContain("tag-disabled");
    expect(root.attributes("aria-disabled")).toBeUndefined();
    expect(trigger.attributes("role")).toBe("button");
    expect(trigger.attributes("aria-disabled")).toBe("true");
    expect(trigger.attributes("tabindex")).toBeUndefined();
    expect(close.element.hasAttribute("disabled")).toBe(true);

    await trigger.trigger("click");
    await trigger.trigger("keydown", { key: "Enter" });
    await close.trigger("click");

    expect(tag.emitted("click")).toBeUndefined();
    expect(tag.emitted("update:checked")).toBeUndefined();
    expect(tag.emitted("close")).toBeUndefined();
  });

  it("keeps the tooltip directive on the split interactive body", () => {
    const tag = mount(VTag, {
      props: { closable: true, clickable: true, title: "完整名称" },
      slots: { default: "草稿" },
    });

    expect(tag.get(".tag-trigger .tag-label").text()).toBe("草稿");
    expect(tag.get(".tag-trigger").classes()).toContain(
      "v-popper--has-tooltip"
    );
    expect(tag.get(".tag-wrapper").classes()).not.toContain(
      "v-popper--has-tooltip"
    );
  });

  it("stops close button propagation while keeping body activation bubbling", async () => {
    const parentClick = vi.fn();
    const wrapper = mount({
      components: { VTag },
      methods: { parentClick },
      template: `
        <div @click="parentClick">
          <VTag closable clickable>草稿</VTag>
        </div>
      `,
    });

    await wrapper.find(".tag-close").trigger("click");
    expect(parentClick).not.toHaveBeenCalled();

    await wrapper.find(".tag-trigger").trigger("click");
    expect(parentClick).toHaveBeenCalledTimes(1);

    await wrapper.find(".tag-trigger").trigger("keydown", { key: "Enter" });
    expect(parentClick).toHaveBeenCalledTimes(2);
  });
});
