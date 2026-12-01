import type { Meta, StoryObj } from "@storybook/vue3-vite";
import ThemePlayground from "./ThemePlayground.vue";

const meta = {
  title: "Design Tokens/Theme Playground",
  component: ThemePlayground,
  parameters: {
    layout: "fullscreen",
  },
} satisfies Meta<typeof ThemePlayground>;

export default meta;

type Story = StoryObj<typeof meta>;

export const Playground: Story = {};
