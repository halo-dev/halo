import type { Meta, StoryObj } from "@storybook/vue3-vite";
import { VActionBar } from ".";
import { IconDeleteBin, IconSendPlaneFill } from "../../icons/icons";
import { VButton } from "../button";

const meta: Meta<typeof VActionBar> = {
  title: "Components/ActionBar",
  component: VActionBar,
  tags: ["autodocs"],
  render: (args) => ({
    components: {
      IconDeleteBin,
      IconSendPlaneFill,
      VActionBar,
      VButton,
    },
    setup() {
      return { args };
    },
    template: `
      <div class="max-w-2xl space-y-2 text-sm text-foreground-secondary">
        <p>Select rows in a list to reveal the floating action bar.</p>
        <p>The bar stays centered in the content area and clears the selection when closed.</p>
      </div>
      <VActionBar v-bind="args">
        <VButton size="sm" variant="soft" color="primary">
          <template #icon><IconSendPlaneFill /></template>
          Publish
        </VButton>
        <VButton size="sm" variant="soft" color="danger">
          <template #icon><IconDeleteBin /></template>
          Delete
        </VButton>
      </VActionBar>
    `,
  }),
  args: {
    open: true,
    count: 3,
  },
};

export default meta;
type Story = StoryObj<typeof VActionBar>;

export const Default: Story = {};

export const CustomSummary: Story = {
  args: {
    open: true,
    count: undefined,
    ariaLabel: "Form actions",
  },
  render: (args) => ({
    components: {
      VActionBar,
      VButton,
    },
    setup() {
      return { args };
    },
    template: `
      <VActionBar v-bind="args">
        <template #summary>Unsaved changes</template>
        <VButton size="sm" variant="soft" color="primary">Save</VButton>
        <VButton size="sm" variant="soft" color="warning">Discard</VButton>
      </VActionBar>
    `,
  }),
};
