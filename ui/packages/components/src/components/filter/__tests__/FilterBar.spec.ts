/* eslint-disable vue/one-component-per-file -- Test-local host and popover stub keep this integration test isolated. */
import { mount } from "@vue/test-utils";
import { afterEach, describe, expect, it, vi } from "vite-plus/test";
import { defineComponent, h, nextTick, ref } from "vue";
import { VFilterBar, VFilterDateRangeDropdown, VFilterDropdown } from "..";
import { setComponentsLocale } from "../../../locales";

const VPopoverStub = defineComponent({
  name: "VPopover",
  props: {
    open: {
      type: Boolean,
      default: false,
    },
  },
  emits: ["update:open"],
  setup(props, { slots, expose, emit }) {
    expose({
      show: () => emit("update:open", true),
      hide: () => emit("update:open", false),
    });

    return () =>
      h("div", [
        h(
          "div",
          {
            onClick: (event: MouseEvent) => {
              event.stopPropagation();
              emit("update:open", !props.open);
            },
          },
          slots.default?.()
        ),
        props.open
          ? h(
              "div",
              { role: "dialog" },
              slots.content?.({
                open: props.open,
                close: () => emit("update:open", false),
              })
            )
          : null,
      ]);
  },
});

function mountBar(
  initial: { status?: string; visible?: string } = {},
  barProps: Record<string, unknown> = {}
) {
  const status = ref<string | undefined>(initial.status);
  const visible = ref<string | undefined>(initial.visible);

  const Host = defineComponent({
    setup() {
      return () =>
        h(VFilterBar, barProps, {
          default: () => [
            h(
              VFilterDropdown,
              {
                modelValue: status.value,
                "onUpdate:modelValue": (value: string | undefined) => {
                  status.value = value;
                },
                label: "Status",
                showClearOption: true,
                clearLabel: "All",
                options: [
                  { label: "Published", value: "published" },
                  { label: "Draft", value: "draft" },
                ],
              },
              {
                option: (slotProps: { option: { label: string } }) =>
                  h(
                    "span",
                    { "data-custom-option": "" },
                    `Custom ${slotProps.option.label}`
                  ),
              }
            ),
            h(VFilterDropdown, {
              modelValue: visible.value,
              "onUpdate:modelValue": (value: string | undefined) => {
                visible.value = value;
              },
              label: "Visibility",
              options: [
                { label: "Public", value: "public" },
                { label: "Private", value: "private" },
              ],
            }),
          ],
        });
    },
  });

  const wrapper = mount(Host, {
    attachTo: document.body,
    global: {
      stubs: {
        Popover: VPopoverStub,
      },
    },
  });

  return { wrapper, status, visible };
}

afterEach(() => {
  vi.restoreAllMocks();
  setComponentsLocale("en");
});

