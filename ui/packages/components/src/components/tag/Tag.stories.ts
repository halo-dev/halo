import type { Meta, StoryObj } from "@storybook/vue3-vite";
import { IconSettings } from "@/icons/icons";
import { VTag } from ".";
import { VSpace } from "../space";

const meta: Meta<typeof VTag> = {
  title: "Components/Tag",
  component: VTag,
  tags: ["autodocs"],
  parameters: {
    controls: { exclude: ["theme", "checked", "defaultChecked", "styles"] },
  },
  render: (args) => ({
    components: { IconSettings, VTag },
    setup() {
      return { args };
    },
    template: `
      <VTag
        :color="args.color"
        :custom-color="args.customColor"
        :size="args.size"
        :variant="args.variant"
        :dot="args.dot"
        :rounded="args.rounded"
        :closable="args.closable"
        :disabled="args.disabled"
        :clickable="args.clickable"
        :checkable="args.checkable"
        :max-width="args.maxWidth"
        :title="args.title"
      >
        <template v-if="args.withIcon" #leftIcon>
          <IconSettings />
        </template>
        {{ args.label }}
      </VTag>
    `,
  }),
  argTypes: {
    color: {
      control: { type: "select" },
      options: ["primary", "neutral", "success", "warning", "info", "danger"],
    },
    size: {
      control: { type: "select" },
      options: ["xs", "sm", "md", "lg", "xl"],
    },
    variant: {
      control: { type: "select" },
      options: ["solid", "outline", "soft"],
    },
    rounded: {
      control: { type: "boolean" },
    },
    dot: {
      control: { type: "boolean" },
    },
    closable: {
      control: { type: "boolean" },
    },
    disabled: {
      control: { type: "boolean" },
    },
    clickable: {
      control: { type: "boolean" },
    },
    checkable: {
      control: { type: "boolean" },
    },
    maxWidth: {
      control: { type: "text" },
    },
    customColor: {
      control: { type: "color" },
    },
    title: {
      control: { type: "text" },
    },
    withIcon: {
      control: { type: "boolean" },
    },
  },
  args: {
    label: "默认",
    color: "neutral",
    size: "md",
    variant: "outline",
    dot: false,
    rounded: false,
    closable: false,
    disabled: false,
    clickable: false,
    checkable: false,
    maxWidth: "12rem",
    customColor: undefined,
    title: undefined,
    withIcon: false,
  },
};

export default meta;
type Story = StoryObj<typeof VTag>;

export const Default: Story = {};

export const LegacyTheme: Story = {
  parameters: {
    controls: { disable: true },
  },
  render: () => ({
    components: { VSpace, VTag },
    template: `
      <VSpace align="center" spacing="sm">
        <VTag theme="primary">旧版 theme</VTag>
        <VTag theme="success">旧版 theme</VTag>
      </VSpace>
    `,
  }),
};

export const Themes: Story = {
  render: () => ({
    components: { VSpace, VTag },
    template: `
      <VSpace direction="column" align="start" spacing="sm">
        <VSpace spacing="sm">
          <VTag>草稿</VTag>
          <VTag color="primary">已发布</VTag>
          <VTag color="neutral" variant="solid">置顶</VTag>
          <VTag color="danger">审核失败</VTag>
          <VTag color="success">运行中</VTag>
          <VTag color="warning">待审核</VTag>
          <VTag color="info">计划发布</VTag>
        </VSpace>
        <VSpace spacing="sm">
          <VTag variant="soft">草稿</VTag>
          <VTag color="primary" variant="soft">已发布</VTag>
          <VTag color="neutral" variant="soft">置顶</VTag>
          <VTag color="danger" variant="soft">审核失败</VTag>
          <VTag color="success" variant="soft">运行中</VTag>
          <VTag color="warning" variant="soft">待审核</VTag>
          <VTag color="info" variant="soft">计划发布</VTag>
        </VSpace>
        <VSpace spacing="sm">
          <VTag variant="outline">草稿</VTag>
          <VTag color="primary" variant="outline">已发布</VTag>
          <VTag color="neutral" variant="outline">置顶</VTag>
          <VTag color="danger" variant="outline">审核失败</VTag>
          <VTag color="success" variant="outline">运行中</VTag>
          <VTag color="warning" variant="outline">待审核</VTag>
          <VTag color="info" variant="outline">计划发布</VTag>
        </VSpace>
      </VSpace>
    `,
  }),
};

