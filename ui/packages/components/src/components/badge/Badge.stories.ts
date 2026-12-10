import type { Meta, StoryObj } from "@storybook/vue3-vite";
import { IconTimerLine } from "@/icons/icons";
import { VBadge } from ".";
import { VAvatar } from "../avatar";
import { VSpace } from "../space";

const meta: Meta<typeof VBadge> = {
  title: "Components/Badge",
  component: VBadge,
  tags: ["autodocs"],
  parameters: {
    controls: { exclude: ["overlay", "content"] },
  },
  render: (args) => ({
    components: { IconTimerLine, VAvatar, VBadge },
    setup() {
      return { args };
    },
    template: `
      <div style="display: inline-flex; padding: 24px">
        <VBadge
          v-if="args.overlay"
          :color="args.color"
          :variant="args.variant"
          :size="args.size"
          :count="args.dot || args.content ? undefined : args.count"
          :max="args.max"
          :show-zero="args.showZero"
          :dot="args.dot"
          :rounded="args.rounded"
          :ring="args.ring"
          :label="args.label"
        >
          <template v-if="args.content" #content>
            <IconTimerLine />
          </template>
          <VAvatar alt="Halo User" />
        </VBadge>
        <VBadge
          v-else
          :color="args.color"
          :variant="args.variant"
          :size="args.size"
          :count="args.dot || args.content ? undefined : args.count"
          :max="args.max"
          :show-zero="args.showZero"
          :dot="args.dot"
          :rounded="args.rounded"
          :label="args.label"
        >
          <template v-if="args.content" #content>
            <IconTimerLine />
          </template>
        </VBadge>
      </div>
    `,
  }),
  argTypes: {
    color: {
      control: { type: "select" },
      options: ["neutral", "primary", "success", "warning", "info", "danger"],
    },
    variant: {
      control: { type: "select" },
      options: ["solid", "soft", "outline"],
    },
    size: {
      control: { type: "select" },
      options: ["xs", "sm", "md"],
    },
    count: {
      control: { type: "number" },
    },
    max: {
      control: { type: "number" },
    },
    showZero: {
      control: { type: "boolean" },
    },
    dot: {
      control: { type: "boolean" },
    },
    rounded: {
      control: { type: "boolean" },
    },
    ring: {
      control: { type: "boolean" },
    },
    label: {
      control: { type: "text" },
    },
    overlay: {
      control: { type: "boolean" },
      table: { disable: true },
    },
    content: {
      control: { type: "boolean" },
      table: { disable: true },
    },
  },
  args: {
    color: "danger",
    variant: "solid",
    size: "sm",
    count: 5,
    max: 99,
    showZero: false,
    dot: false,
    rounded: true,
    ring: true,
    label: undefined,
    overlay: true,
    content: false,
  },
};

export default meta;
type Story = StoryObj<typeof VBadge>;

export const Default: Story = {};

export const Standalone: Story = {
  args: {
    color: "neutral",
    variant: "soft",
    count: 128,
    rounded: false,
    ring: false,
    overlay: false,
  },
};

export const Text: Story = {
  args: {
    color: "neutral",
    variant: "soft",
    count: "New",
    rounded: false,
    ring: false,
    overlay: false,
  },
};

export const Counts: Story = {
  render: () => ({
    components: { VBadge, VSpace },
    template: `
      <VSpace direction="column" align="start" spacing="sm">
        <VSpace align="center" spacing="sm">
          <VBadge :count="0" />
          <VBadge :count="0" show-zero />
          <VBadge :count="5" />
          <VBadge :count="99" />
          <VBadge :count="150" />
        </VSpace>
        <VSpace align="center" spacing="sm">
          <VBadge :count="0" color="primary" variant="soft" />
          <VBadge :count="12" color="primary" variant="soft" />
          <VBadge :count="150" color="danger" variant="solid" />
          <VBadge :count="8" color="warning" variant="soft" />
        </VSpace>
      </VSpace>
    `,
  }),
};

export const Dots: Story = {
  render: () => ({
    components: { VAvatar, VBadge, VSpace },
    template: `
      <VSpace direction="column" align="start" spacing="md">
        <VSpace align="center" spacing="sm">
          <VBadge dot color="success" />
          <VBadge dot color="warning" />
          <VBadge dot color="danger" />
          <VBadge dot color="neutral" variant="outline" />
        </VSpace>
        <VSpace align="center" spacing="md">
          <VBadge dot color="success" ring>
            <VAvatar alt="Halo User" />
          </VBadge>
          <VBadge dot color="warning" ring>
            <VAvatar alt="Halo User" />
          </VBadge>
          <VBadge dot color="danger" ring>
            <VAvatar alt="Halo User" />
          </VBadge>
        </VSpace>
      </VSpace>
    `,
  }),
};

export const Content: Story = {
  render: () => ({
    components: { IconTimerLine, VAvatar, VBadge, VSpace },
    template: `
      <VSpace align="center" spacing="md">
        <VBadge color="danger" variant="solid" label="定时发布" ring>
          <template #content><IconTimerLine /></template>
          <VAvatar alt="Halo User" />
        </VBadge>
        <VBadge color="info" variant="soft" label="定时发布" ring>
          <template #content><IconTimerLine /></template>
          <VAvatar alt="Halo User" />
        </VBadge>
      </VSpace>
    `,
  }),
};

export const Colors: Story = {
  render: () => ({
    components: { VBadge, VSpace },
    template: `
      <VSpace direction="column" align="start" spacing="sm">
        <VSpace align="center" spacing="sm">
          <VBadge :count="12" color="neutral" variant="soft" />
          <VBadge :count="12" color="primary" variant="soft" />
          <VBadge :count="12" color="success" variant="soft" />
          <VBadge :count="12" color="warning" variant="soft" />
          <VBadge :count="12" color="info" variant="soft" />
          <VBadge :count="12" color="danger" variant="soft" />
        </VSpace>
        <VSpace align="center" spacing="sm">
          <VBadge :count="12" color="neutral" variant="solid" />
          <VBadge :count="12" color="primary" variant="solid" />
          <VBadge :count="12" color="success" variant="solid" />
          <VBadge :count="12" color="warning" variant="solid" />
          <VBadge :count="12" color="info" variant="solid" />
          <VBadge :count="12" color="danger" variant="solid" />
        </VSpace>
        <VSpace align="center" spacing="sm">
          <VBadge :count="12" color="neutral" variant="outline" />
          <VBadge :count="12" color="primary" variant="outline" />
          <VBadge :count="12" color="success" variant="outline" />
          <VBadge :count="12" color="warning" variant="outline" />
          <VBadge :count="12" color="info" variant="outline" />
          <VBadge :count="12" color="danger" variant="outline" />
        </VSpace>
      </VSpace>
    `,
  }),
};

export const Sizes: Story = {
  render: () => ({
    components: { VBadge, VSpace },
    template: `
      <VSpace direction="column" align="start" spacing="sm">
        <VSpace align="center" spacing="sm">
          <VBadge :count="8" size="xs" />
          <VBadge :count="8" size="sm" />
          <VBadge :count="8" size="md" />
        </VSpace>
        <VSpace align="center" spacing="sm">
          <VBadge :count="150" size="xs" />
          <VBadge :count="150" size="sm" />
          <VBadge :count="150" size="md" />
        </VSpace>
        <VSpace align="center" spacing="sm">
          <VBadge dot size="xs" />
          <VBadge dot size="sm" />
          <VBadge dot size="md" />
        </VSpace>
      </VSpace>
    `,
  }),
};
