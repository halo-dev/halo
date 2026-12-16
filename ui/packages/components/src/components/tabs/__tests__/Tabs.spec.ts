/* eslint-disable vue/one-component-per-file -- Test-local wrapper and host components isolate the registration flows. */
import { flushPromises, mount } from "@vue/test-utils";
import { describe, expect, it } from "vite-plus/test";
import { Fragment, defineComponent, h, markRaw, ref } from "vue";
import {
  VTabItem,
  VTabs,
  type TabsDirection,
  type TabsItemAlign,
  type TabsType,
  type TabsVariant,
} from "../index";

describe("Tabs", () => {
  it("should render", () => {
    expect(VTabs).toBeDefined();
  });

  it("associates each tab with its active panel", async () => {
    const wrapper = mount(VTabs, {
      props: { activeId: "basic" },
      slots: {
        default: () => [
          h(VTabItem, { id: "basic", label: "Basic" }, () => "Basic panel"),
          h(
            VTabItem,
            { id: "advanced", label: "Advanced" },
            () => "Advanced panel"
          ),
        ],
      },
    });
    await flushPromises();

    const tabs = wrapper.findAll('[role="tab"]');
    expect(tabs).toHaveLength(2);
    expect(tabs[0].attributes("id")).toBeTruthy();
    expect(tabs[0].attributes("aria-controls")).toBeTruthy();
    expect(tabs[0].attributes("id")).not.toBe(tabs[1].attributes("id"));
    expect(tabs[0].attributes("aria-controls")).not.toBe(
      tabs[1].attributes("aria-controls")
    );

    const panel = wrapper.get('[role="tabpanel"]');
    expect(panel.attributes("id")).toBe(tabs[0].attributes("aria-controls"));
    expect(panel.attributes("aria-labelledby")).toBe(tabs[0].attributes("id"));
  });

  it("associates the newly active tab with its panel", async () => {
    const wrapper = mount(VTabs, {
      props: { activeId: "basic" },
      slots: {
        default: () => [
          h(VTabItem, { id: "basic", label: "Basic" }, () => "Basic panel"),
          h(
            VTabItem,
            { id: "advanced", label: "Advanced" },
            () => "Advanced panel"
          ),
        ],
      },
    });
    await flushPromises();

    await wrapper.setProps({ activeId: "advanced" });

    const tabs = wrapper.findAll('[role="tab"]');
    const panel = wrapper.get('[role="tabpanel"]');
    expect(panel.attributes("id")).toBe(tabs[1].attributes("aria-controls"));
    expect(panel.attributes("aria-labelledby")).toBe(tabs[1].attributes("id"));
  });

  it("associates a tab and panel when the id is an empty string", async () => {
    const wrapper = mount(VTabs, {
      props: { activeId: "" },
      slots: {
        default: () => [
          h(VTabItem, { id: "", label: "Basic" }, () => "Basic panel"),
        ],
      },
    });
    await flushPromises();

    const tab = wrapper.get('[role="tab"]');
    const panel = wrapper.get('[role="tabpanel"]');
    expect(panel.attributes("id")).toBe(tab.attributes("aria-controls"));
    expect(panel.attributes("aria-labelledby")).toBe(tab.attributes("id"));
  });

  it("collects tab items rendered by v-for", async () => {
    const wrapper = mount(VTabs, {
      props: { activeId: "basic" },
      slots: {
        default: () => [
          h(
            Fragment,
            null,
            ["basic", "advanced"].map((id) =>
              h(VTabItem, { id, label: id }, () => `${id} panel`)
            )
          ),
        ],
      },
    });
    await flushPromises();

    expect(wrapper.findAll('[role="tab"]')).toHaveLength(2);
    expect(wrapper.findAll('[role="tab"]')[1].text()).toBe("advanced");
  });

  it("falls back to the first enabled tab when activeId does not match", async () => {
    const wrapper = mount(VTabs, {
      props: { activeId: "missing" },
      slots: {
        default: () => [
          h(
            VTabItem,
            { id: "disabled", label: "Disabled", disabled: true },
            () => "Disabled panel"
          ),
          h(VTabItem, { id: "basic", label: "Basic" }, () => "Basic panel"),
        ],
      },
    });

    await flushPromises();

    expect(wrapper.emitted("update:activeId")).toEqual([["basic"]]);
    expect(wrapper.get('[role="tabpanel"]').text()).toBe("Basic panel");
    expect(wrapper.findAll('[role="tab"]')[0].attributes("aria-disabled")).toBe(
      "true"
    );
  });

  it("selects the first enabled tab when activeId is omitted", async () => {
    const wrapper = mount(VTabs, {
      slots: {
        default: () => [
          h(
            VTabItem,
            { id: "disabled", label: "Disabled", disabled: true },
            () => "Disabled panel"
          ),
          h(VTabItem, { id: "first", label: "First" }, () => "First panel"),
          h(VTabItem, { id: "second", label: "Second" }, () => "Second panel"),
        ],
      },
    });
    await flushPromises();

    expect(wrapper.emitted("update:activeId")).toEqual([["first"]]);
    expect(wrapper.get('[role="tabpanel"]').text()).toBe("First panel");
  });

  it("keeps persistent panels mounted while hidden", async () => {
    const wrapper = mount(VTabs, {
      props: { activeId: "basic" },
      slots: {
        default: () => [
          h(VTabItem, { id: "basic", label: "Basic" }, () => "Basic panel"),
          h(
            VTabItem,
            { id: "advanced", label: "Advanced", persistent: true },
            () => "Advanced panel"
          ),
        ],
      },
    });
    await flushPromises();

    const panels = wrapper.findAll('[role="tabpanel"]');
    expect(panels).toHaveLength(2);
    expect(panels[1].attributes("style")).toContain("display: none");
  });

  it("passes icons through to the tab bar", async () => {
    const icon = defineComponent({
      render: () => h("i", { class: "test-icon" }),
    });

    const wrapper = mount(VTabs, {
      props: { activeId: "basic" },
      slots: {
        default: () => [
          h(
            VTabItem,
            { id: "basic", label: "Basic", icon: markRaw(icon) },
            () => "Basic panel"
          ),
        ],
      },
    });
    await flushPromises();

    expect(wrapper.find(".tabbar-item-icon .test-icon").exists()).toBe(true);
  });

  it("makes the panel focusable and labels the tab list", async () => {
    const wrapper = mount(VTabs, {
      props: { activeId: "basic" },
      slots: {
        default: () => [
          h(VTabItem, { id: "basic", label: "Basic" }, () => "Basic panel"),
        ],
      },
    });
    await flushPromises();

    expect(wrapper.get('[role="tabpanel"]').attributes("tabindex")).toBe("0");
    expect(wrapper.get('[role="tablist"]').attributes("aria-label")).toBe(
      "Tab list"
    );
  });

  it("passes the flush form through to the tab bar", async () => {
    const wrapper = mount(VTabs, {
      props: { activeId: "basic", flush: true },
      slots: {
        default: () => [
          h(VTabItem, { id: "basic", label: "Basic" }, () => "Basic panel"),
        ],
      },
    });
    await flushPromises();

    expect(wrapper.get(".tabbar-wrapper").classes()).toContain("is-flush");
  });

  it("passes the centered and stretch props through to the tab bar", async () => {
    const wrapper = mount(VTabs, {
      props: { activeId: "basic", centered: true, stretch: true },
      slots: {
        default: () => [
          h(VTabItem, { id: "basic", label: "Basic" }, () => "Basic panel"),
        ],
      },
    });
    await flushPromises();

    const tabbar = wrapper.get(".tabbar-wrapper");
    expect(tabbar.classes()).toContain("is-centered");
    expect(tabbar.classes()).toContain("is-stretch");
  });

  it("passes the item alignment through to the tab bar", async () => {
    const mountTabs = (props: {
      direction?: TabsDirection;
      itemAlign?: TabsItemAlign;
    }) =>
      mount(VTabs, {
        props: { activeId: "basic", ...props },
        slots: {
          default: () => [
            h(VTabItem, { id: "basic", label: "Basic" }, () => "Basic panel"),
          ],
        },
      });

    const vertical = mountTabs({ direction: "column" });
    await flushPromises();
    expect(vertical.get(".tabbar-wrapper").classes()).toContain(
      "tabbar-item-align-start"
    );
    vertical.unmount();

    const centered = mountTabs({ direction: "column", itemAlign: "center" });
    await flushPromises();
    expect(centered.get(".tabbar-wrapper").classes()).toContain(
      "tabbar-item-align-center"
    );
    centered.unmount();

    const end = mountTabs({ direction: "row", itemAlign: "end" });
    await flushPromises();
    expect(end.get(".tabbar-wrapper").classes()).toContain(
      "tabbar-item-align-end"
    );
    end.unmount();
  });

  it("resolves the tab bar variant from variant or the deprecated type prop", async () => {
    const mountTabs = (props: { type?: TabsType; variant?: TabsVariant }) =>
      mount(VTabs, {
        props: { activeId: "basic", ...props },
        slots: {
          default: () => [
            h(VTabItem, { id: "basic", label: "Basic" }, () => "Basic panel"),
          ],
        },
      });

    const pills = mountTabs({ variant: "pills" });
    await flushPromises();
    expect(pills.get(".tabbar-wrapper").classes()).toContain("tabbar-pills");
    pills.unmount();

    const deprecated = mountTabs({ type: "pills" });
    await flushPromises();
    expect(deprecated.get(".tabbar-wrapper").classes()).toContain(
      "tabbar-pills"
    );
    deprecated.unmount();

    const preferred = mountTabs({ type: "pills", variant: "outline" });
    await flushPromises();
    expect(preferred.get(".tabbar-wrapper").classes()).toContain(
      "tabbar-outline"
    );
    expect(preferred.get(".tabbar-wrapper").classes()).not.toContain(
      "tabbar-pills"
    );
    preferred.unmount();
  });

  it("passes the size through to the tab bar", async () => {
    const wrapper = mount(VTabs, {
      props: { activeId: "basic", size: "sm" },
      slots: {
        default: () => [
          h(VTabItem, { id: "basic", label: "Basic" }, () => "Basic panel"),
        ],
      },
    });
    await flushPromises();

    expect(wrapper.get(".tabbar-wrapper").classes()).toContain(
      "tabbar-size-sm"
    );
  });

  it("treats a bare disabled attribute as disabled", async () => {
    const wrapper = mount(VTabs, {
      props: { activeId: "basic" },
      slots: {
        default: () => [
          h(VTabItem, { id: "basic", label: "Basic" }, () => "Basic panel"),
          h(
            VTabItem,
            {
              id: "advanced",
              label: "Advanced",
              disabled: "" as unknown as boolean,
            },
            () => "Advanced panel"
          ),
        ],
      },
    });
    await flushPromises();

    expect(wrapper.findAll('[role="tab"]')[1].attributes("aria-disabled")).toBe(
      "true"
    );
  });

  it("resolves custom idKey and labelKey from VTabItem attributes", async () => {
    const customProps = (value: string, title: string) =>
      ({ value, title, class: "custom-panel" }) as unknown as Record<
        string,
        unknown
      >;

    const wrapper = mount(VTabs, {
      props: {
        activeId: "advanced",
        idKey: "value",
        labelKey: "title",
      },
      slots: {
        default: () => [
          h(VTabItem, customProps("basic", "Basic"), () => "Basic panel"),
          h(
            VTabItem,
            customProps("advanced", "Advanced"),
            () => "Advanced panel"
          ),
        ],
      },
    });
    await flushPromises();

    const tabs = wrapper.findAll('[role="tab"]');
    expect(tabs).toHaveLength(2);
    expect(tabs.map((tab) => tab.text())).toEqual(["Basic", "Advanced"]);

    const panel = wrapper.get('[role="tabpanel"]');
    expect(panel.text()).toBe("Advanced panel");
    expect(panel.attributes("id")).toBe(tabs[1].attributes("aria-controls"));
    expect(panel.attributes("aria-labelledby")).toBe(tabs[1].attributes("id"));
    expect(panel.attributes("value")).toBeUndefined();
    expect(panel.attributes("title")).toBeUndefined();
    expect(panel.classes()).toContain("custom-panel");
  });

  it("registers VTabItems rendered inside wrapper components in DOM order", async () => {
    const extraVisible = ref(false);
    const PanelGroup = defineComponent({
      setup(_, { slots }) {
        return () =>
          h("div", { class: "panel-group" }, [
            slots.default?.(),
            extraVisible.value
              ? h(
                  VTabItem,
                  { id: "extra", label: "Extra" },
                  () => "Extra panel"
                )
              : null,
          ]);
      },
    });

    const WrappedTab = defineComponent({
      setup(_, { slots }) {
        return () =>
          h(VTabItem, { id: "wrapped", label: "Wrapped", badge: "New" }, slots);
      },
    });

    const nestedIcon = markRaw(
      defineComponent({
        render: () => h("i", { class: "nested-icon" }),
      })
    );

    const NestedTab = defineComponent({
      setup(_, { slots }) {
        return () =>
          h(
            VTabItem,
            { id: "nested", label: "Nested", icon: nestedIcon },
            slots
          );
      },
    });

    const wrapper = mount(VTabs, {
      props: { activeId: "first" },
      slots: {
        default: () => [
          h(PanelGroup, null, {
            default: () => [
              h(VTabItem, { id: "first", label: "First" }, () => "First panel"),
              h(WrappedTab, null, { default: () => "Wrapped panel" }),
            ],
          }),
          h(NestedTab, null, { default: () => "Nested panel" }),
        ],
      },
    });
    await flushPromises();

    const tabs = wrapper.findAll('[role="tab"]');
    expect(tabs).toHaveLength(3);
    expect(tabs.map((tab) => tab.find(".tabbar-item-label").text())).toEqual([
      "First",
      "Wrapped",
      "Nested",
    ]);
    expect(tabs[1].find(".tabbar-item-badge").text()).toContain("New");
    expect(tabs[2].find(".tabbar-item-icon .nested-icon").exists()).toBe(true);
    expect(wrapper.get('[role="tabpanel"]').text()).toBe("First panel");

    await wrapper.setProps({ activeId: "wrapped" });
    expect(wrapper.get('[role="tabpanel"]').text()).toBe("Wrapped panel");

    extraVisible.value = true;
    await flushPromises();
    expect(
      wrapper
        .findAll('[role="tab"]')
        .map((tab) => tab.find(".tabbar-item-label").text())
    ).toEqual(["First", "Wrapped", "Extra", "Nested"]);

    extraVisible.value = false;
    await flushPromises();
    expect(
      wrapper
        .findAll('[role="tab"]')
        .map((tab) => tab.find(".tabbar-item-label").text())
    ).toEqual(["First", "Wrapped", "Nested"]);
  });

  it("updates tab order when a wrapper component reorders mounted VTabItems", async () => {
    const items = ref(["alpha", "beta", "gamma"]);
    const ReorderableGroup = defineComponent({
      setup() {
        return () =>
          h(
            "div",
            null,
            items.value.map((id) =>
              h(
                VTabItem,
                { key: id, id, label: id.toUpperCase() },
                () => `${id} panel`
              )
            )
          );
      },
    });

    const wrapper = mount(VTabs, {
      props: { activeId: "beta" },
      slots: {
        default: () => h(ReorderableGroup),
      },
    });
    await flushPromises();

    const tabLabels = () =>
      wrapper
        .findAll('[role="tab"]')
        .map((tab) => tab.find(".tabbar-item-label").text());

    expect(tabLabels()).toEqual(["ALPHA", "BETA", "GAMMA"]);
    expect(wrapper.get('[role="tabpanel"]').text()).toBe("beta panel");

    items.value = ["gamma", "beta", "alpha"];
    await flushPromises();

    expect(tabLabels()).toEqual(["GAMMA", "BETA", "ALPHA"]);
    expect(wrapper.get('[role="tabpanel"]').text()).toBe("beta panel");
  });

  it("reacts to dynamic custom idKey and labelKey values", async () => {
    const activeId = ref<string | number>("second");
    const firstId = ref<string | number>("first");
    const firstTitle = ref("First");
    const Host = defineComponent({
      setup() {
        return () =>
          h(
            VTabs,
            {
              activeId: activeId.value,
              idKey: "tab-value",
              labelKey: "tab-title",
              "onUpdate:activeId": (next: string | number) => {
                activeId.value = next;
              },
            },
            () => [
              h(
                VTabItem,
                {
                  "tab-value": firstId.value,
                  "tab-title": firstTitle.value,
                },
                () => "First panel"
              ),
              h(
                VTabItem,
                {
                  "tab-value": "second",
                  "tab-title": "Second",
                },
                () => "Second panel"
              ),
            ]
          );
      },
    });

    const wrapper = mount(Host);
    await flushPromises();

    const tabLabels = () =>
      wrapper
        .findAll('[role="tab"]')
        .map((tab) => tab.find(".tabbar-item-label").text());

    expect(tabLabels()).toEqual(["First", "Second"]);
    expect(wrapper.get('[role="tabpanel"]').text()).toBe("Second panel");

    firstTitle.value = "Renamed";
    await flushPromises();
    expect(tabLabels()).toEqual(["Renamed", "Second"]);

    firstId.value = "renamed-id";
    await flushPromises();
    expect(tabLabels()).toEqual(["Renamed", "Second"]);
    expect(wrapper.get('[role="tabpanel"]').text()).toBe("Second panel");

    activeId.value = "renamed-id";
    await flushPromises();
    expect(wrapper.get('[role="tabpanel"]').text()).toBe("First panel");
  });

  it("reacts when custom key attributes and fallthrough attrs are added later", async () => {
    const tabAttrs = ref<Record<string, unknown>>({});
    const Host = defineComponent({
      setup() {
        return () =>
          h(
            VTabs,
            {
              activeId: "dynamic",
              idKey: "tab-value",
              labelKey: "tab-title",
            },
            () => [h(VTabItem, tabAttrs.value, () => "Dynamic panel")]
          );
      },
    });

    const wrapper = mount(Host);
    await flushPromises();

    expect(wrapper.findAll('[role="tab"]')).toHaveLength(0);

    tabAttrs.value = {
      "tab-value": "dynamic",
      "tab-title": "Dynamic",
      class: "panel-open",
      "data-state": "open",
    };
    await flushPromises();

    expect(wrapper.findAll('[role="tab"]')).toHaveLength(1);
    const panel = wrapper.get('[role="tabpanel"]');
    expect(panel.text()).toBe("Dynamic panel");
    expect(panel.classes()).toContain("panel-open");
    expect(panel.attributes("data-state")).toBe("open");
  });

  it("keeps DOM order and fallback activeId in sync when TabItems change dynamically", async () => {
    const items = ref(["alpha", "gamma"]);
    const activeId = ref<string | number>("gamma");

    const Host = defineComponent({
      setup() {
        return () =>
          h(
            VTabs,
            {
              activeId: activeId.value,
              "onUpdate:activeId": (value: string | number) => {
                activeId.value = value;
              },
            },
            () =>
              items.value.map((id) =>
                h(
                  VTabItem,
                  { key: id, id, label: id.toUpperCase() },
                  () => `${id} panel`
                )
              )
          );
      },
    });

    const wrapper = mount(Host);
    await flushPromises();

    const tabLabels = () =>
      wrapper
        .findAll('[role="tab"]')
        .map((tab) => tab.find(".tabbar-item-label").text());

    expect(tabLabels()).toEqual(["ALPHA", "GAMMA"]);
    expect(wrapper.get('[role="tabpanel"]').text()).toBe("gamma panel");

    items.value = ["alpha", "beta", "gamma"];
    await flushPromises();
    expect(tabLabels()).toEqual(["ALPHA", "BETA", "GAMMA"]);

    items.value = ["gamma", "beta", "alpha"];
    await flushPromises();
    expect(tabLabels()).toEqual(["GAMMA", "BETA", "ALPHA"]);
    expect(wrapper.get('[role="tabpanel"]').text()).toBe("gamma panel");

    items.value = ["beta"];
    await flushPromises();
    expect(tabLabels()).toEqual(["BETA"]);
    expect(activeId.value).toBe("beta");
    expect(wrapper.get('[role="tabpanel"]').text()).toBe("beta panel");
  });

  it("forwards badge, icon and ariaLabel to the tab bar", async () => {
    const icon = markRaw(
      defineComponent({
        render: () => h("i", { class: "action-icon" }),
      })
    );

    const wrapper = mount(VTabs, {
      props: { activeId: "action" },
      slots: {
        default: () => [
          h(
            VTabItem,
            { id: "action", icon, ariaLabel: "Actions", badge: 3 },
            () => "Action panel"
          ),
        ],
      },
    });
    await flushPromises();

    const tab = wrapper.get('[role="tab"]');
    expect(tab.attributes("aria-label")).toBe("Actions");
    expect(tab.find(".tabbar-item-icon .action-icon").exists()).toBe(true);
    expect(tab.find(".tabbar-item-badge").text()).toContain("3");
  });

  it("falls back when activeId points to a disabled tab", async () => {
    const wrapper = mount(VTabs, {
      props: { activeId: "disabled" },
      slots: {
        default: () => [
          h(
            VTabItem,
            { id: "disabled", label: "Disabled", disabled: true },
            () => "Disabled panel"
          ),
          h(VTabItem, { id: "first", label: "First" }, () => "First panel"),
          h(VTabItem, { id: "second", label: "Second" }, () => "Second panel"),
        ],
      },
    });
    await flushPromises();

    expect(wrapper.emitted("update:activeId")).toEqual([["first"]]);
    expect(wrapper.get('[role="tabpanel"]').text()).toBe("First panel");
    const tabs = wrapper.findAll('[role="tab"]');
    expect(tabs[0].attributes("aria-disabled")).toBe("true");
    expect(tabs[0].attributes("aria-selected")).toBe("false");
    expect(tabs[1].attributes("aria-selected")).toBe("true");
  });

  it("does not activate or emit when every tab is disabled", async () => {
    const wrapper = mount(VTabs, {
      props: { activeId: "one" },
      slots: {
        default: () => [
          h(
            VTabItem,
            { id: "one", label: "One", disabled: true },
            () => "One panel"
          ),
          h(
            VTabItem,
            { id: "two", label: "Two", disabled: true },
            () => "Two panel"
          ),
        ],
      },
    });
    await flushPromises();

    expect(wrapper.find('[role="tabpanel"]').exists()).toBe(false);
    expect(wrapper.emitted("update:activeId")).toBeUndefined();
  });

  it("falls back when the active tab becomes disabled", async () => {
    const disabled = ref(false);
    const activeId = ref<string | number>("first");

    const Host = defineComponent({
      setup() {
        return () =>
          h(
            VTabs,
            {
              activeId: activeId.value,
              "onUpdate:activeId": (value: string | number) => {
                activeId.value = value;
              },
            },
            () => [
              h(
                VTabItem,
                {
                  id: "first",
                  label: "First",
                  disabled: disabled.value,
                },
                () => "First panel"
              ),
              h(
                VTabItem,
                { id: "second", label: "Second" },
                () => "Second panel"
              ),
            ]
          );
      },
    });

    const wrapper = mount(Host);
    await flushPromises();
    expect(wrapper.get('[role="tabpanel"]').text()).toBe("First panel");

    disabled.value = true;
    await flushPromises();
    expect(activeId.value).toBe("second");
    expect(wrapper.get('[role="tabpanel"]').text()).toBe("Second panel");
  });
});