describe("FilterBar", () => {
  it("shows selected values on inline triggers without active filter chips", async () => {
    const { wrapper } = mountBar({ status: "published" });
    const inline = wrapper.get("[data-filter-bar-inline]");

    await nextTick();

    expect(inline.text()).toContain("Status");
    expect(inline.text()).toContain("Published");
    expect(wrapper.find("[data-filter-bar-clear]").exists()).toBe(true);
    expect(wrapper.text()).not.toContain("Applied:");
  });

  it("keeps the unified trigger for narrow layouts only", async () => {
    const { wrapper } = mountBar();
    await nextTick();

    expect(wrapper.get("[data-filter-bar-inline]").classes()).toContain(
      "hidden"
    );
    expect(wrapper.get("[data-filter-bar-trigger]").classes()).toContain(
      "lg:hidden!"
    );
  });

  it("keeps inline filters visible when auto-collapse is disabled", () => {
    const { wrapper } = mountBar({}, { collapsible: false });

    expect(wrapper.get("[data-filter-bar-inline]").classes()).not.toContain(
      "hidden"
    );
    expect(wrapper.get("[data-filter-bar-inline]").classes()).toContain("flex");
    expect(wrapper.find("[data-filter-bar-trigger]").exists()).toBe(false);
  });

  it.each(["toolbar", "inline"] as const)(
    "uses the compact filter trigger in %s mode",
    (mode) => {
      const { wrapper } = mountBar({}, { mode });
      const trigger = wrapper.get("[data-filter-bar-inline] button");

      expect(trigger.classes()).toContain("text-xs");
      expect(trigger.classes()).toContain("px-1.5");
      expect(trigger.classes()).not.toContain(
        "text-[length:var(--ui-control-font-size-md)]"
      );
    }
  );

  it("does not announce default values for inactive filters", () => {
    const { wrapper } = mountBar();
    const visibility = wrapper.findAll("[data-filter-bar-inline] button")[1];

    expect(visibility.attributes("aria-label")).toContain("Visibility");
    expect(visibility.attributes("aria-label")).not.toContain("All");
  });

  it("opens an individual filter dropdown from its own trigger", async () => {
    const { wrapper } = mountBar();

    await wrapper
      .findAll("[data-filter-bar-inline] button")[0]
      .trigger("click");
    await nextTick();

    const dialog = wrapper.get('[role="dialog"]');

    expect(dialog.text()).toContain("Published");
    expect(dialog.text()).toContain("Draft");
    expect(dialog.text()).not.toContain("Visibility");
  });

  it("renders the unified filter panel rows", async () => {
    const { wrapper } = mountBar({ status: "published" });
    await nextTick();

    await wrapper.get("[data-filter-bar-trigger]").trigger("click");
    await nextTick();

    const dialog = wrapper.get('[role="dialog"]');

    expect(dialog.text()).toContain("Filters");
    expect(dialog.text()).toContain("Status");
    expect(dialog.text()).toContain("Published");
    expect(dialog.text()).toContain("Visibility");
    expect(dialog.text()).toContain("Done");
  });

  it("edits a filter from the panel without a nested popover", async () => {
    const { wrapper, status } = mountBar();
    await nextTick();

    await wrapper.get("[data-filter-bar-trigger]").trigger("click");
    await nextTick();

    const statusRow = wrapper
      .findAll("button")
      .find((button) => button.text().includes("Status"));
    await statusRow!.trigger("click");
    await nextTick();

    expect(wrapper.find("[data-custom-option]").exists()).toBe(true);

    const published = wrapper
      .findAll('[role="option"]')
      .find((option) => option.text().includes("Published"));
    await published!.trigger("click");
    await nextTick();

    expect(status.value).toBe("published");
    expect(wrapper.get('[role="dialog"]').text()).toContain("Visibility");
  });

  it("uses the panel width of the active filter", async () => {
    const status = ref<string>();
    const Host = defineComponent({
      setup() {
        return () =>
          h(VFilterBar, null, {
            default: () => [
              h(VFilterDropdown, {
                modelValue: status.value,
                "onUpdate:modelValue": (value?: string) => {
                  status.value = value;
                },
                label: "Status",
                panelWidth: "30rem",
                options: [{ label: "Published", value: "published" }],
              }),
            ],
          });
      },
    });
    const wrapper = mount(Host, {
      attachTo: document.body,
      global: {
        stubs: {
          Popover: VPopoverStub,
        },
      },
    });
    await nextTick();

    await wrapper.get("[data-filter-bar-trigger]").trigger("click");
    await nextTick();

    const statusRow = wrapper
      .findAll("button")
      .find((button) => button.text().includes("Status"));
    await statusRow!.trigger("click");
    await nextTick();

    expect(wrapper.get('[role="dialog"] > div').attributes("style")).toContain(
      "width: 30rem"
    );
  });

  it("keeps the selected option when deselectable is disabled", async () => {
    const status = ref<string>("published");
    const Host = defineComponent({
      setup() {
        return () =>
          h(VFilterBar, null, {
            default: () => [
              h(VFilterDropdown, {
                modelValue: status.value,
                "onUpdate:modelValue": (value?: string) => {
                  status.value = value;
                },
                label: "Status",
                deselectable: false,
                options: [{ label: "Published", value: "published" }],
              }),
            ],
          });
      },
    });
    const wrapper = mount(Host, {
      attachTo: document.body,
      global: {
        stubs: {
          Popover: VPopoverStub,
        },
      },
    });
    await nextTick();

    await wrapper.get("[data-filter-bar-trigger]").trigger("click");
    await nextTick();

    const statusRow = wrapper
      .findAll("button")
      .find((button) => button.text().includes("Status"));
    await statusRow!.trigger("click");
    await nextTick();

    const published = wrapper
      .findAll('[role="option"]')
      .find((option) => option.text().includes("Published"));
    await published!.trigger("click");

    expect(status.value).toBe("published");
  });

  it("clears all registered filters from the leading button", async () => {
    const { wrapper, status, visible } = mountBar({
      status: "published",
      visible: "public",
    });
    const filterBar = wrapper.findComponent(VFilterBar);

    await nextTick();
    const clearButton = wrapper.get("[data-filter-bar-clear] button");

    expect(clearButton.classes()).toContain("btn-sm");

    await clearButton.trigger("click");

    expect(status.value).toBeUndefined();
    expect(visible.value).toBeUndefined();
    expect(filterBar.emitted("clear")).toHaveLength(1);
  });

  it("hides the clear button when no filter is active", () => {
    const { wrapper } = mountBar();

    expect(wrapper.find("[data-filter-bar-clear]").exists()).toBe(false);
  });

  it("includes external filters in the active count and accessible label", async () => {
    const { wrapper } = mountBar(
      { status: "published" },
      { hasExternalFilters: true, externalFilterCount: 2 }
    );
    const filterBar = wrapper.findComponent(VFilterBar);

    await nextTick();

    expect(
      wrapper.get("[data-filter-bar-trigger] .badge-indicator").text()
    ).toBe("3");
    expect(
      wrapper.get("[data-filter-bar-trigger]").attributes("aria-label")
    ).toBe("Filters, 3 active");
    expect(
      (filterBar.vm as unknown as { activeCount: number }).activeCount
    ).toBe(3);
    expect(
      (filterBar.vm as unknown as { hasFilters: boolean }).hasFilters
    ).toBe(true);
  });

  it("counts hasExternalFilters as one when externalFilterCount is omitted", async () => {
    const { wrapper } = mountBar(
      { status: "published" },
      { hasExternalFilters: true }
    );

    await nextTick();

    expect(
      wrapper.get("[data-filter-bar-trigger] .badge-indicator").text()
    ).toBe("2");
    expect(
      wrapper.get("[data-filter-bar-trigger]").attributes("aria-label")
    ).toBe("Filters, 2 active");
  });

  it("hides the unified trigger when no filter can be shown in the panel", async () => {
    const wrapper = mount(VFilterBar, {
      props: {
        hasExternalFilters: true,
        externalFilterCount: 2,
      },
      global: {
        stubs: {
          Popover: VPopoverStub,
        },
      },
    });

    await nextTick();

    expect(wrapper.find("[data-filter-bar-trigger]").exists()).toBe(false);
    expect(wrapper.find('[role="dialog"]').exists()).toBe(false);
    expect(wrapper.find("[data-filter-bar-clear]").exists()).toBe(true);
    expect(
      wrapper.get("[data-filter-bar-clear] button").attributes("disabled")
    ).toBeUndefined();

    await wrapper.get("[data-filter-bar-clear] button").trigger("click");

    expect(wrapper.emitted("clear")).toHaveLength(1);
  });

  it("treats externalFilterCount as active filters for the clear button", async () => {
    const wrapper = mount(VFilterBar, {
      props: {
        externalFilterCount: 2,
      },
      global: {
        stubs: {
          Popover: VPopoverStub,
        },
      },
    });

    await nextTick();

    const filterBar = wrapper.findComponent(VFilterBar);
    const clearButton = wrapper.get("[data-filter-bar-clear] button");

    expect(wrapper.find("[data-filter-bar-clear]").exists()).toBe(true);
    expect(wrapper.find("[data-filter-bar-trigger]").exists()).toBe(false);
    expect(clearButton.attributes("disabled")).toBeUndefined();
    expect(
      (filterBar.vm as unknown as { activeCount: number }).activeCount
    ).toBe(2);
    expect(
      (filterBar.vm as unknown as { clearDisabled: boolean }).clearDisabled
    ).toBe(false);

    await clearButton.trigger("click");

    expect(wrapper.emitted("clear")).toHaveLength(1);
  });

  it.each([
    ["en", "Status: Published. Open filter", "Visibility. Open filter"],
    ["es", "Status: Published. Abrir filtro", "Visibility. Abrir filtro"],
    ["zh-CN", "Status：Published，打开筛选", "Visibility，打开筛选"],
    ["zh-TW", "Status：Published，開啟篩選", "Visibility，開啟篩選"],
  ] as const)(
    "formats in-bar aria labels with %s punctuation",
    async (locale, activeLabel, inactiveLabel) => {
      setComponentsLocale(locale);
      const { wrapper } = mountBar({ status: "published" });
      await nextTick();

      const [statusTrigger, visibilityTrigger] = wrapper.findAll(
        "[data-filter-bar-inline] button"
      );

      expect(statusTrigger.attributes("aria-label")).toBe(activeLabel);
      expect(visibilityTrigger.attributes("aria-label")).toBe(inactiveLabel);
      expect(statusTrigger.attributes("aria-label")).not.toContain("。");
      expect(visibilityTrigger.attributes("aria-label")).not.toContain("。");
    }
  );

  it("disables disabled filters in the unified panel", async () => {
    const wrapper = mount(VFilterBar, {
      slots: {
        default: () => [
          h(VFilterDropdown, {
            label: "Status",
            disabled: true,
            options: [{ label: "Published", value: "published" }],
          }),
          h(VFilterDateRangeDropdown, {
            label: "Created at",
            disabled: true,
          }),
        ],
      },
      global: {
        stubs: {
          Popover: VPopoverStub,
          DateRangePickerPanel: {
            template: "<div data-date-range-panel>Calendar</div>",
          },
        },
      },
    });

    await nextTick();
    await wrapper.get("[data-filter-bar-trigger]").trigger("click");
    await nextTick();

    const dialog = wrapper.get('[role="dialog"]');
    const statusRow = dialog
      .findAll("button")
      .find((button) => button.text().includes("Status"));
    const dateRangeRow = dialog
      .findAll("button")
      .find((button) => button.text().includes("Created at"));

    expect(statusRow?.attributes("disabled")).toBeDefined();
    expect(dateRangeRow?.attributes("disabled")).toBeDefined();

    (statusRow!.element as HTMLButtonElement).click();
    (dateRangeRow!.element as HTMLButtonElement).click();
    await nextTick();

    expect(wrapper.find('[role="option"]').exists()).toBe(false);
    expect(wrapper.find("[data-date-range-panel]").exists()).toBe(false);
  });

  it("disables reset and blocks clearing when all active filters are locked", async () => {
    const status = ref("published");
    const range = ref<{ start?: string; end?: string }>({
      start: "2026-11-05",
      end: "2026-11-19",
    });
    const Host = defineComponent({
      setup() {
        return () =>
          h(VFilterBar, null, {
            default: () => [
              h(VFilterDropdown, {
                modelValue: status.value,
                "onUpdate:modelValue": (value?: string) => {
                  status.value = value;
                },
                label: "Status",
                disabled: true,
                options: [{ label: "Published", value: "published" }],
              }),
              h(VFilterDateRangeDropdown, {
                modelValue: range.value,
                "onUpdate:modelValue": (value?: {
                  start?: string;
                  end?: string;
                }) => {
                  range.value = value ?? {};
                },
                label: "Created at",
                readonly: true,
              }),
            ],
          });
      },
    });
    const wrapper = mount(Host, {
      attachTo: document.body,
      global: {
        stubs: {
          Popover: VPopoverStub,
          DateRangePickerPanel: {
            template: "<div data-date-range-panel />",
          },
        },
      },
    });

    await nextTick();

    const filterBar = wrapper.findComponent(VFilterBar);
    const reset = wrapper.get("[data-filter-bar-clear] button");

    expect(reset.attributes("disabled")).toBeDefined();
    expect(reset.classes()).not.toContain("group");
    expect(
      (filterBar.vm as unknown as { clearDisabled: boolean }).clearDisabled
    ).toBe(true);

    await reset.trigger("click");
    (filterBar.vm as unknown as { clearAll: () => void }).clearAll();

    expect(status.value).toBe("published");
    expect(range.value).toEqual({
      start: "2026-11-05",
      end: "2026-11-19",
    });
    expect(filterBar.emitted("clear")).toBeUndefined();
  });

  it("clears only clearable active filters when some are locked", async () => {
    const status = ref("published");
    const visibility = ref("public");
    const range = ref<{ start?: string; end?: string }>({
      start: "2026-11-05",
      end: "2026-11-19",
    });
    const Host = defineComponent({
      setup() {
        return () =>
          h(VFilterBar, null, {
            default: () => [
              h(VFilterDropdown, {
                modelValue: status.value,
                "onUpdate:modelValue": (value?: string) => {
                  status.value = value;
                },
                label: "Status",
                options: [{ label: "Published", value: "published" }],
              }),
              h(VFilterDropdown, {
                modelValue: visibility.value,
                "onUpdate:modelValue": (value?: string) => {
                  visibility.value = value;
                },
                label: "Visibility",
                disabled: true,
                options: [{ label: "Public", value: "public" }],
              }),
              h(VFilterDateRangeDropdown, {
                modelValue: range.value,
                "onUpdate:modelValue": (value?: {
                  start?: string;
                  end?: string;
                }) => {
                  range.value = value ?? {};
                },
                label: "Created at",
                readonly: true,
              }),
            ],
          });
      },
    });
    const wrapper = mount(Host, {
      attachTo: document.body,
      global: {
        stubs: {
          Popover: VPopoverStub,
          DateRangePickerPanel: {
            template: "<div data-date-range-panel />",
          },
        },
      },
    });

    await nextTick();

    const filterBar = wrapper.findComponent(VFilterBar);
    const reset = wrapper.get("[data-filter-bar-clear] button");

    expect(reset.attributes("disabled")).toBeUndefined();
    await reset.trigger("click");

    expect(status.value).toBeUndefined();
    expect(visibility.value).toBe("public");
    expect(range.value).toEqual({
      start: "2026-11-05",
      end: "2026-11-19",
    });
    expect(filterBar.emitted("clear")).toHaveLength(1);
  });

  it("keeps locked filters read-only in the unified panel", async () => {
    const value = ref<{ start?: string; end?: string }>({
      start: "2026-11-05",
      end: "2026-11-19",
    });
    const Host = defineComponent({
      setup() {
        return () =>
          h(VFilterBar, null, {
            default: () => [
              h(VFilterDateRangeDropdown, {
                label: "Created at",
                modelValue: value.value,
                readonly: true,
              }),
              h(VFilterDateRangeDropdown, {
                label: "Updated at",
                modelValue: value.value,
                disabled: true,
              }),
            ],
          });
      },
    });
    const wrapper = mount(Host, {
      attachTo: document.body,
      global: {
        stubs: {
          Popover: VPopoverStub,
          DateRangePickerPanel: {
            template: "<div data-date-range-panel />",
          },
        },
      },
    });
    await nextTick();

    await wrapper.get("[data-filter-bar-trigger]").trigger("click");
    await nextTick();

    const disabledRow = wrapper
      .findAll('[role="dialog"] button')
      .find((button) => button.text().includes("Updated at"));
    expect(disabledRow?.attributes("disabled")).toBeDefined();

    const readonlyRow = wrapper
      .findAll('[role="dialog"] button')
      .find((button) => button.text().includes("Created at"));
    await readonlyRow!.trigger("click");
    await nextTick();

    const clear = wrapper
      .findAll('[role="dialog"] button')
      .find((button) => button.text() === "Clear");
    expect(clear?.attributes("disabled")).toBeDefined();
    expect(clear?.classes()).toContain("disabled:opacity-disabled");

    await clear?.trigger("click");
    expect(value.value).toEqual({
      start: "2026-11-05",
      end: "2026-11-19",
    });
  });

  it("keeps filters visible and wraps them in inline mode", () => {
    const { wrapper } = mountBar({}, { mode: "inline" });
    const inline = wrapper.get("[data-filter-bar-inline]");

    expect(inline.classes()).toContain("flex");
    expect(inline.classes()).not.toContain("hidden");
    expect(inline.classes()).toContain("flex-wrap");
    expect(wrapper.find("[data-filter-bar-trigger]").exists()).toBe(false);
  });

  it("applies custom spacing to the inline row", () => {
    const { wrapper } = mountBar({}, { spacing: "lg" });

    expect(
      wrapper.get("[data-filter-bar-inline]").attributes("style")
    ).toContain("gap: 12px");
  });

  it("supports external filters and a custom clear slot", async () => {
    const wrapper = mount(VFilterBar, {
      props: {
        mode: "inline",
        hasExternalFilters: true,
      },
      slots: {
        clear: ({ clear }: { clear: () => void }) =>
          h(
            "button",
            {
              "data-testid": "custom-clear",
              onClick: clear,
            },
            "Clear"
          ),
      },
      global: {
        stubs: {
          Popover: VPopoverStub,
        },
      },
    });

    expect(wrapper.find('[data-testid="custom-clear"]').exists()).toBe(true);
    expect(wrapper.find("[data-filter-bar-clear]").exists()).toBe(true);

    await wrapper.get('[data-testid="custom-clear"]').trigger("click");

    expect(wrapper.emitted("clear")).toHaveLength(1);
  });

  it("emits clear when clearAll is called programmatically", () => {
    const wrapper = mount(VFilterBar);

    (wrapper.vm as unknown as { clearAll: () => void }).clearAll();

    expect(wrapper.emitted("clear")).toHaveLength(1);
  });

  it("opens a date range filter from the unified panel", async () => {
    const value = ref<{ start?: string; end?: string }>();

    const Host = defineComponent({
      setup() {
        return () =>
          h(VFilterBar, null, {
            default: () => [
              h(VFilterDateRangeDropdown, {
                label: "Created at",
                modelValue: value.value,
                "onUpdate:modelValue": (next?: {
                  start?: string;
                  end?: string;
                }) => {
                  value.value = next;
                },
              }),
            ],
          });
      },
    });

    const wrapper = mount(Host, {
      attachTo: document.body,
      global: {
        stubs: {
          Popover: VPopoverStub,
          DateRangePickerPanel: {
            template: "<div data-date-range-panel>Calendar</div>",
          },
        },
      },
    });
    await nextTick();

    await wrapper.get("[data-filter-bar-trigger]").trigger("click");
    await nextTick();

    const dateRangeRow = wrapper
      .findAll("button")
      .find((button) => button.text().includes("Created at"));
    await dateRangeRow!.trigger("click");
    await nextTick();

    expect(wrapper.find("[data-date-range-panel]").exists()).toBe(true);
  });
});
