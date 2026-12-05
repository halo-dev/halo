import type { Meta, StoryObj } from "@storybook/vue3-vite";
import { computed, ref } from "vue";
import {
  VFilterBar,
  VFilterDropdown,
  VFilterTabs,
  type FilterDropdownOption,
  type FilterTabItem,
} from ".";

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
    components: { VFilterBar, VFilterDropdown, VFilterTabs },
    setup() {
      const status = ref("all");
      const visibility = ref<string>();
      const category = ref<string>();
      const tag = ref<string>();
      const author = ref<string>();

      const statusTabs = computed<FilterTabItem[]>(() => [
        { label: "All", value: "all", count: 12 },
        { label: "Published", value: "published", count: 8 },
        { label: "Draft", value: "draft", count: 3 },
        { label: "Scheduled", value: "scheduled", count: 1 },
      ]);

      return {
        args,
        status,
        statusTabs,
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
      <div class="flex flex-col gap-6 p-4">
        <div class="w-[46rem] max-w-full">
          <VFilterBar v-bind="args">
            <template #start>
              <VFilterTabs v-model="status" :items="statusTabs" />
            </template>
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
        <div class="w-[32rem] max-w-full">
          <VFilterBar v-bind="args">
            <template #start>
              <VFilterTabs v-model="status" :items="statusTabs" />
            </template>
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
      </div>
    `,
  }),
} satisfies Meta<typeof VFilterBar>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Adaptive: Story = {};
