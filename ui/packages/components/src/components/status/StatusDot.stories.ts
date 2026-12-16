import type { Meta, StoryObj } from "@storybook/vue3-vite";
import { VStatusDot } from ".";
import { VSpace } from "../space";

const meta: Meta<typeof VStatusDot> = {
  title: "Components/StatusDot",
  component: VStatusDot,
  tags: ["autodocs"],
  render: (args) => ({
    components: { VStatusDot },
    setup() {
      return { args };
    },
    template: `
      <VStatusDot
        :color="args.color"
        :custom-color="args.customColor"
        :text="args.text"
        :animate="args.animate"
        :size="args.size"
        :label="args.label"
        :title="args.title"
      />
    `,
  }),
  argTypes: {
    color: {
      control: { type: "select" },
      options: ["neutral", "primary", "success", "warning", "info", "danger"],
    },
    size: {
      control: { type: "select" },
      options: ["sm", "md"],
    },
    animate: {
      control: { type: "boolean" },
    },
    customColor: {
      control: { type: "color" },
    },
    label: {
      control: { type: "text" },
      description:
        "Accessible name of the dot, which is also rendered as its tooltip. Only output to the DOM when no visible text is provided.",
    },
  },
  args: {
    color: "success",
    text: "运行中",
    animate: false,
    size: "md",
  },
};

export default meta;
type Story = StoryObj<typeof VStatusDot>;

export const Default: Story = {};

export const Colors: Story = {
  render: () => ({
    components: { VSpace, VStatusDot },
    template: `
      <VSpace direction="column" align="start" spacing="sm">
        <VStatusDot color="neutral" text="已归档" />
        <VStatusDot color="primary" text="已启用" />
        <VStatusDot color="success" text="已发布" />
        <VStatusDot color="warning" text="等待审核" />
        <VStatusDot color="info" text="同步中" animate />
        <VStatusDot color="danger" text="同步失败" />
      </VSpace>
    `,
  }),
};

export const Sizes: Story = {
  render: () => ({
    components: { VSpace, VStatusDot },
    template: `
      <VSpace direction="column" align="start" spacing="sm">
        <VStatusDot size="sm" text="小尺寸" />
        <VStatusDot size="md" text="默认尺寸" />
      </VSpace>
    `,
  }),
};

export const CustomColor: Story = {
  args: {
    customColor: "#8B5CF6",
    text: "自定义颜色",
  },
};

export const Label: Story = {
  render: () => ({
    components: { VSpace, VStatusDot },
    template: `
      <VSpace direction="column" align="start" spacing="sm">
        <VStatusDot color="info" animate label="发布中，悬停查看提示" />
        <VStatusDot color="warning" animate label="删除中，悬停查看提示" />
      </VSpace>
    `,
  }),
};

export const Realtime: Story = {
  args: {
    color: "success",
    text: "实时同步中",
    animate: true,
  },
};
