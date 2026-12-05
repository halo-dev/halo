import type { Meta, StoryObj } from "@storybook/vue3-vite";
import { shallowRef } from "vue";
import { IconArrowLeft, IconArrowRight } from "@/icons/icons";
import { VModal } from ".";
import { VButton } from "../button";
import { VSpace } from "../space";

const meta: Meta<typeof VModal> = {
  title: "Components/Modal",
  component: VModal,
  tags: ["autodocs"],
  render: (args) => ({
    components: { IconArrowLeft, IconArrowRight, VButton, VModal, VSpace },
    setup() {
      const visible = shallowRef(false);
      return { args, visible };
    },
    template: `
      <VButton color="primary" @click="visible = true">打开预览</VButton>
      <VModal
        v-model:visible="visible"
        :title="args.title"
        :width="args.width"
        :height="args.height"
        :fullscreen="args.fullscreen"
        :centered="args.centered"
        :layer-closable="args.layerClosable"
        :close-on-esc="args.closeOnEsc"
        :show-close="args.showClose"
      >
        <template #actions>
          <button class="inline-flex h-7 w-7 items-center justify-center rounded-full text-foreground-secondary hover:bg-surface-muted">
            <IconArrowLeft />
          </button>
          <button class="inline-flex h-7 w-7 items-center justify-center rounded-full text-foreground-secondary hover:bg-surface-muted">
            <IconArrowRight />
          </button>
        </template>

        <article class="space-y-4">
          <div>
            <div class="text-xs font-medium uppercase text-foreground-subtle">文章预览</div>
            <h3 class="mt-2 text-lg font-semibold text-foreground">Halo 主题开发工作流</h3>
            <p class="mt-2 text-sm leading-6 text-foreground-secondary">
              这是一段用于预览弹窗排版的正文内容，展示标题、正文和操作区在中等宽度下的布局。
            </p>
          </div>
          <div class="rounded-sm bg-surface-subtle p-4 text-sm text-foreground-secondary">
            当前预览不会改变文章状态，关闭弹窗后可以继续编辑草稿。
          </div>
        </article>

        <template #footer>
          <VSpace spacing="sm">
            <VButton color="primary" @click="visible = false">确认发布</VButton>
            <VButton @click="visible = false">关闭</VButton>
          </VSpace>
        </template>
      </VModal>
    `,
  }),
  argTypes: {
    centered: {
      control: { type: "boolean" },
    },
    fullscreen: {
      control: { type: "boolean" },
    },
    layerClosable: {
      control: { type: "boolean" },
    },
    closeOnEsc: {
      control: { type: "boolean" },
    },
    showClose: {
      control: { type: "boolean" },
    },
  },
  args: {
    title: "预览文章",
    width: 640,
    centered: true,
    fullscreen: false,
    layerClosable: true,
    closeOnEsc: true,
    showClose: true,
  },
};

export default meta;
type Story = StoryObj<typeof VModal>;

export const Default: Story = {};

export const Fullscreen: Story = {
  args: {
    title: "全屏编辑",
    fullscreen: true,
    centered: false,
  },
};

export const ConfirmBeforeClose: Story = {
  args: {
    title: "关闭前确认",
    layerClosable: true,
  },
  render: (args) => ({
    components: { VButton, VModal, VSpace },
    setup() {
      const visible = shallowRef(false);
      const beforeClose = () => window.confirm("确定关闭弹窗吗？");

      return { args, beforeClose, visible };
    },
    template: `
      <VButton color="primary" @click="visible = true">打开弹窗</VButton>
      <VModal
        v-model:visible="visible"
        v-bind="args"
        :before-close="beforeClose"
      >
        <p class="text-sm text-foreground-secondary">
          点击关闭按钮、遮罩或按 Esc 时都会先执行 beforeClose。
        </p>
        <template #footer>
          <VSpace spacing="sm">
            <VButton color="primary" @click="visible = false">保存并关闭</VButton>
          </VSpace>
        </template>
      </VModal>
    `,
  }),
};
