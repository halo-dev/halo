import type { Meta, StoryObj } from "@storybook/vue3-vite";
import { VCard } from ".";
import { VButton } from "../button";
import { VSpace } from "../space";
import { VStatusDot } from "../status";
import { VTag } from "../tag";

const meta: Meta<typeof VCard> = {
  title: "Components/Card",
  component: VCard,
  tags: ["autodocs"],
  render: (args) => ({
    components: { VButton, VCard, VSpace, VStatusDot, VTag },
    setup() {
      return { args };
    },
    template: `
      <div class="max-w-xl">
        <VCard :title="args.title">
          <template #actions>
            <VButton size="xs">查看日志</VButton>
          </template>

          <div class="space-y-4">
            <div class="flex items-center justify-between gap-4">
              <div>
                <div class="text-sm font-medium text-foreground">www.halo.run</div>
                <div class="mt-1 text-xs text-foreground-muted">主站点 · 最近发布于 12 分钟前</div>
              </div>
              <VStatusDot color="success" text="运行中" />
            </div>

            <div class="grid grid-cols-3 gap-3">
              <div class="rounded-sm bg-surface-subtle p-3">
                <div class="text-xs text-foreground-muted">文章</div>
                <div class="mt-1 text-lg font-semibold text-foreground">248</div>
              </div>
              <div class="rounded-sm bg-surface-subtle p-3">
                <div class="text-xs text-foreground-muted">评论</div>
                <div class="mt-1 text-lg font-semibold text-foreground">1,482</div>
              </div>
              <div class="rounded-sm bg-surface-subtle p-3">
                <div class="text-xs text-foreground-muted">附件</div>
                <div class="mt-1 text-lg font-semibold text-foreground">6.8 GB</div>
              </div>
            </div>
          </div>

          <template #footer>
            <VSpace spacing="sm">
              <VTag color="primary">生产环境</VTag>
              <VTag>Halo 2.24</VTag>
            </VSpace>
          </template>
        </VCard>
      </div>
    `,
  }),
  args: {
    title: "站点概览",
  },
  argTypes: {
    variant: {
      control: { type: "select" },
      options: ["outline", "soft"],
    },
    shadow: {
      control: { type: "select" },
      options: ["always", "hover", "never"],
    },
  },
};

export default meta;
type Story = StoryObj<typeof VCard>;

export const Default: Story = {};

export const PlainContent: Story = {
  render: () => ({
    components: { VCard },
    template: `
      <div class="max-w-md">
        <VCard>
          <div class="space-y-2">
            <div class="text-sm font-medium text-foreground">自动保存已开启</div>
            <p class="text-sm leading-6 text-foreground-secondary">
              编辑器会在内容变化后自动保存草稿，避免刷新页面时丢失未发布内容。
            </p>
          </div>
        </VCard>
      </div>
    `,
  }),
};

export const Variants: Story = {
  render: () => ({
    components: { VCard },
    template: `
      <div class="rounded-base bg-background p-6">
        <div class="grid max-w-5xl gap-4 lg:grid-cols-2">
          <div class="space-y-2">
            <div class="text-xs font-medium text-foreground-muted">outline（默认）</div>
            <VCard title="站点概览">
              <div class="space-y-3">
                <div class="text-sm text-foreground-secondary">
                  页面主容器：白色表面 + 1px ring + shadow-xs。
                </div>
                <div class="rounded-sm bg-surface-muted p-3 text-xs text-foreground-muted">
                  内容分区
                </div>
              </div>
            </VCard>
          </div>
          <div class="space-y-2">
            <div class="text-xs font-medium text-foreground-muted">soft</div>
            <VCard variant="soft" title="站点概览">
              <div class="space-y-3">
                <div class="text-sm text-foreground-secondary">
                  次级表面：无 ring、无默认阴影，适合嵌套在白色卡片中。
                </div>
                <div class="rounded-sm bg-surface-muted p-3 text-xs text-foreground-muted">
                  内容分区
                </div>
              </div>
            </VCard>
          </div>
        </div>
      </div>
    `,
  }),
};

export const SoftNested: Story = {
  render: () => ({
    components: { VCard, VTag },
    template: `
      <div class="max-w-2xl">
        <VCard title="外层卡片">
          <div class="space-y-3">
            <p class="text-sm leading-6 text-foreground-secondary">
              soft 卡片适合作为白色表面中的次级区域。
            </p>
            <VCard variant="soft">
              <div class="flex items-center justify-between gap-4">
                <div>
                  <div class="text-sm font-medium text-foreground">嵌套 soft 表面</div>
                  <div class="mt-1 text-xs text-foreground-muted">
                    无外边框，背景比外层略深。
                  </div>
                </div>
                <VTag color="primary">推荐</VTag>
              </div>
            </VCard>
            <VCard variant="soft" hoverable>
              <div class="text-sm font-medium text-foreground">悬停会改变底色</div>
              <div class="mt-1 text-xs text-foreground-muted">
                用于可点击的快捷入口或指标卡片。
              </div>
            </VCard>
          </div>
        </VCard>
      </div>
    `,
  }),
};

