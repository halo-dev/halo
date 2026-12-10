import type { Meta, StoryObj } from "@storybook/vue3-vite";
import { VActionBar } from ".";
import {
  IconClose,
  IconDeleteBin,
  IconListSettings,
  IconSave,
  IconSendPlaneFill,
  IconStopCircle,
} from "../../icons/icons";
import { VButton } from "../button";

const meta: Meta<typeof VActionBar> = {
  title: "Components/ActionBar",
  component: VActionBar,
  tags: ["autodocs"],
  render: (args) => ({
    components: {
      IconClose,
      IconDeleteBin,
      IconListSettings,
      IconSave,
      IconSendPlaneFill,
      IconStopCircle,
      VActionBar,
      VButton,
    },
    setup() {
      return { args };
    },
    template: `
      <div class="max-w-2xl space-y-2 text-sm text-foreground-secondary">
        <p>Select rows in a list to reveal the floating action bar.</p>
        <p>The bar stays centered in the content area and clears the selection when closed or when Escape is pressed.</p>
      </div>
      <VActionBar v-bind="args">
        <VButton color="primary" variant="soft">
          <template #icon><IconSendPlaneFill /></template>
          Publish
        </VButton>
        <VButton variant="ghost">
          <template #icon><IconStopCircle /></template>
          Unpublish
        </VButton>
        <VButton variant="ghost">
          <template #icon><IconListSettings /></template>
          Settings
        </VButton>
        <VButton color="danger" variant="ghost">
          <template #icon><IconDeleteBin /></template>
          Delete
        </VButton>
      </VActionBar>
    `,
  }),
  args: {
    open: true,
    count: 3,
    allSelected: false,
  },
};

export default meta;
type Story = StoryObj<typeof VActionBar>;

export const Default: Story = {};

export const CustomSummary: Story = {
  args: {
    open: true,
    count: undefined,
    allSelected: undefined,
    ariaLabel: "Form actions",
  },
  render: (args) => ({
    components: {
      IconClose,
      IconSave,
      VActionBar,
      VButton,
    },
    setup() {
      return { args };
    },
    template: `
      <VActionBar v-bind="args">
        <template #summary>Unsaved changes</template>
        <VButton color="primary" variant="soft">
          <template #icon><IconSave /></template>
          Save
        </VButton>
        <VButton color="danger" variant="ghost">
          <template #icon><IconClose /></template>
          Discard
        </VButton>
      </VActionBar>
    `,
  }),
};
