import type { Meta, StoryObj } from "@storybook/vue3-vite";
import { markRaw, shallowRef } from "vue";
import { VTabItem, VTabs } from ".";
import { IconComputer, IconPhone, IconTablet } from "../../icons/icons";
import { VAlert } from "../alert";

const meta: Meta<typeof VTabs> = {
  title: "Components/Tabs",
  component: VTabs,
  tags: ["autodocs"],
  render: (args) => ({
    components: { VAlert, VTabItem, VTabs },
    setup() {
      const activeId = shallowRef("general");
      return { activeId, args };
    },
    template: `
      <div class="max-w-3xl">
        <VTabs
          v-model:activeId="activeId"
          :centered="args.centered"
          :variant="args.variant"
          :size="args.size"
          :stretch="args.stretch"
          :direction="args.direction"
          :item-align="args.itemAlign"
        >
          <VTabItem id="general" label="基础设置">
            <VAlert
              title="站点名称与地址"
              description="用于控制台、前台页面和系统邮件中的站点展示信息。"
              color="info"
              :closable="false"
            />
          </VTabItem>
          <VTabItem id="seo" label="SEO">
            <VAlert
              title="搜索引擎信息"
              description="设置站点描述、关键词和默认 Open Graph 信息。"
              color="success"
              :closable="false"
            />
          </VTabItem>
          <VTabItem id="comment" label="评论">
            <VAlert
              title="评论策略"
              description="配置审核、通知和匿名评论等行为。"
              color="warning"
              :closable="false"
            />
          </VTabItem>
        </VTabs>
      </div>
    `,
  }),
  argTypes: {
    direction: {
      control: { type: "select" },
      options: ["row", "column"],
    },
    variant: {
      control: { type: "select" },
      options: ["default", "pills", "outline"],
    },
    type: {
      table: { disable: true },
    },
    size: {
      control: { type: "select" },
      options: ["xs", "sm", "md", "lg", "xl"],
    },
    itemAlign: {
      control: { type: "select" },
      options: ["start", "center", "end"],
    },
    centered: {
      control: "boolean",
    },
    stretch: {
      control: "boolean",
    },
  },
  args: {
    centered: false,
    direction: "row",
    itemAlign: undefined,
    stretch: false,
    variant: "default",
    size: "md",
  },
};

export default meta;
type Story = StoryObj<typeof VTabs>;

export const Default: Story = {};

export const Pills: Story = {
  args: {
    variant: "pills",
  },
};

export const Outline: Story = {
  args: {
    variant: "outline",
  },
};

export const Centered: Story = {
  args: {
    centered: true,
  },
};

export const Stretch: Story = {
  args: {
    stretch: true,
  },
};

export const Vertical: Story = {
  args: {
    direction: "column",
    variant: "pills",
  },
  decorators: [
    () => ({
      template: '<div class="w-64"><story /></div>',
    }),
  ],
};

export const VerticalCentered: Story = {
  args: {
    direction: "column",
    variant: "pills",
    itemAlign: "center",
  },
  decorators: [
    () => ({
      template: '<div class="w-64"><story /></div>',
    }),
  ],
};

export const WithIcons: Story = {
  render: () => ({
    components: { VAlert, VTabItem, VTabs },
    setup() {
      const activeId = shallowRef("desktop");
      const icons = {
        desktop: markRaw(IconComputer),
        tablet: markRaw(IconTablet),
        phone: markRaw(IconPhone),
      };

      return { activeId, icons };
    },
    template: `
      <div class="max-w-3xl">
        <VTabs v-model:activeId="activeId" variant="outline">
          <VTabItem id="desktop" label="桌面端" :icon="icons.desktop">
            <VAlert title="桌面端预览" :closable="false" />
          </VTabItem>
          <VTabItem id="tablet" label="平板" :icon="icons.tablet">
            <VAlert title="平板预览" :closable="false" />
          </VTabItem>
          <VTabItem id="phone" label="手机" :icon="icons.phone">
            <VAlert title="手机预览" :closable="false" />
          </VTabItem>
        </VTabs>
      </div>
    `,
  }),
};

export const DisabledAndPersistent: Story = {
  render: () => ({
    components: { VAlert, VTabItem, VTabs },
    setup() {
      const activeId = shallowRef("general");

      return { activeId };
    },
    template: `
      <div class="max-w-3xl">
        <VTabs v-model:activeId="activeId">
          <VTabItem id="general" label="基础设置" badge="新" persistent>
            <VAlert title="切换 tab 后本面板保持挂载" :closable="false" />
          </VTabItem>
          <VTabItem id="advanced" label="高级设置" disabled>
            <VAlert title="不可访问" color="warning" :closable="false" />
          </VTabItem>
          <VTabItem id="seo" label="SEO">
            <VAlert title="SEO 设置" color="success" :closable="false" />
          </VTabItem>
        </VTabs>
      </div>
    `,
  }),
};
