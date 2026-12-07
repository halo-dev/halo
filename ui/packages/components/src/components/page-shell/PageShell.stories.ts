import type { Meta, StoryObj } from "@storybook/vue3-vite";
import { IconAddCircle, IconBookRead } from "@/icons/icons";
import { VPageShell } from ".";
import { VButton } from "../button";
import { VPageHeader } from "../header";

const meta: Meta<typeof VPageShell> = {
  title: "Components/Page Shell",
  component: VPageShell,
  tags: ["autodocs"],
  render: (args) => ({
    components: {
      IconAddCircle,
      IconBookRead,
      VButton,
      VPageShell,
      VPageHeader,
    },
    setup() {
      return { args };
    },
    template: `
      <div class="h-[36rem] overflow-hidden rounded-base border border-border bg-background">
        <VPageShell :bleed="args.bleed" :fill="args.fill">
          <template #header>
            <VPageHeader
              :subtitle="args.fill ? '全高页面' : '标准页面'"
              title="文章管理"
            >
              <template #icon>
                <IconBookRead />
              </template>
              <template #actions>
                <VButton size="sm" color="primary">
                  <template #icon>
                    <IconAddCircle />
                  </template>
                  新建文章
                </VButton>
              </template>
            </VPageHeader>
          </template>
          <div
            class="h-full rounded-base border border-border bg-surface p-4"
          >
            页面内容
          </div>
        </VPageShell>
      </div>
    `,
  }),
  args: {
    fill: false,
    bleed: false,
  },
};

export default meta;
type Story = StoryObj<typeof VPageShell>;

export const Default: Story = {};

export const Fill: Story = {
  args: {
    fill: true,
  },
};
