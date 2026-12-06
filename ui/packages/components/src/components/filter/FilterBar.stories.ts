import type { Meta, StoryObj } from "@storybook/vue3-vite";
import { ref } from "vue";
import { VFilterBar, VFilterDropdown, type FilterDropdownOption } from ".";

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
