import type { Meta, StoryObj } from "@storybook/vue3-vite";
import { markRaw, ref } from "vue";
import { VSegmentedControl } from ".";
import { IconComputer, IconPhone, IconTablet } from "../../icons/icons";
import type { SegmentedControlOption } from "./types";

const statusOptions: SegmentedControlOption<string>[] = [
  { value: "", label: "全部" },
  { value: "published", label: "已发布" },
  { value: "draft", label: "草稿" },
  { value: "scheduled", label: "计划发布" },
];

const deviceOptions: SegmentedControlOption<string>[] = [
  { value: "desktop", icon: markRaw(IconComputer), ariaLabel: "桌面端" },
  { value: "tablet", icon: markRaw(IconTablet), ariaLabel: "平板" },
  { value: "phone", icon: markRaw(IconPhone), ariaLabel: "手机" },
];

const meta: Meta<typeof VSegmentedControl> = {
  title: "Components/SegmentedControl",
  component: VSegmentedControl,
  tags: ["autodocs"],
  render: (args) => ({
    components: { VSegmentedControl },
    setup() {
      const value = ref(args.modelValue);

      return { args, statusOptions, value };
    },
    template: `
      <VSegmentedControl
        v-model="value"
        aria-label="内容状态"
        :block="args.block"
        :disabled="args.disabled"
        :options="statusOptions"
        :orientation="args.orientation"
        :size="args.size"
      />
    `,
  }),
  argTypes: {
    size: {
      control: { type: "select" },
      options: ["md", "sm"],
    },
    orientation: {
      control: { type: "select" },
      options: ["horizontal", "vertical"],
    },
    block: {
      control: { type: "boolean" },
    },
    disabled: {
      control: { type: "boolean" },
    },
  },
  args: {
    modelValue: "",
    options: statusOptions,
    orientation: "horizontal",
    size: "md",
    block: false,
    disabled: false,
  },
};

export default meta;
type Story = StoryObj<typeof VSegmentedControl>;

export const Default: Story = {};

export const Small: Story = {
  args: {
    size: "sm",
  },
};

export const Block: Story = {
  args: {
    block: true,
  },
  decorators: [
    () => ({
      template: '<div class="w-96"><story /></div>',
    }),
  ],
};

export const Vertical: Story = {
  args: {
    orientation: "vertical",
    block: true,
  },
  decorators: [
    () => ({
      template: '<div class="w-48"><story /></div>',
    }),
  ],
};

export const WithIcons: Story = {
  render: () => ({
    components: { VSegmentedControl },
    setup() {
      const value = ref("desktop");
      return { deviceOptions, value };
    },
    template: `
      <VSegmentedControl
        v-model="value"
        aria-label="预览设备"
        :options="deviceOptions"
      />
    `,
  }),
};

export const DisabledOption: Story = {
  render: () => ({
    components: { VSegmentedControl },
    setup() {
      const value = ref("published");
      const options: SegmentedControlOption<string>[] = [
        { value: "", label: "全部" },
        { value: "published", label: "已发布" },
        { value: "draft", label: "草稿", disabled: true },
      ];
      return { options, value };
    },
    template: `
      <VSegmentedControl
        v-model="value"
        aria-label="内容状态"
        :options="options"
      />
    `,
  }),
};

export const Disabled: Story = {
  args: {
    disabled: true,
  },
};
