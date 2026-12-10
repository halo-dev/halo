import type { Meta, StoryObj } from "@storybook/vue3-vite";
import { ref } from "vue";
import { VListToolbar } from ".";
import { VFilterDropdown } from "../filter";

const visibilityOptions = [
  { label: "Public", value: "public" },
  { label: "Private", value: "private" },
];

const meta = {
  title: "Components/ListToolbar",
  component: VListToolbar,
  tags: ["autodocs"],
  args: {
    selectable: true,
    selectedCount: 0,
    itemCount: 3,
    refreshable: true,
    refreshing: false,
    filterCollapsible: true,
    batchActionsPlacement: "inline",
  },
  argTypes: {
    selectedCount: {
      control: { type: "number", min: 0, max: 3 },
    },
    itemCount: {
      control: { type: "number", min: 0, max: 3 },
    },
    batchActionsPlacement: {
      control: { type: "radio" },
      options: ["inline", "action-bar"],
    },
  },
  render: (args) => ({
    components: { VFilterDropdown, VListToolbar },
    setup() {
      const visibility = ref<string>();
      const batchActions = [
        {
          label: "Publish",
          onClick: () => undefined,
        },
        {
          label: "Delete",
          color: "danger" as const,
          onClick: () => undefined,
        },
      ];

      return {
        args,
        batchActions,
        visibility,
        visibilityOptions,
      };
    },
    template: `
      <div class="max-w-5xl p-4">
        <VListToolbar v-bind="args" :batch-actions="batchActions">
          <template #search>
            <input
              class="border-input bg-surface text-foreground rounded-base h-[var(--ui-control-height-md)] w-full max-w-64 border px-[var(--ui-control-padding-x-md)] text-[length:var(--ui-control-font-size-md)]"
              placeholder="Search"
              type="search"
            />
          </template>
          <template #filters>
            <VFilterDropdown
              v-model="visibility"
              label="Visibility"
              show-clear-option
              clear-label="All"
              :options="visibilityOptions"
            />
          </template>
        </VListToolbar>
      </div>
    `,
  }),
} satisfies Meta<typeof VListToolbar>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};

export const BatchActions: Story = {
  args: {
    selectedCount: 2,
  },
};

export const WithActionBar: Story = {
  args: {
    selectedCount: 2,
    batchActionsPlacement: "action-bar",
  },
};
