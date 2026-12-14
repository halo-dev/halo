import type { Meta, StoryObj } from "@storybook/vue3-vite";
import { IconSettings } from "@/icons/icons";
import { VAlert } from ".";
import { VButton } from "../button";
import { VSpace } from "../space";

const meta: Meta<typeof VAlert> = {
  title: "Components/Alert",
  component: VAlert,
  tags: ["autodocs"],
  parameters: {
    controls: { exclude: ["type"] },
  },
  render: (args) => ({
    components: { VAlert, VButton, VSpace },
    setup() {
      return { args };
    },
    template: `
      <div class="max-w-2xl">
        <VAlert
          :color="args.color"
          :title="args.title"
          :description="args.description"
          :variant="args.variant"
          :closable="args.closable"
        >
          <template v-if="args.showActions" #actions>
            <VSpace spacing="sm">
              <VButton size="sm" color="primary">查看详情</VButton>
              <VButton size="sm">稍后处理</VButton>
            </VSpace>
          </template>
        </VAlert>
      </div>
    `,
  }),
  argTypes: {
    color: {
      control: { type: "select" },
      options: ["primary", "neutral", "success", "info", "warning", "danger"],
    },
    variant: {
      control: { type: "select" },
      options: ["soft", "outline"],
    },
    closable: {
      control: { type: "boolean" },
    },
    showActions: {
      control: { type: "boolean" },
    },
  },
  args: {
    color: "info",
    variant: "soft",
    title: "内容已保存为草稿",
    description: "发布前仍可继续编辑，草稿会保留最近一次保存的内容。",
    closable: true,
    showActions: false,
  },
};

export default meta;
type Story = StoryObj<typeof VAlert>;

export const Default: Story = {};

export const Success: Story = {
  args: {
    color: "success",
    title: "站点配置已更新",
    description: "新的 SEO 和缓存设置已经生效。",
  },
};

export const Primary: Story = {
  args: {
    color: "primary",
    title: "新版本已可用",
    description: "升级后可以使用新的主题调色和组件尺寸。",
  },
};

export const Neutral: Story = {
  args: {
    color: "neutral",
    title: "草稿已保存",
    description: "发布前可以继续编辑，草稿会保留最近一次保存的内容。",
  },
};

export const Warning: Story = {
  args: {
    color: "warning",
    title: "插件需要重新加载",
    description: "检测到插件配置发生变化，重新加载后才能应用到前台页面。",
    showActions: true,
  },
};

export const Error: Story = {
  args: {
    color: "danger",
    title: "同步失败",
    description: "远程内容源暂时不可用，请检查网络连接后重试。",
    showActions: true,
  },
};

export const Outline: Story = {
  args: {
    variant: "outline",
    color: "info",
    title: "等待审核",
    description: "审核通过后，内容会在计划时间自动发布。",
  },
};

export const AllVariants: Story = {
  render: () => ({
    components: { VAlert },
    setup() {
      const colors = [
        { color: "neutral", label: "草稿已保存" },
        { color: "primary", label: "新版本已可用" },
        { color: "success", label: "站点配置已更新" },
        { color: "info", label: "内容已保存为草稿" },
        { color: "warning", label: "插件需要重新加载" },
        { color: "danger", label: "同步失败" },
      ] as const;
      const variants = [
        { value: "soft", label: "柔光块面（默认）" },
        { value: "outline", label: "细线纸面" },
      ] as const;
      return { colors, variants };
    },
    template: `
      <div class="flex max-w-2xl flex-col gap-6">
        <section
          v-for="variant in variants"
          :key="variant.value"
          class="flex flex-col gap-3"
        >
          <div class="text-xs font-medium text-foreground-muted">
            {{ variant.label }}
          </div>
          <VAlert
            v-for="item in colors"
            :key="item.color"
            :color="item.color"
            :variant="variant.value"
            :title="item.label"
            description="发布前仍可继续编辑，草稿会保留最近一次保存的内容。"
            :closable="false"
          />
        </section>
      </div>
    `,
  }),
};

export const WithCustomIcon: Story = {
  render: () => ({
    components: { IconSettings, VAlert },
    template: `
      <div class="max-w-2xl">
        <VAlert
          color="success"
          title="主题设置已保存"
          description="新的页头布局会在刷新页面后生效。"
          :closable="false"
        >
          <template #icon>
            <IconSettings />
          </template>
        </VAlert>
      </div>
    `,
  }),
};

export const DarkMode: Story = {
  parameters: {
    controls: { disable: true },
  },
  render: () => ({
    components: { VAlert },
    template: `
      <div
        data-theme="dark"
        class="bg-background flex max-w-2xl flex-col gap-3 rounded-lg p-6"
      >
        <VAlert
          color="info"
          title="内容已保存为草稿"
          description="发布前仍可继续编辑，草稿会保留最近一次保存的内容。"
        />
        <VAlert
          color="warning"
          variant="outline"
          title="插件需要重新加载"
          description="检测到插件配置发生变化，重新加载后才能应用到前台页面。"
          :closable="false"
        />
        <VAlert
          color="danger"
          variant="outline"
          title="同步失败"
          description="远程内容源暂时不可用，请检查网络连接后重试。"
          :closable="false"
        />
      </div>
    `,
  }),
};

export const LegacyType: Story = {
  render: () => ({
    components: { VAlert },
    template: `
      <div class="max-w-2xl">
        <VAlert
          type="error"
          title="旧版 type 仍然可用"
          description="type 已废弃，将在 2.31 移除；新代码请使用 color。"
          :closable="false"
        />
      </div>
    `,
  }),
};
