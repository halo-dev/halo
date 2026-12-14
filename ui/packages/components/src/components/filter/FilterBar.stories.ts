import type { Meta, StoryObj } from "@storybook/vue3-vite";
import { computed, ref } from "vue";
import {
  VFilterBar,
  VFilterBarItem,
  VFilterDateRangeDropdown,
  VFilterDropdown,
  type FilterDropdownOption,
} from ".";
import type { DateRangeValue } from "../date-picker/types";
import { VPopover } from "../popover";

const visibilityOptions: FilterDropdownOption[] = [
  { label: "Public", value: "public" },
  { label: "Private", value: "private" },
];

const categoryOptions: FilterDropdownOption[] = [
  { label: "Product", value: "product" },
  { label: "Engineering", value: "engineering" },
  { label: "Design", value: "design" },
];

const tagOptions: FilterDropdownOption[] = [
  { label: "Release", value: "release" },
  { label: "Guide", value: "guide" },
  { label: "Plugin", value: "plugin" },
];

const authorOptions: FilterDropdownOption[] = [
  { label: "ruibaby", value: "ruibaby", description: "Halo maintainer" },
  { label: "Copilot", value: "copilot", description: "GitHub" },
  { label: "1lck", value: "1lck", description: "Lichenkang" },
];

const priorityOptions: FilterDropdownOption[] = [
  { label: "High", value: "high" },
  { label: "Normal", value: "normal" },
  { label: "Low", value: "low" },
];

const meta = {
  title: "Components/FilterBar",
  component: VFilterBar,
  tags: ["autodocs"],
  render: (args) => ({
    components: { VFilterBar, VFilterDropdown },
    setup() {
      const visibility = ref<string>();
      const category = ref<string>();
      const tag = ref<string>();
      const author = ref<string>();

      return {
        args,
        visibility,
        category,
        tag,
        author,
        visibilityOptions,
        categoryOptions,
        tagOptions,
        authorOptions,
      };
    },
    template: `
      <div class="max-w-4xl p-4">
        <VFilterBar v-bind="args">
          <VFilterDropdown
            v-model="visibility"
            label="Visibility"
            show-clear-option
            clear-label="All"
            :options="visibilityOptions"
          />
          <VFilterDropdown
            v-model="category"
            label="Category"
            searchable
            :options="categoryOptions"
          />
          <VFilterDropdown
            v-model="tag"
            label="Tag"
            searchable
            :options="tagOptions"
          />
          <VFilterDropdown
            v-model="author"
            label="Author"
            searchable
            :options="authorOptions"
          />
        </VFilterBar>
      </div>
    `,
  }),
} satisfies Meta<typeof VFilterBar>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Responsive: Story = {};

export const Inline: Story = {
  args: {
    mode: "inline",
  },
};

export const WithDateRange: Story = {
  render: (args) => ({
    components: { VFilterBar, VFilterDateRangeDropdown, VFilterDropdown },
    setup() {
      const status = ref<string>();
      const createdAt = ref<DateRangeValue>();

      return {
        args,
        status,
        createdAt,
      };
    },
    template: `
      <div class="max-w-4xl p-4">
        <VFilterBar v-bind="args">
          <VFilterDropdown
            v-model="status"
            label="Status"
            :options="[
              { label: 'Published', value: 'published' },
              { label: 'Draft', value: 'draft' },
            ]"
          />
          <VFilterDateRangeDropdown
            v-model="createdAt"
            label="Created at"
          />
        </VFilterBar>
      </div>
    `,
  }),
};

export const WithDateTimeRange: Story = {
  render: (args) => ({
    components: { VFilterBar, VFilterDateRangeDropdown },
    setup() {
      const createdAt = ref<DateRangeValue>();

      return {
        args,
        createdAt,
      };
    },
    template: `
      <div class="max-w-4xl p-4">
        <VFilterBar v-bind="args">
          <VFilterDateRangeDropdown
            v-model="createdAt"
            label="Created at"
            mode="datetime-range"
          />
        </VFilterBar>
      </div>
    `,
  }),
};

export const WithCustomFilter: Story = {
  render: (args) => ({
    components: { VFilterBar, VFilterBarItem, VFilterDropdown, VPopover },
    setup() {
      const visibility = ref<string>();
      const priority = ref<string>();
      const priorityOpen = ref(false);
      const priorityLabel = computed(
        () =>
          priorityOptions.find((option) => option.value === priority.value)
            ?.label
      );

      function selectPriority(value: string | number | boolean | undefined) {
        priority.value = value === undefined ? undefined : String(value);
        priorityOpen.value = false;
      }

      return {
        args,
        priority,
        priorityOpen,
        priorityLabel,
        priorityOptions,
        selectPriority,
        visibility,
        visibilityOptions,
      };
    },
    template: `
      <div class="max-w-4xl p-4">
        <VFilterBar v-bind="args">
          <VFilterDropdown
            v-model="visibility"
            label="Visibility"
            show-clear-option
            clear-label="All"
            :options="visibilityOptions"
          />
          <VFilterBarItem
            label="Priority"
            :active="!!priority"
            :summary="priorityLabel"
            @clear="priority = undefined"
          >
            <VPopover v-model:open="priorityOpen" placement="bottom-start" :offset="4">
              <button
                type="button"
                class="inline-flex h-[var(--ui-control-height-sm)] cursor-pointer select-none items-center gap-1 whitespace-nowrap rounded-base px-1.5 text-xs leading-none transition-colors focus:outline-hidden focus-visible:ring-2 focus-visible:ring-ring disabled:cursor-not-allowed disabled:opacity-disabled"
                :class="
                  priority
                    ? 'bg-primary/8 text-foreground font-medium'
                    : 'text-foreground-secondary hover:bg-surface-muted hover:text-foreground'
                "
                aria-haspopup="dialog"
                :aria-expanded="priorityOpen"
              >
                <span class="text-foreground-muted">Priority</span>
                <span v-if="priorityLabel" class="text-foreground font-medium">
                  {{ priorityLabel }}
                </span>
              </button>
              <template #content>
                <div class="w-48 p-1">
                  <button
                    v-for="option in priorityOptions"
                    :key="option.value"
                    type="button"
                    class="hover:bg-surface-muted flex w-full items-center rounded-sm px-2.5 py-2 text-left text-sm text-foreground"
                    @click="selectPriority(option.value)"
                  >
                    {{ option.label }}
                  </button>
                </div>
              </template>
            </VPopover>
            <template #panel="{ close }">
              <div class="p-1.5">
                <button
                  v-for="option in priorityOptions"
                  :key="option.value"
                  type="button"
                  class="hover:bg-surface-muted flex w-full items-center rounded-sm px-2.5 py-2 text-left text-sm transition-colors"
                  :class="
                    priority === option.value
                      ? 'text-foreground font-medium'
                      : 'text-foreground-secondary'
                  "
                  @click="selectPriority(option.value); close()"
                >
                  {{ option.label }}
                </button>
              </div>
            </template>
          </VFilterBarItem>
        </VFilterBar>
      </div>
    `,
  }),
};
