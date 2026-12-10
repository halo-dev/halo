import { enableAutoUnmount, mount } from "@vue/test-utils";
import { afterEach, describe, expect, it, vi } from "vite-plus/test";
import { h, nextTick } from "vue";
import { VListToolbar } from "..";
import { VFilterBar } from "../../filter";

enableAutoUnmount(afterEach);

afterEach(() => {
  document.body.querySelector("#list-modal-content")?.remove();
});

function mountToolbar(
  props: Record<string, unknown> = {},
  slots: Record<string, () => unknown> = {}
) {
  return mount(VListToolbar, {
    props: {
      selectable: true,
      itemCount: 3,
      ...props,
    },
    slots: {
      search: () => h("input", { "data-search": "" }),
      filters: () => h("div", { "data-filters": "" }, "Filters"),
      ...slots,
    },
  });
}

describe("ListToolbar", () => {
  it("renders the built-in selection, search, filters and refresh controls", () => {
    const wrapper = mountToolbar();

    expect(wrapper.find("[data-list-toolbar-selection]").exists()).toBe(true);
    expect(wrapper.find("[data-search]").exists()).toBe(true);
    expect(wrapper.find("[data-filters]").exists()).toBe(true);
    expect(wrapper.get('button[aria-label="Refresh"]').exists()).toBe(true);
  });

  it("derives the checked and indeterminate states from the selection", async () => {
    const allSelected = mountToolbar({ selectedCount: 3 });
    expect(
      allSelected.get<HTMLInputElement>('input[type="checkbox"]').element
        .checked
    ).toBe(true);

    const partiallySelected = mountToolbar({ selectedCount: 1 });
    await nextTick();

    expect(
      partiallySelected.get<HTMLInputElement>('input[type="checkbox"]').element
        .indeterminate
    ).toBe(true);
  });

  it("emits select-all-change when the checkbox is toggled", async () => {
    const wrapper = mountToolbar();

    await wrapper.get('input[type="checkbox"]').setValue(true);

    expect(wrapper.emitted("select-all-change")?.[0]).toEqual([true]);
  });

  it("replaces search with batch actions while items are selected", () => {
    const wrapper = mountToolbar(
      { selectedCount: 1 },
      {
        batchActions: () => h("button", { "data-batch-action": "" }, "Delete"),
      }
    );

    expect(wrapper.find("[data-search]").exists()).toBe(false);
    expect(wrapper.find("[data-batch-action]").exists()).toBe(true);
  });

  it("renders configured batch actions", async () => {
    const publish = vi.fn();
    const remove = vi.fn();
    const wrapper = mountToolbar({
      selectedCount: 1,
      batchActions: [
        { label: "Publish", onClick: publish },
        { label: "Delete", color: "danger", onClick: remove },
      ],
    });

    const buttons = wrapper.findAll("button");
    await buttons
      .find((button) => button.text() === "Publish")!
      .trigger("click");
    await buttons
      .find((button) => button.text() === "Delete")!
      .trigger("click");

    expect(publish).toHaveBeenCalledOnce();
    expect(remove).toHaveBeenCalledOnce();
  });

  it("renders batch actions in an action bar without replacing search", () => {
    const wrapper = mount(VListToolbar, {
      attachTo: document.body,
      props: {
        selectable: true,
        itemCount: 3,
        selectedCount: 1,
        batchActionsPlacement: "action-bar",
      },
      slots: {
        search: () => h("input", { "data-search": "" }),
        batchActions: () => h("button", { "data-batch-action": "" }, "Delete"),
      },
    });

    expect(wrapper.find("[data-search]").exists()).toBe(true);
    expect(document.body.querySelector(".action-bar")).not.toBeNull();
    expect(
      document.body.querySelector(".action-bar [data-batch-action]")
    ).not.toBeNull();
  });

  it("emits clear-selection when the integrated action bar is closed", async () => {
    const wrapper = mount(VListToolbar, {
      attachTo: document.body,
      props: {
        selectable: true,
        itemCount: 3,
        selectedCount: 1,
        batchActionsPlacement: "action-bar",
        batchActions: [{ label: "Delete", onClick: vi.fn() }],
      },
    });

    const close =
      document.body.querySelector<HTMLButtonElement>(".action-bar__close");
    close?.click();
    await nextTick();

    expect(wrapper.emitted("clear-selection")).toHaveLength(1);
  });

  it("toggles select-all from the integrated action bar", async () => {
    const wrapper = mount(VListToolbar, {
      attachTo: document.body,
      props: {
        selectable: true,
        itemCount: 3,
        selectedCount: 1,
        batchActionsPlacement: "action-bar",
        batchActions: [{ label: "Delete", onClick: vi.fn() }],
      },
    });

    document.body
      .querySelector<HTMLButtonElement>(".action-bar__select-all")
      ?.click();
    await nextTick();

    expect(wrapper.emitted("select-all-change")?.[0]).toEqual([true]);
  });

  it("renders configured actions and forwards the action bar teleport target", async () => {
    const remove = vi.fn();
    const target = document.createElement("div");
    target.id = "list-modal-content";
    document.body.appendChild(target);

    mount(VListToolbar, {
      attachTo: document.body,
      props: {
        selectable: true,
        itemCount: 3,
        selectedCount: 2,
        batchActionsPlacement: "action-bar",
        actionBarTeleportTo: "#list-modal-content",
        batchActions: [{ label: "Delete", color: "danger", onClick: remove }],
      },
    });
    await nextTick();

    const actionBar = target.querySelector(".action-bar");
    expect(actionBar).not.toBeNull();

    Array.from(actionBar?.querySelectorAll("button") ?? [])
      .find((button) => button.textContent?.trim() === "Delete")
      ?.click();
    await nextTick();

    expect(remove).toHaveBeenCalledOnce();
  });

  it("wraps filters in a filter bar and forwards its configuration", () => {
    const wrapper = mountToolbar(
      {
        filterCollapsible: false,
        filterLabel: "Refine",
        filterPanelWidth: "18rem",
      },
      {}
    );
    const filterBar = wrapper.findComponent(VFilterBar);

    expect(filterBar.exists()).toBe(true);
    expect(filterBar.props()).toMatchObject({
      collapsible: false,
      label: "Refine",
      panelWidth: "18rem",
    });
  });

  it("emits clear-filters when the filter bar is cleared", () => {
    const wrapper = mountToolbar();

    wrapper.findComponent(VFilterBar).vm.$emit("clear");

    expect(wrapper.emitted("clear-filters")).toHaveLength(1);
  });

  it("emits refresh from the built-in action", async () => {
    const wrapper = mountToolbar();
    const refreshButton = wrapper.get('button[aria-label="Refresh"]');

    expect(refreshButton.classes()).toContain("btn-sm");

    await refreshButton.trigger("click");

    expect(wrapper.emitted("refresh")).toHaveLength(1);
  });

  it("supports a custom actions slot", () => {
    const wrapper = mountToolbar(
      {},
      {
        actions: () => h("button", { "data-custom-action": "" }, "Export"),
      }
    );

    expect(wrapper.find("[data-custom-action]").exists()).toBe(true);
    expect(wrapper.find('button[aria-label="Refresh"]').exists()).toBe(false);
  });
});
