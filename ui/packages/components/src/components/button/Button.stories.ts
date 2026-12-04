import type { Meta, StoryObj } from "@storybook/vue3-vite";
import { IconAddCircle, IconRefreshLine } from "@/icons/icons";
import { VButton } from ".";
import { VSpace } from "../space";

const meta: Meta<typeof VButton> = {
  title: "Components/Button",
  component: VButton,
  tags: ["autodocs"],
  parameters: {
    controls: {
      exclude: ["type", "circle", "ghost", "label", "as", "route"],
    },
  },
  render: (args) => ({
    components: { IconAddCircle, VButton },
    setup() {
      return { args };
    },
    template: `
      <VButton
        :color="args.color"
        :variant="args.variant"
        :size="args.size"
        :shape="args.shape"
        :block="args.block"
        :circle="args.circle"
        :disabled="args.disabled"
        :loading="args.loading"
      >
        <template v-if="args.withIcon" #icon>
          <IconAddCircle />
        </template>
        {{ args.text }}
      </VButton>
    `,
  }),
  argTypes: {
    color: {
      control: { type: "select" },
      options: ["primary", "neutral", "success", "warning", "info", "danger"],
    },
    variant: {
      control: { type: "select" },
      options: ["solid", "outline", "soft", "ghost"],
    },
    size: {
      control: { type: "select" },
      options: ["xs", "sm", "md", "lg", "xl"],
    },
    shape: {
      control: { type: "select" },
      options: ["default", "circle", "round"],
    },
    text: {
      control: { type: "text" },
    },
    withIcon: {
      control: { type: "boolean" },
    },
  },
  args: {
    text: "发布文章",
    color: "primary",
    variant: "solid",
    size: "md",
    shape: "default",
    block: false,
    circle: false,
    disabled: false,
    loading: false,
    withIcon: false,
  },
};

export default meta;
type Story = StoryObj<typeof VButton>;

export const Default: Story = {};

export const LegacyType: Story = {
  parameters: {
    controls: { disable: true },
  },
  render: () => ({
    components: { VButton, VSpace },
    template: `
      <VSpace align="center" spacing="sm">
        <VButton color="primary">旧版 type</VButton>
        <VButton color="neutral" variant="solid">旧版 type</VButton>
      </VSpace>
    `,
  }),
};

export const Variants: Story = {
  render: () => ({
    components: { VButton, VSpace },
    template: `
      <VSpace direction="column" align="start" spacing="md">
        <VSpace spacing="sm">
          <VButton>取消</VButton>
          <VButton color="primary">保存设置</VButton>
          <VButton color="neutral" variant="solid">预览站点</VButton>
          <VButton color="danger">删除</VButton>
        </VSpace>
        <VSpace spacing="sm">
          <VButton variant="outline">取消</VButton>
          <VButton variant="outline" color="primary">保存设置</VButton>
          <VButton variant="outline" color="neutral">预览站点</VButton>
          <VButton variant="outline" color="danger">删除</VButton>
        </VSpace>
        <VSpace spacing="sm">
          <VButton variant="soft">取消</VButton>
          <VButton variant="soft" color="primary">保存设置</VButton>
          <VButton variant="soft" color="neutral">预览站点</VButton>
          <VButton variant="soft" color="danger">删除</VButton>
        </VSpace>
        <VSpace spacing="sm">
          <VButton variant="ghost">取消</VButton>
          <VButton variant="ghost" color="primary">保存设置</VButton>
          <VButton variant="ghost" color="neutral">预览站点</VButton>
          <VButton variant="ghost" color="danger">删除</VButton>
        </VSpace>
      </VSpace>
    `,
  }),
};

export const Colors: Story = {
  render: () => ({
    components: { VButton, VSpace },
    template: `
      <VSpace direction="column" align="start" spacing="md">
        <VSpace spacing="sm">
          <VButton color="primary">主色</VButton>
          <VButton color="neutral">中性</VButton>
          <VButton color="success">成功</VButton>
          <VButton color="warning">警告</VButton>
          <VButton color="info">信息</VButton>
          <VButton color="danger">危险</VButton>
        </VSpace>
        <VSpace spacing="sm">
          <VButton variant="outline" color="primary">主色</VButton>
          <VButton variant="outline" color="neutral">中性</VButton>
          <VButton variant="outline" color="success">成功</VButton>
          <VButton variant="outline" color="warning">警告</VButton>
          <VButton variant="outline" color="info">信息</VButton>
          <VButton variant="outline" color="danger">危险</VButton>
        </VSpace>
      </VSpace>
    `,
  }),
};

