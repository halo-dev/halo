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

const badgeOptions: SegmentedControlOption<string>[] = [
  { value: "", label: "全部", badge: 12_345 },
  { value: "published", label: "已发布", badge: 9_876 },
  { value: "draft", label: "草稿", badge: 0 },
  { value: "scheduled", label: "计划发布", badge: "New" },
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
        :item-align="args.itemAlign"
        :options="statusOptions"
        :orientation="args.orientation"
        :size="args.size"
        :track-padding="args.trackPadding"
      />
    `,
  }),
  argTypes: {
    size: {
      control: { type: "select" },
      options: ["xs", "sm", "md", "lg", "xl"],
    },
    orientation: {
      control: { type: "select" },
      options: ["horizontal", "vertical"],
    },
    itemAlign: {
      control: { type: "select" },
      options: ["start", "center", "end"],
    },
    block: {
      control: { type: "boolean" },
    },
    disabled: {
      control: { type: "boolean" },
    },
    trackPadding: {
      control: { type: "number", min: 0, max: 6, step: 1 },
      description:
        "Track inset in pixels. Defaults to 2/3/4/4/4 for xs/sm/md/lg/xl and keeps the outer height unchanged.",
    },
  },
  args: {
    modelValue: "",
    options: statusOptions,
    orientation: "horizontal",
    itemAlign: undefined,
    size: "md",
    trackPadding: undefined,
    block: false,
    disabled: false,
  },
};

export default meta;
type Story = StoryObj<typeof VSegmentedControl>;

export const Default: Story = {};

export const WithBadges: Story = {
  render: () => ({
    components: { VSegmentedControl },
    setup() {
      const value = ref("");

      return { badgeOptions, value };
    },
    template: `
      <VSegmentedControl
        v-model="value"
        aria-label="内容状态"
        :options="badgeOptions"
      />
    `,
  }),
};

export const ExtraSmall: Story = {
  args: {
    size: "xs",
  },
};

export const Small: Story = {
  args: {
    size: "sm",
  },
};

export const Sizes: Story = {
  render: () => ({
    components: { VSegmentedControl },
    setup() {
      const xs = ref("");
      const sm = ref("");
      const md = ref("");
      const lg = ref("");
      const xl = ref("");

      return { lg, md, sm, statusOptions, xl, xs };
    },
    template: `
      <div class="flex flex-col items-start gap-4">
        <div class="flex items-center gap-3">
          <span class="w-8 text-xs text-foreground-muted">xs</span>
          <VSegmentedControl
            v-model="xs"
            aria-label="内容状态（xs）"
            :options="statusOptions"
            size="xs"
          />
        </div>
        <div class="flex items-center gap-3">
          <span class="w-8 text-xs text-foreground-muted">sm</span>
          <VSegmentedControl
            v-model="sm"
            aria-label="内容状态（sm）"
            :options="statusOptions"
            size="sm"
          />
        </div>
        <div class="flex items-center gap-3">
          <span class="w-8 text-xs text-foreground-muted">md</span>
          <VSegmentedControl
            v-model="md"
            aria-label="内容状态（md）"
            :options="statusOptions"
            size="md"
          />
        </div>
        <div class="flex items-center gap-3">
          <span class="w-8 text-xs text-foreground-muted">lg</span>
          <VSegmentedControl
            v-model="lg"
            aria-label="内容状态（lg）"
            :options="statusOptions"
            size="lg"
          />
        </div>
        <div class="flex items-center gap-3">
          <span class="w-8 text-xs text-foreground-muted">xl</span>
          <VSegmentedControl
            v-model="xl"
            aria-label="内容状态（xl）"
            :options="statusOptions"
            size="xl"
          />
        </div>
      </div>
    `,
  }),
};

export const TrackPadding: Story = {
  render: () => ({
    components: { VSegmentedControl },
    setup() {
      const compact = ref("");
      const defaultPadding = ref("");
      const roomy = ref("");

      return { compact, defaultPadding, roomy, statusOptions };
    },
    template: `
      <div class="flex flex-col items-start gap-4">
        <div class="flex items-center gap-3">
          <span class="w-24 text-xs text-foreground-muted">2px</span>
          <VSegmentedControl
            v-model="compact"
            aria-label="内容状态（2px 轨道内边距）"
            :options="statusOptions"
            :track-padding="2"
          />
        </div>
        <div class="flex items-center gap-3">
          <span class="w-24 text-xs text-foreground-muted">默认（4px）</span>
          <VSegmentedControl
            v-model="defaultPadding"
            aria-label="内容状态（默认轨道内边距）"
            :options="statusOptions"
          />
        </div>
        <div class="flex items-center gap-3">
          <span class="w-24 text-xs text-foreground-muted">6px</span>
          <VSegmentedControl
            v-model="roomy"
            aria-label="内容状态（6px 轨道内边距）"
            :options="statusOptions"
            :track-padding="6"
          />
        </div>
      </div>
    `,
  }),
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

export const VerticalCentered: Story = {
  args: {
    orientation: "vertical",
    block: true,
    itemAlign: "center",
  },
  decorators: [
    () => ({
      template: '<div class="w-48"><story /></div>',
    }),
  ],
};

export const ItemAlignment: Story = {
  render: () => ({
    components: { VSegmentedControl },
    setup() {
      const start = ref("");
      const center = ref("");

      return { center, start, statusOptions };
    },
    template: `
      <div class="flex items-start gap-8">
        <div class="w-48 space-y-2">
          <div class="text-xs text-foreground-muted">默认（vertical → start）</div>
          <VSegmentedControl
            v-model="start"
            aria-label="内容状态（默认对齐）"
            :options="statusOptions"
            block
            orientation="vertical"
          />
        </div>
        <div class="w-48 space-y-2">
          <div class="text-xs text-foreground-muted">item-align="center"</div>
          <VSegmentedControl
            v-model="center"
            aria-label="内容状态（居中对齐）"
            :options="statusOptions"
            block
            item-align="center"
            orientation="vertical"
          />
        </div>
      </div>
    `,
  }),
};

export const WithIcons: Story = {
  render: (args) => ({
    components: { VSegmentedControl },
    setup() {
      const value = ref("desktop");
      return { args, deviceOptions, value };
    },
    template: `
      <VSegmentedControl
        v-model="value"
        aria-label="预览设备"
        :options="deviceOptions"
        :size="args.size"
        :track-padding="args.trackPadding"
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