export const SoftHoverable: Story = {
  render: () => ({
    components: { VCard },
    template: `
      <div class="max-w-sm">
        <VCard variant="soft" hoverable>
          <div class="text-sm font-medium text-foreground">悬停查看底色变化</div>
          <div class="mt-1 text-xs text-foreground-muted">
            soft 变体使用背景变化而不是默认阴影来表达可交互状态。
          </div>
        </VCard>
      </div>
    `,
  }),
};

export const SoftToolbar: Story = {
  render: () => ({
    components: { VButton, VCard },
    template: `
      <div class="max-w-2xl">
        <VCard variant="soft" flush>
          <template #toolbar>
            <div class="flex items-center justify-between gap-3">
              <span class="text-sm font-medium text-foreground">soft 工具栏</span>
              <VButton size="xs">批量处理</VButton>
            </div>
          </template>
          <ul class="divide-y divide-border">
            <li
              v-for="item in ['第一行内容', '第二行内容', '第三行内容']"
              :key="item"
              class="px-4 py-3 text-sm text-foreground-secondary"
            >
              {{ item }}
            </li>
          </ul>
        </VCard>
      </div>
    `,
  }),
};

export const CustomTitle: Story = {
  render: () => ({
    components: { VButton, VCard, VStatusDot },
    template: `
      <div class="max-w-xl">
        <VCard>
          <template #title>
            <span class="flex items-center gap-2">
              <VStatusDot color="success" />
              www.halo.run
            </span>
          </template>
          <template #actions>
            <VButton size="xs">查看日志</VButton>
          </template>
          <p class="text-sm leading-6 text-foreground-secondary">
            使用 title 插槽只替换标题内容，右上角的 actions 仍然由组件负责布局。
          </p>
        </VCard>
      </div>
    `,
  }),
};

export const Toolbar: Story = {
  render: () => ({
    components: { VButton, VCard },
    template: `
      <div class="max-w-2xl">
        <VCard flush>
          <template #toolbar>
            <div class="flex flex-wrap items-center justify-between gap-3">
              <span class="text-sm font-medium text-foreground">评论管理</span>
              <VButton size="xs">批量通过</VButton>
            </div>
          </template>
          <ul class="divide-y divide-border">
            <li
              v-for="item in ['这是一条评论', '这是另一条评论', '最后一条评论']"
              :key="item"
              class="px-4 py-3 text-sm text-foreground-secondary"
            >
              {{ item }}
            </li>
          </ul>
        </VCard>
      </div>
    `,
  }),
};

export const Flush: Story = {
  render: () => ({
    components: { VCard },
    template: `
      <div class="max-w-xl">
        <VCard flush>
          <div class="divide-y divide-border">
            <div class="px-4 py-3 text-sm text-foreground">无内边距的列表行</div>
            <div class="px-4 py-3 text-sm text-foreground">由调用方自行控制间距</div>
          </div>
        </VCard>
      </div>
    `,
  }),
};

export const FullHeightScrollable: Story = {
  render: () => ({
    components: { VCard },
    template: `
      <div class="h-48 max-w-xl">
        <VCard title="可滚动内容" full-height scrollable>
          <div v-for="index in 20" :key="index" class="py-1 text-sm text-foreground-secondary">
            第 {{ index }} 行内容
          </div>
        </VCard>
      </div>
    `,
  }),
};

export const Hoverable: Story = {
  render: () => ({
    components: { VCard },
    template: `
      <div class="max-w-sm">
        <VCard hoverable>
          <div class="text-sm font-medium text-foreground">悬停查看阴影变化</div>
          <div class="mt-1 text-xs text-foreground-muted">用于可点击或需要强调的卡片</div>
        </VCard>
      </div>
    `,
  }),
};

export const Shadow: Story = {
  render: () => ({
    components: { VCard },
    template: `
      <div class="grid max-w-3xl gap-4 md:grid-cols-3">
        <VCard v-for="shadow in ['always', 'hover', 'never']" :key="shadow" :shadow="shadow">
          <div class="text-sm font-medium text-foreground">shadow={{ shadow }}</div>
        </VCard>
      </div>
    `,
  }),
};

export const MetricGrid: Story = {
  render: () => ({
    components: { VCard, VStatusDot },
    setup() {
      const metrics = [
        {
          label: "今日访问",
          value: "18,240",
          delta: "+12.4%",
          color: "success",
        },
        {
          label: "待审核评论",
          value: "36",
          delta: "需要处理",
          color: "warning",
        },
        {
          label: "同步失败",
          value: "2",
          delta: "最近 1 小时",
          color: "danger",
        },
      ];

      return { metrics };
    },
    template: `
      <div class="grid max-w-4xl gap-4 md:grid-cols-3">
        <VCard v-for="metric in metrics" :key="metric.label">
          <div class="flex items-start justify-between gap-4">
            <div>
              <div class="text-xs text-foreground-muted">{{ metric.label }}</div>
              <div class="mt-2 text-2xl font-semibold text-foreground">{{ metric.value }}</div>
            </div>
            <VStatusDot :color="metric.color" />
          </div>
          <div class="mt-3 text-xs text-foreground-muted">{{ metric.delta }}</div>
        </VCard>
      </div>
    `,
  }),
};
