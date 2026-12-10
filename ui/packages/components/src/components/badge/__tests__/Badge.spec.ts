import { mount } from "@vue/test-utils";
import { describe, expect, it } from "vite-plus/test";
import { VBadge } from "../index";

describe("Badge", () => {
  it("should render a soft neutral count by default", () => {
    const badge = mount(VBadge, { props: { count: 5 } });

    expect(badge.classes()).toContain("badge-wrapper");
    expect(badge.classes()).not.toContain("badge-wrapper--overlay");
    expect(badge.find(".badge-indicator").classes()).toEqual(
      expect.arrayContaining([
        "badge--neutral",
        "badge--soft",
        "badge--sm",
        "badge--count",
      ])
    );
    expect(badge.text()).toBe("5");
  });

  it("should hide zero unless showZero is enabled", () => {
    const hidden = mount(VBadge, { props: { count: 0 } });
    expect(hidden.find(".badge-indicator").exists()).toBe(false);

    const visible = mount(VBadge, { props: { count: 0, showZero: true } });
    expect(visible.find(".badge-indicator").text()).toBe("0");
  });

  it("should truncate counts above max and keep the full count accessible", () => {
    const badge = mount(VBadge, { props: { count: 150 } });

    expect(badge.find(".badge-indicator").text()).toBe("99+150");
    expect(badge.find(".badge-indicator [aria-hidden='true']").text()).toBe(
      "99+"
    );
    expect(badge.find(".badge-sr-only").text()).toBe("150");
  });

  it("should render text counts without truncating them", () => {
    const badge = mount(VBadge, { props: { count: "New" } });

    expect(badge.find(".badge-indicator").text()).toBe("New");
  });

  it("should hide an empty text count", () => {
    const badge = mount(VBadge, { props: { count: "" } });

    expect(badge.find(".badge-indicator").exists()).toBe(false);
  });

  it("should render a dot only badge", () => {
    const badge = mount(VBadge, { props: { dot: true, count: 5 } });

    expect(badge.find(".badge-indicator").classes()).toContain(
      "badge--dot-only"
    );
    expect(badge.find(".badge-indicator").attributes("aria-hidden")).toBe(
      "true"
    );
    expect(badge.find(".badge-indicator").text()).toBe("");
  });

  it("should use the content slot as custom badge content", () => {
    const badge = mount(VBadge, {
      props: { count: 5 },
      slots: { content: '<i class="custom-content" />' },
    });

    expect(badge.find(".badge--content").exists()).toBe(true);
    expect(badge.find(".custom-content").exists()).toBe(true);
    expect(badge.find(".badge-indicator").attributes("aria-hidden")).toBe(
      "true"
    );
    expect(badge.find(".badge-indicator").text()).toBe("");
  });

  it("should expose a label for dot and content badges", () => {
    const dot = mount(VBadge, {
      props: { dot: true, label: "运行中" },
    });
    expect(dot.find(".badge-indicator").attributes("role")).toBe("img");
    expect(dot.find(".badge-indicator").attributes("aria-label")).toBe(
      "运行中"
    );
    expect(dot.find(".badge-indicator").attributes("aria-hidden")).toBe(
      undefined
    );

    const content = mount(VBadge, {
      props: { label: "定时发布" },
      slots: { content: '<i class="custom-content" />' },
    });
    expect(content.find(".badge-indicator").attributes("role")).toBe("img");
    expect(content.find(".badge-indicator").attributes("aria-label")).toBe(
      "定时发布"
    );
  });

  it("should use the default slot as an overlay target", () => {
    const badge = mount(VBadge, {
      props: { count: 5, ring: true },
      slots: { default: '<span class="target">avatar</span>' },
    });

    expect(badge.classes()).toContain("badge-wrapper--overlay");
    expect(badge.find(".target").exists()).toBe(true);
    expect(badge.find(".badge-indicator").classes()).toContain("badge--ring");
  });

  it("should apply color, variant, size, rounded and label props", () => {
    const badge = mount(VBadge, {
      props: {
        count: 12,
        color: "danger",
        variant: "solid",
        size: "md",
        rounded: true,
        label: "12 条未读",
      },
    });

    const indicator = badge.find(".badge-indicator");
    expect(indicator.classes()).toEqual(
      expect.arrayContaining([
        "badge--danger",
        "badge--solid",
        "badge--md",
        "badge--rounded",
      ])
    );
    expect(indicator.attributes("role")).toBe("img");
    expect(indicator.attributes("aria-label")).toBe("12 条未读");
  });

  it("should keep standalone badges free of overlay positioning", () => {
    const badge = mount(VBadge, { props: { count: 3 } });

    expect(badge.classes()).not.toContain("badge-wrapper--overlay");
  });
});