export const Shapes: Story = {
  render: () => ({
    components: { IconAddCircle, VButton, VSpace },
    template: `
      <VSpace align="center" spacing="sm">
        <VButton color="primary">默认</VButton>
        <VButton shape="round" color="primary">胶囊</VButton>
        <VButton :label="'新建'" shape="circle" color="primary">
          <template #icon><IconAddCircle /></template>
        </VButton>
      </VSpace>
    `,
  }),
};

export const AsLink: Story = {
  render: () => ({
    components: { IconAddCircle, VButton, VSpace },
    template: `
      <VSpace align="center" spacing="sm">
        <VButton as="a" href="https://halo.run" target="_blank">
          在新窗口打开
        </VButton>
        <VButton as="a" href="https://halo.run" target="_blank" variant="ghost">
          <template #icon><IconAddCircle /></template>
          在新窗口打开
        </VButton>
        <VButton as="a" href="https://halo.run" target="_blank" disabled>
          禁用状态
        </VButton>
      </VSpace>
    `,
  }),
};

export const Sizes: Story = {
  render: () => ({
    components: { IconAddCircle, VButton, VSpace },
    template: `
      <VSpace direction="column" align="start" spacing="md">
        <VSpace align="center" spacing="sm">
          <VButton size="lg" color="primary">新建页面</VButton>
          <VButton size="md" color="primary">新建页面</VButton>
          <VButton size="sm" color="primary">新建页面</VButton>
          <VButton size="xs" color="primary">新建页面</VButton>
          <VButton size="xl" color="primary">新建页面</VButton>
        </VSpace>
        <VSpace align="center" spacing="sm">
          <VButton size="lg" color="primary">
            <template #icon><IconAddCircle /></template>
            新建页面
          </VButton>
          <VButton size="md" color="primary">
            <template #icon><IconAddCircle /></template>
            新建页面
          </VButton>
          <VButton size="sm" color="primary">
            <template #icon><IconAddCircle /></template>
            新建页面
          </VButton>
          <VButton size="xs" color="primary">
            <template #icon><IconAddCircle /></template>
            新建页面
          </VButton>
          <VButton size="xl" color="primary">
            <template #icon><IconAddCircle /></template>
            新建页面
          </VButton>
        </VSpace>
      </VSpace>
    `,
  }),
};

export const IconOnly: Story = {
  render: () => ({
    components: { IconAddCircle, IconRefreshLine, VButton, VSpace },
    template: `
      <VSpace direction="column" align="start" spacing="md">
        <VSpace align="center" spacing="sm">
          <VButton label="新建" size="lg" color="primary">
            <template #icon><IconAddCircle /></template>
          </VButton>
          <VButton label="新建" size="md" color="primary">
            <template #icon><IconAddCircle /></template>
          </VButton>
          <VButton label="新建" size="sm" color="primary">
            <template #icon><IconAddCircle /></template>
          </VButton>
          <VButton label="新建" size="xs" color="primary">
            <template #icon><IconAddCircle /></template>
          </VButton>
          <VButton label="新建" size="xl" color="primary">
            <template #icon><IconAddCircle /></template>
          </VButton>
        </VSpace>
        <VSpace align="center" spacing="sm">
          <VButton label="新建" shape="circle" size="lg" color="primary">
            <template #icon><IconAddCircle /></template>
          </VButton>
          <VButton label="新建" shape="circle" size="md" color="primary">
            <template #icon><IconAddCircle /></template>
          </VButton>
          <VButton label="新建" shape="circle" size="sm" color="primary">
            <template #icon><IconAddCircle /></template>
          </VButton>
          <VButton label="新建" shape="circle" size="xs" color="primary">
            <template #icon><IconAddCircle /></template>
          </VButton>
          <VButton label="新建" shape="circle" size="xl" color="primary">
            <template #icon><IconAddCircle /></template>
          </VButton>
        </VSpace>
        <VSpace align="center" spacing="sm">
          <VButton label="刷新" variant="ghost" size="md">
            <template #icon><IconRefreshLine /></template>
          </VButton>
          <VButton label="刷新" variant="ghost" size="sm">
            <template #icon><IconRefreshLine /></template>
          </VButton>
          <VButton label="刷新" variant="ghost" shape="circle" size="sm" color="danger">
            <template #icon><IconRefreshLine /></template>
          </VButton>
        </VSpace>
      </VSpace>
    `,
  }),
};

export const WithIconAndLoading: Story = {
  render: () => ({
    components: { IconAddCircle, IconRefreshLine, VButton, VSpace },
    template: `
      <VSpace spacing="sm">
        <VButton color="primary">
          <template #icon>
            <IconAddCircle />
          </template>
          新建文章
        </VButton>
        <VButton loading color="neutral" variant="solid">
          同步中
        </VButton>
        <VButton variant="ghost" color="primary">
          <template #icon>
            <IconRefreshLine />
          </template>
          刷新缓存
        </VButton>
      </VSpace>
    `,
  }),
};
