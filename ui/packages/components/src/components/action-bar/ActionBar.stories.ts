import type { Meta, StoryObj } from "@storybook/vue3-vite";
import { VActionBar } from ".";
import {
  IconClose,
  IconDeleteBin,
  IconSave,
  IconSendPlaneFill,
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
      IconSave,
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
        <VButton
          label="Publish"
          color="primary"
          variant="solid"
          shape="circle"
        >
          <template #icon><IconSendPlaneFill /></template>
        </VButton>
        <VButton label="Delete" color="danger" variant="soft" shape="circle">
          <template #icon><IconDeleteBin /></template>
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
        <VButton label="Save" color="primary" variant="solid" shape="circle">
          <template #icon><IconSave /></template>
        </VButton>
        <VButton label="Discard" color="warning" variant="ghost" shape="circle">
          <template #icon><IconClose /></template>
        </VButton>
      </VActionBar>
    `,
  }),
};