export const WithDot: Story = {
  render: () => ({
    components: { VSpace, VTag },
    template: `
      <VSpace direction="column" align="start" spacing="sm">
        <VSpace align="center" spacing="sm">
          <VTag dot color="success" variant="soft">已发布</VTag>
          <VTag dot color="neutral" variant="soft">草稿</VTag>
          <VTag dot color="warning" variant="soft">待审核</VTag>
        </VSpace>
        <VSpace align="center" spacing="sm">
          <VTag dot color="success" variant="outline">已发布</VTag>
          <VTag dot color="danger" variant="outline">审核失败</VTag>
          <VTag dot color="info" variant="outline">计划发布</VTag>
        </VSpace>
        <VSpace align="center" spacing="sm">
          <VTag dot size="xs" color="success" variant="soft">xs</VTag>
          <VTag dot size="sm" color="success" variant="soft">sm</VTag>
          <VTag dot size="md" color="success" variant="soft">md</VTag>
          <VTag dot size="lg" color="success" variant="soft">lg</VTag>
          <VTag dot size="xl" color="success" variant="soft">xl</VTag>
        </VSpace>
      </VSpace>
    `,
  }),
};

export const Sizes: Story = {
  render: () => ({
    components: { IconSettings, VSpace, VTag },
    template: `
      <VSpace direction="column" align="start" spacing="sm">
        <VSpace align="center" spacing="sm">
          <VTag size="sm">默认尺寸</VTag>
          <VTag size="md">中等尺寸</VTag>
          <VTag size="lg">大尺寸</VTag>
        </VSpace>
        <VSpace align="center" spacing="sm">
          <VTag size="sm" color="primary">
            <template #leftIcon><IconSettings /></template>
            默认尺寸
          </VTag>
          <VTag size="md" color="primary">
            <template #leftIcon><IconSettings /></template>
            中等尺寸
          </VTag>
          <VTag size="lg" color="primary">
            <template #leftIcon><IconSettings /></template>
            大尺寸
          </VTag>
        </VSpace>
      </VSpace>
    `,
  }),
};

export const LongText: Story = {
  render: () => ({
    components: { VSpace, VTag },
    template: `
      <VSpace direction="column" align="start" spacing="sm">
        <VTag max-width="8rem">一个非常非常长的文章标签名称会撑破布局</VTag>
        <VTag max-width="16rem">一个非常非常长的文章标签名称会撑破布局</VTag>
        <VTag max-width="8rem" color="primary">一个非常非常长的文章标签名称会撑破布局</VTag>
      </VSpace>
    `,
  }),
};

export const States: Story = {
  render: () => ({
    components: { VSpace, VTag },
    template: `
      <VSpace direction="column" align="start" spacing="sm">
        <VSpace align="center" spacing="sm">
          <VTag clickable>可点击</VTag>
          <VTag closable>可关闭</VTag>
          <VTag closable color="primary">可关闭</VTag>
          <VTag disabled>不可用</VTag>
          <VTag rounded color="neutral" variant="solid">圆角</VTag>
        </VSpace>
        <VSpace align="center" spacing="sm">
          <VTag checkable>未选中</VTag>
          <VTag checkable default-checked>已选中</VTag>
          <VTag checkable default-checked color="success" variant="soft">已选中</VTag>
        </VSpace>
      </VSpace>
    `,
  }),
};

export const CustomColor: Story = {
  render: () => ({
    components: { VSpace, VTag },
    template: `
      <VSpace spacing="sm">
        <VTag custom-color="#FDE68A">浅色背景</VTag>
        <VTag custom-color="#312E81">深色背景</VTag>
        <VTag custom-color="#4CCBA0" rounded>品牌色</VTag>
      </VSpace>
    `,
  }),
};

export const RoundedWithIcon: Story = {
  args: {
    label: "系统设置",
    color: "primary",
    rounded: true,
    withIcon: true,
  },
};
