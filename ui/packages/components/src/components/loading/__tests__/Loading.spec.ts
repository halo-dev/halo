import { mount } from "@vue/test-utils";
import { afterEach, describe, expect, it } from "vite-plus/test";
import { setComponentsLocale } from "../../../locales";
import { VLoading } from "../index";

afterEach(() => {
  setComponentsLocale("en");
});

describe("Loading", () => {
  it("exposes an accessible status with a default label", () => {
    const wrapper = mount(VLoading);

    expect(wrapper.attributes("role")).toBe("status");
    expect(wrapper.attributes("aria-live")).toBe("polite");
    expect(wrapper.attributes("aria-label")).toBe("Loading");
    expect(wrapper.get("svg").attributes("aria-hidden")).toBe("true");
  });

  it("uses the localized label and allows overriding it", async () => {
    const wrapper = mount(VLoading);
    expect(wrapper.attributes("aria-label")).toBe("Loading");

    setComponentsLocale("zh-CN");
    await wrapper.vm.$nextTick();
    expect(wrapper.attributes("aria-label")).toBe("加载中");

    await wrapper.setProps({ label: "Fetching posts" });
    expect(wrapper.attributes("aria-label")).toBe("Fetching posts");
  });

  it("allows overriding or disabling live region semantics", () => {
    const alert = mount(VLoading, { props: { role: "alert" } });
    expect(alert.attributes("role")).toBe("alert");
    expect(alert.attributes("aria-live")).toBe("assertive");

    const silent = mount(VLoading, { props: { role: "none", live: "off" } });
    expect(silent.attributes("role")).toBe("none");
    expect(silent.attributes("aria-live")).toBe("off");
    expect(silent.attributes("aria-label")).toBeUndefined();
  });
});
