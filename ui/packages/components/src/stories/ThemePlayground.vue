<script setup lang="ts">
import {
  computed,
  onBeforeUnmount,
  onMounted,
  reactive,
  ref,
  watch,
} from "vue";
import { VAccordion, VAccordionItem } from "../components/accordion";
import { VAlert } from "../components/alert";
import { VAvatar, VAvatarGroup } from "../components/avatar";
import { VButton } from "../components/button";
import { VCard } from "../components/card";
import {
  VDatePickerDropdown,
  VDateRangePickerDropdown,
  type DateRangeValue,
} from "../components/date-picker";
import { VDescription, VDescriptionItem } from "../components/description";
import { VDialog } from "../components/dialog";
import { VDrawer } from "../components/drawer";
import {
  VDropdown,
  VDropdownDivider,
  VDropdownItem,
} from "../components/dropdown";
import { VEmpty } from "../components/empty";
import { VEntity, VEntityContainer, VEntityField } from "../components/entity";
import {
  VFilterDropdown,
  type FilterDropdownOption,
} from "../components/filter";
import { VPageHeader } from "../components/header";
import { VLoading } from "../components/loading";
import { VMenu, VMenuItem, VMenuLabel } from "../components/menu";
import { VModal } from "../components/modal";
import { VPagination } from "../components/pagination";
import { VPopover } from "../components/popover";
import { VScrollArea } from "../components/scroll-area";
import { VSegmentedControl } from "../components/segmented-control";
import { VSkeleton, VSkeletonText } from "../components/skeleton";
import { VSpace } from "../components/space";
import { VStatusDot, type StatusDotColor } from "../components/status";
import { VSwitch } from "../components/switch";
import { VTable, createTableColumnHelper } from "../components/table";
import { VTabbar } from "../components/tabs";
import { VTag } from "../components/tag";
import { Toast } from "../components/toast";
import { VTooltipComponent } from "../components/tooltip";
import {
  IconAddCircle,
  IconBookRead,
  IconCalendar,
  IconDashboard,
  IconDeleteBin,
  IconExternalLinkLine,
  IconFolder,
  IconMessage,
  IconMore,
  IconPages,
  IconRefreshLine,
  IconSettings,
} from "../icons/icons";
import { getContrastColor, getContrastRatio } from "../utils/color";

type ThemeMode = "light" | "dark";

type ThemeKey =
  | "primary"
  | "neutral"
  | "danger"
  | "success"
  | "warning"
  | "info"
  | "background"
  | "surface"
  | "foreground"
  | "border"
  | "input";

type ThemeForegroundKey =
  | "primaryForeground"
  | "neutralForeground"
  | "dangerForeground"
  | "successForeground"
  | "warningForeground"
  | "infoForeground";

type ThemePalette = Record<ThemeKey, string> &
  Record<ThemeForegroundKey, string> & {
    radius: string;
  };

type ThemeVariable = `--${string}`;

type ThemeStyle = Record<ThemeVariable, string>;

const colorFields: Array<{ key: ThemeKey; label: string }> = [
  { key: "primary", label: "主色" },
  { key: "neutral", label: "中性色" },
  { key: "danger", label: "危险" },
  { key: "success", label: "成功" },
  { key: "warning", label: "警告" },
  { key: "info", label: "信息" },
  { key: "background", label: "页面背景" },
  { key: "surface", label: "表面" },
  { key: "foreground", label: "正文" },
  { key: "border", label: "分隔线" },
  { key: "input", label: "控件边框" },
];

const foregroundFields: Array<{
  key: ThemeForegroundKey;
  baseKey: ThemeKey;
  variable: ThemeVariable;
  label: string;
}> = [
  {
    key: "primaryForeground",
    baseKey: "primary",
    variable: "--ui-color-primary-foreground",
    label: "主色",
  },
  {
    key: "neutralForeground",
    baseKey: "neutral",
    variable: "--ui-color-neutral-foreground",
    label: "中性色",
  },
  {
    key: "dangerForeground",
    baseKey: "danger",
    variable: "--ui-color-danger-foreground",
    label: "危险色",
  },
  {
    key: "successForeground",
    baseKey: "success",
    variable: "--ui-color-success-foreground",
    label: "成功色",
  },
  {
    key: "warningForeground",
    baseKey: "warning",
    variable: "--ui-color-warning-foreground",
    label: "警告色",
  },
  {
    key: "infoForeground",
    baseKey: "info",
    variable: "--ui-color-info-foreground",
    label: "信息色",
  },
];

type ThemePreset = {
  label: string;
  primary: string;
  neutral: string;
  primaryForeground?: string;
};

const presets: ThemePreset[] = [
  {
    label: "Halo",
    primary: "oklch(0.7603 0.1288 167.1)",
    primaryForeground: "oklch(1 0 0)",
    neutral: "oklch(0.2123 0.053 267.42)",
  },
  {
    label: "Ocean",
    primary: "oklch(0.5461 0.2152 262.88)",
    neutral: "oklch(0.2077 0.0398 265.75)",
  },
  {
    label: "Violet",
    primary: "oklch(0.599 0.2299 286.2)",
    neutral: "oklch(0.2827 0.1351 291.09)",
  },
  {
    label: "Ember",
    primary: "oklch(0.7049 0.1867 47.6)",
    neutral: "oklch(0.2659 0.0762 36.26)",
  },
];

const modes = [
  { value: "light", label: "浅色" },
  { value: "dark", label: "深色" },
] as const;

const sizeSteps = ["xs", "sm", "md", "lg", "xl"] as const;

const statusOptions = [
  { value: "all", label: "全部" },
  { value: "published", label: "已发布" },
  { value: "draft", label: "草稿" },
];

const tabItems = [
  { id: "general", label: "基础设置" },
  { id: "post", label: "文章设置" },
  { id: "seo", label: "SEO 设置" },
];

const tabContent: Record<string, string> = {
  general: "通用设置负责站点名称、语言和时区。",
  post: "文章设置控制默认编辑器、摘要和发布行为。",
  seo: "SEO 设置用于配置标题模板、描述和站点地图。",
};

const authorOptions: FilterDropdownOption[] = [
  { label: "全部作者", value: "all" },
  { label: "admin", value: "admin", description: "超级管理员" },
  { label: "editor", value: "editor", description: "站点编辑" },
];

const menuOpenIds = ["content"];

interface DemoPost {
  id: string;
  title: string;
  status: string;
  views: number;
}

const demoPosts: DemoPost[] = [
  { id: "intro", title: "Halo 主题开发入门", status: "已发布", views: 1280 },
  { id: "migration", title: "插件迁移注意事项", status: "草稿", views: 642 },
  {
    id: "release",
    title: "2.28 版本发布说明",
    status: "已发布",
    views: 2310,
  },
];

const demoColumn = createTableColumnHelper<DemoPost>();
const demoColumns = demoColumn.columns([
  demoColumn.accessor("title", {
    header: "标题",
    enableSorting: true,
    sortFn: "text",
    meta: { minWidth: 220 },
  }),
  demoColumn.accessor("status", {
    header: "状态",
    meta: { width: 100 },
  }),
  demoColumn.accessor("views", {
    header: "浏览量",
    meta: { align: "right", width: 100 },
  }),
]);

interface DemoEntity {
  id: string;
  title: string;
  description: string;
  color: StatusDotColor;
  statusText: string;
  tag: string;
  selected: boolean;
}

const demoEntities: DemoEntity[] = [
  {
    id: "intro",
    title: "Halo 主题开发入门",
    description: "docs / theme-development",
    color: "success",
    statusText: "已发布",
    tag: "置顶",
    selected: true,
  },
  {
    id: "release",
    title: "2.28 版本发布说明",
    description: "release / changelog",
    color: "warning",
    statusText: "待审核",
    tag: "草稿",
    selected: false,
  },
  {
    id: "migration",
    title: "插件迁移注意事项",
    description: "plugin / migration",
    color: "neutral",
    statusText: "已归档",
    tag: "文档",
    selected: false,
  },
];

const triggerClass =
  "rounded-base border-input bg-surface text-foreground hover:border-border-strong focus-visible:border-ring focus-visible:ring-ring/30 flex h-[var(--ui-control-height-md)] w-full items-center justify-between gap-2 border px-[var(--ui-control-padding-x-md)] text-[length:var(--ui-control-font-size-md)] leading-[var(--ui-control-line-height-md)] transition-colors focus-visible:ring-2 focus-visible:outline-hidden";

function emptyPalette(): ThemePalette {
  return {
    primary: "#000000",
    primaryForeground: "#000000",
    neutral: "#000000",
    neutralForeground: "#000000",
    danger: "#000000",
    dangerForeground: "#000000",
    success: "#000000",
    successForeground: "#000000",
    warning: "#000000",
    warningForeground: "#000000",
    info: "#000000",
    infoForeground: "#000000",
    background: "#000000",
    surface: "#000000",
    foreground: "#000000",
    border: "#000000",
    input: "#000000",
    radius: "6px",
  };
}

const mode = ref<ThemeMode>("light");
const enabled = ref(true);
const notifications = ref(false);
const subscribe = ref(true);
const copied = ref(false);
const segment = ref("all");
const activeTab = ref("general");
const page = ref(2);
const pageSize = ref(10);
const date = ref("2026-11-19");
const dateRange = ref<DateRangeValue>({
  start: "2026-11-05",
  end: "2026-11-19",
});
const filterValue = ref<string | number | boolean>("admin");
const popoverName = ref("Halo");
const menuActive = ref("posts");
const modalVisible = ref(false);
const drawerVisible = ref(false);
const dialogVisible = ref(false);

const palettes = reactive<Record<ThemeMode, ThemePalette>>({
  light: emptyPalette(),
  dark: emptyPalette(),
});

const palette = computed(() => palettes[mode.value]);

const foregroundByBaseKey: Partial<Record<ThemeKey, ThemeForegroundKey>> = {
  primary: "primaryForeground",
  neutral: "neutralForeground",
  danger: "dangerForeground",
  success: "successForeground",
  warning: "warningForeground",
  info: "infoForeground",
};

const foregroundContrast = computed<
  Record<ThemeForegroundKey, number | undefined>
>(() => {
  const result = {} as Record<ThemeForegroundKey, number | undefined>;

  for (const field of foregroundFields) {
    result[field.key] = getContrastRatio(
      palette.value[field.baseKey],
      palette.value[field.key]
    );
  }

  return result;
});

const themeStyle = computed<ThemeStyle>(() => {
  const current = palette.value;
  const style: ThemeStyle = {
    "--ui-radius": current.radius,
    "--ui-radius-xs": "calc(var(--ui-radius) / 3)",
    "--ui-radius-sm": "calc(var(--ui-radius) / 3 * 2)",
    "--ui-radius-md": "var(--ui-radius)",
    "--ui-radius-lg": "calc(var(--ui-radius) / 3 * 4)",
    "--ui-radius-xl": "calc(var(--ui-radius) * 2)",
    "--ui-radius-2xl": "calc(var(--ui-radius) / 3 * 8)",
    "--ui-radius-3xl": "calc(var(--ui-radius) * 4)",
  };

  for (const field of colorFields) {
    style[`--ui-color-${field.key}`] = current[field.key];
  }

  for (const field of foregroundFields) {
    style[field.variable] = current[field.key];
  }

  return style;
});

const radius = computed({
  get: () => Number.parseInt(palette.value.radius, 10) || 0,
  set: (value: number) => {
    palette.value.radius = `${value}px`;
  },
});

const exportedCss = computed(() => {
  const declarations = (current: ThemePalette) =>
    [
      ...colorFields.map(
        (field) => `  --ui-color-${field.key}: ${current[field.key]};`
      ),
      ...foregroundFields.map(
        (field) => `  ${field.variable}: ${current[field.key]};`
      ),
      `  --ui-radius: ${current.radius};`,
      `  --ui-radius-xs: calc(var(--ui-radius) / 3);`,
      `  --ui-radius-sm: calc(var(--ui-radius) / 3 * 2);`,
      `  --ui-radius-md: var(--ui-radius);`,
      `  --ui-radius-lg: calc(var(--ui-radius) / 3 * 4);`,
      `  --ui-radius-xl: calc(var(--ui-radius) * 2);`,
      `  --ui-radius-2xl: calc(var(--ui-radius) / 3 * 8);`,
      `  --ui-radius-3xl: calc(var(--ui-radius) * 4);`,
    ].join("\n");

  return `/* Halo UI theme */
:root {
${declarations(palettes.light)}
}

[data-theme="dark"] {
${declarations(palettes.dark)}
}`;
});

const segmentLabel = computed(
  () =>
    statusOptions.find((item) => item.value === segment.value)?.label ??
    segment.value
);

const dateRangeLabel = computed(() => {
  const { start, end } = dateRange.value;
  return start && end ? `${start} 至 ${end}` : "选择日期范围";
});

let defaultPalettes: Record<ThemeMode, ThemePalette> | undefined;
let rootThemeApplied = false;

function readPalette(theme: ThemeMode): ThemePalette {
  const probe = document.createElement("div");
  probe.dataset.theme = theme;
  probe.style.cssText =
    "position:fixed;top:0;left:-9999px;width:1px;height:1px;overflow:hidden;pointer-events:none";
  document.body.appendChild(probe);

  const styles = getComputedStyle(probe);
  const read = (name: string) =>
    styles.getPropertyValue(name).trim() || "#000000";

  const result: ThemePalette = {
    primary: read("--ui-color-primary"),
    primaryForeground: read("--ui-color-primary-foreground"),
    neutral: read("--ui-color-neutral"),
    neutralForeground: read("--ui-color-neutral-foreground"),
    danger: read("--ui-color-danger"),
    dangerForeground: read("--ui-color-danger-foreground"),
    success: read("--ui-color-success"),
    successForeground: read("--ui-color-success-foreground"),
    warning: read("--ui-color-warning"),
    warningForeground: read("--ui-color-warning-foreground"),
    info: read("--ui-color-info"),
    infoForeground: read("--ui-color-info-foreground"),
    background: read("--ui-color-background"),
    surface: read("--ui-color-surface"),
    foreground: read("--ui-color-foreground"),
    border: read("--ui-color-border"),
    input: read("--ui-color-input"),
    radius: read("--ui-radius") || "6px",
  };

  probe.remove();

  return result;
}

function reset() {
  defaultPalettes ??= {
    light: readPalette("light"),
    dark: readPalette("dark"),
  };
  palettes.light = { ...defaultPalettes.light };
  palettes.dark = { ...defaultPalettes.dark };
}

function applyPreset(preset: ThemePreset) {
  palette.value.primary = preset.primary;
  palette.value.neutral = preset.neutral;

  if (preset.primaryForeground) {
    palette.value.primaryForeground = preset.primaryForeground;
  } else {
    syncForeground("primary");
  }

  syncForeground("neutral");
}

function syncForeground(key: ThemeKey) {
  const foregroundKey = foregroundByBaseKey[key];
  if (!foregroundKey) {
    return;
  }

  const foreground = getContrastColor(palette.value[key]);
  if (foreground) {
    palette.value[foregroundKey] = foreground;
  }
}

function updateBaseColor(key: ThemeKey, event: Event) {
  palette.value[key] = (event.target as HTMLInputElement).value;
  syncForeground(key);
}

function updateForeground(key: ThemeForegroundKey, event: Event) {
  palette.value[key] = (event.target as HTMLInputElement).value;
}

function isPresetActive(preset: ThemePreset) {
  return (
    palette.value.primary.toLowerCase() === preset.primary.toLowerCase() &&
    palette.value.neutral.toLowerCase() === preset.neutral.toLowerCase()
  );
}

function applyRootTheme() {
  if (typeof document === "undefined") {
    return;
  }

  const root = document.documentElement;
  root.dataset.theme = mode.value;

  for (const [name, value] of Object.entries(themeStyle.value)) {
    root.style.setProperty(name, value);
  }

  rootThemeApplied = true;
}

function clearRootTheme() {
  if (typeof document === "undefined" || !rootThemeApplied) {
    return;
  }

  const root = document.documentElement;
  delete root.dataset.theme;

  for (const name of Object.keys(themeStyle.value)) {
    root.style.removeProperty(name);
  }

  rootThemeApplied = false;
}

function notify(type: "success" | "info" | "warning" | "error") {
  const messages = {
    success: "站点设置已保存",
    info: "正在同步远程附件",
    warning: "主题存在可用更新",
    error: "插件启用失败",
  } as const;

  Toast[type](messages[type]);
}

function closeDialog() {
  dialogVisible.value = false;
}

async function copyCss() {
  try {
    await navigator.clipboard.writeText(exportedCss.value);
  } catch {
    Toast.warning("剪贴板不可用，请手动选择代码复制");
    return;
  }

  copied.value = true;
  window.setTimeout(() => {
    copied.value = false;
  }, 1500);
}

onMounted(() => {
  reset();
  applyRootTheme();
});

onBeforeUnmount(clearRootTheme);

watch([mode, themeStyle], applyRootTheme);
</script>

<template>
  <div
    :data-theme="mode"
    :style="themeStyle"
    class="bg-background text-foreground min-h-screen p-6"
  >
    <div class="mx-auto flex max-w-6xl flex-col gap-6">
      <header class="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 class="text-lg font-semibold">Design Tokens</h1>
          <p class="text-foreground-muted mt-1 text-sm">
            调整变量，组件实时响应。
          </p>
        </div>
        <div class="flex items-center gap-2">
          <div
            aria-label="颜色模式"
            class="rounded-base border-border bg-surface inline-flex border p-0.5"
            role="group"
          >
            <button
              v-for="item in modes"
              :key="item.value"
              :aria-pressed="mode === item.value"
              class="rounded-sm px-3 py-1 text-sm transition-colors"
              :class="
                mode === item.value
                  ? 'bg-surface-selected text-foreground font-medium'
                  : 'text-foreground-muted hover:text-foreground'
              "
              type="button"
              @click="mode = item.value"
            >
              {{ item.label }}
            </button>
          </div>
          <VButton size="sm" @click="reset">重置</VButton>
        </div>
      </header>

      <div class="grid grid-cols-1 gap-6 lg:grid-cols-[22rem_minmax(0,1fr)]!">
        <aside class="flex flex-col gap-4">
          <section class="rounded-base border-border bg-surface border p-4">
            <h2 class="text-sm font-semibold">预设</h2>
            <div class="mt-3 grid grid-cols-2 gap-2">
              <button
                v-for="preset in presets"
                :key="preset.label"
                class="rounded-base flex items-center gap-2 border px-2.5 py-2 text-left text-sm transition-colors"
                :class="
                  isPresetActive(preset)
                    ? 'border-ring bg-surface-muted'
                    : 'border-border hover:bg-surface-hover'
                "
                type="button"
                @click="applyPreset(preset)"
              >
                <span
                  class="ring-border size-3 rounded-full ring-1"
                  :style="{ backgroundColor: preset.primary }"
                ></span>
                {{ preset.label }}
              </button>
            </div>
          </section>

          <section class="rounded-base border-border bg-surface border p-4">
            <h2 class="text-sm font-semibold">颜色</h2>
            <div class="mt-3 flex flex-col gap-1">
              <label
                v-for="field in colorFields"
                :key="field.key"
                class="hover:bg-surface-hover flex cursor-pointer items-center gap-3 rounded-sm px-1 py-1.5 text-sm"
              >
                <span class="text-foreground-secondary flex-1">
                  {{ field.label }}
                </span>
                <input
                  :aria-label="field.label"
                  :value="palette[field.key]"
                  class="border-input bg-surface h-7 w-9 cursor-pointer rounded-sm border p-0.5"
                  type="color"
                  @input="updateBaseColor(field.key, $event)"
                />
                <code
                  class="text-foreground-muted w-28 text-left text-[10px] leading-tight break-words"
                >
                  {{ palette[field.key] }}
                </code>
              </label>
            </div>
          </section>

          <section class="rounded-base border-border bg-surface border p-4">
            <div class="flex items-center justify-between gap-3">
              <h2 class="text-sm font-semibold">前景色</h2>
              <span class="text-foreground-muted text-[11px]">
                自动计算 · ≥4.5 通过 AA
              </span>
            </div>
            <div class="mt-3 flex flex-col gap-1">
              <label
                v-for="field in foregroundFields"
                :key="field.key"
                class="hover:bg-surface-hover flex cursor-pointer items-center gap-3 rounded-sm px-1 py-1.5 text-sm"
              >
                <span class="text-foreground-secondary flex-1">
                  {{ field.label }}上的文字
                </span>
                <input
                  :aria-label="`${field.label}上的文字`"
                  :value="palette[field.key]"
                  class="border-input bg-surface h-7 w-9 cursor-pointer rounded-sm border p-0.5"
                  type="color"
                  @input="updateForeground(field.key, $event)"
                />
                <code
                  class="text-foreground-muted w-28 text-left text-[10px] leading-tight break-words"
                >
                  {{ palette[field.key] }}
                </code>
                <span
                  class="w-10 text-right text-[11px] tabular-nums"
                  :class="
                    (foregroundContrast[field.key] ?? 0) >= 4.5
                      ? 'text-success'
                      : 'text-danger'
                  "
                >
                  {{ foregroundContrast[field.key]?.toFixed(2) ?? "—" }}
                </span>
              </label>
            </div>
          </section>

          <section class="rounded-base border-border bg-surface border p-4">
            <div class="flex items-center justify-between gap-3">
              <h2 class="text-sm font-semibold">圆角</h2>
              <code class="text-foreground-muted text-[11px]">
                {{ palette.radius }}
              </code>
            </div>
            <input
              v-model.number="radius"
              aria-label="圆角"
              class="accent-primary mt-3 w-full"
              max="16"
              min="0"
              type="range"
            />
            <div class="mt-3 flex items-end gap-2">
              <div
                class="border-input bg-primary size-8 border"
                :style="{ borderRadius: palette.radius }"
              ></div>
              <div
                class="border-border bg-surface-subtle size-10 border"
                :style="{ borderRadius: palette.radius }"
              ></div>
              <div
                class="border-border bg-surface-muted h-8 w-16 border"
                :style="{ borderRadius: palette.radius }"
              ></div>
            </div>
          </section>

          <section class="rounded-base border-border bg-surface border p-4">
            <div class="flex items-center justify-between gap-3">
              <h2 class="text-sm font-semibold">CSS</h2>
              <VButton size="xs" @click="copyCss">
                {{ copied ? "已复制" : "复制" }}
              </VButton>
            </div>
            <pre
              class="rounded-base bg-surface-subtle text-foreground-secondary mt-3 overflow-auto p-3 font-mono text-[11px] leading-5 break-words whitespace-pre-wrap"
              >{{ exportedCss }}</pre>
          </section>
        </aside>

        <main class="grid grid-cols-1 gap-6 xl:grid-cols-2!">
          <VCard title="按钮">
            <div class="flex flex-wrap gap-2">
              <VButton color="primary">保存</VButton>
              <VButton color="neutral" variant="solid">预览</VButton>
              <VButton color="danger">删除</VButton>
              <VButton color="success">成功</VButton>
              <VButton color="warning">警告</VButton>
              <VButton color="info">信息</VButton>
            </div>
            <div class="mt-2 flex flex-wrap gap-2">
              <VButton>取消</VButton>
              <VButton variant="soft">默认</VButton>
              <VButton color="primary" variant="soft">主色</VButton>
              <VButton color="danger" variant="ghost">危险</VButton>
              <VButton color="primary" variant="outline">主色描边</VButton>
            </div>
            <div class="mt-4 flex flex-wrap items-center gap-2">
              <VButton size="xs">超小</VButton>
              <VButton size="sm">小号</VButton>
              <VButton size="md">中号</VButton>
              <VButton size="lg">大号</VButton>
              <VButton size="xl">特大</VButton>
              <VButton disabled>禁用</VButton>
              <VButton loading>加载中</VButton>
            </div>
            <div class="mt-4 flex flex-wrap items-center gap-2">
              <VButton label="添加" shape="circle">
                <template #icon>
                  <IconAddCircle />
                </template>
              </VButton>
              <VButton shape="round" color="primary">圆角按钮</VButton>
              <VButton block color="neutral" variant="solid">块级按钮</VButton>
            </div>
          </VCard>

          <VCard title="尺寸工具类">
            <div class="flex flex-wrap items-center gap-2">
              <button
                class="rounded-base border-input bg-surface text-foreground h-control-md px-control-x-md text-control-md border"
                type="button"
              >
                control-md
              </button>
              <span
                class="rounded-base border-input bg-surface text-foreground h-tag-md px-tag-x-md text-tag-md inline-flex items-center border"
              >
                tag-md
              </span>
            </div>
            <p class="text-foreground-muted mt-3 text-xs">
              插件可以直接使用 h-control-md、px-control-x-md、text-control-md
              等工具类。
            </p>
          </VCard>

          <VCard class="xl:col-span-2" title="尺寸阶梯">
            <div class="grid gap-x-4 gap-y-3 sm:grid-cols-[3rem_1fr]">
              <template v-for="size in sizeSteps" :key="size">
                <div class="text-foreground-muted pt-1.5 font-mono text-xs">
                  {{ size }}
                </div>
                <div class="flex flex-wrap items-center gap-2">
                  <VButton :size="size">按钮</VButton>
                  <input
                    :placeholder="`输入框 ${size}`"
                    :style="{
                      height: `var(--ui-control-height-${size})`,
                      paddingInline: `var(--ui-control-padding-x-${size})`,
                      fontSize: `var(--ui-control-font-size-${size})`,
                      lineHeight: `var(--ui-control-line-height-${size})`,
                    }"
                    class="rounded-base border-input bg-surface text-foreground placeholder:text-foreground-muted focus:border-ring focus:ring-ring/30 w-40 border outline-hidden focus:ring-2"
                    type="text"
                  />
                  <VTag :size="size">标签</VTag>
                </div>
              </template>
            </div>
          </VCard>

          <VCard title="表单控件">
            <div class="flex flex-col gap-4">
              <label class="flex flex-col gap-1.5 text-sm">
                <span class="text-foreground-secondary font-medium">
                  站点名称
                </span>
                <input
                  class="rounded-base border-input bg-surface text-foreground placeholder:text-foreground-muted focus:border-ring focus:ring-ring/30 h-[var(--ui-control-height-md)] border px-[var(--ui-control-padding-x-md)] text-[length:var(--ui-control-font-size-md)] leading-[var(--ui-control-line-height-md)] outline-hidden focus:ring-2"
                  placeholder="Halo"
                  type="text"
                />
              </label>
              <label class="flex flex-col gap-1.5 text-sm">
                <span class="text-foreground-secondary font-medium">
                  语言
                </span>
                <select
                  class="rounded-base border-input bg-surface text-foreground focus:border-ring focus:ring-ring/30 h-[var(--ui-control-height-md)] border px-[var(--ui-control-padding-x-md)] text-[length:var(--ui-control-font-size-md)] leading-[var(--ui-control-line-height-md)] outline-hidden focus:ring-2"
                >
                  <option>简体中文</option>
                  <option>English</option>
                  <option>日本語</option>
                </select>
              </label>
              <label class="flex flex-col gap-1.5 text-sm">
                <span class="text-foreground-secondary font-medium">
                  站点描述
                </span>
                <textarea
                  class="rounded-base border-input bg-surface text-foreground placeholder:text-foreground-muted focus:border-ring focus:ring-ring/30 min-h-20 border px-[var(--ui-control-padding-x-md)] py-2 text-[length:var(--ui-control-font-size-md)] leading-[var(--ui-control-line-height-md)] outline-hidden focus:ring-2"
                  placeholder="用一句话介绍这个站点"
                ></textarea>
              </label>
              <div class="flex flex-wrap items-center gap-x-6 gap-y-3">
                <VSwitch v-model="enabled" label="启用评论" />
                <VSwitch v-model="notifications" label="接收通知" />
                <VSwitch disabled label="已停用的开关" />
                <VSwitch loading label="保存中" />
              </div>
              <div class="flex flex-wrap items-center gap-x-6 gap-y-2 text-sm">
                <label class="flex items-center gap-2">
                  <input
                    v-model="subscribe"
                    class="accent-primary size-4"
                    type="checkbox"
                  />
                  <span class="text-foreground-secondary">复选选项</span>
                </label>
                <label class="flex items-center gap-2">
                  <input
                    checked
                    class="accent-primary size-4"
                    name="playground-visibility"
                    type="radio"
                  />
                  <span class="text-foreground-secondary">公开</span>
                </label>
                <label class="flex items-center gap-2">
                  <input
                    class="accent-primary size-4"
                    name="playground-visibility"
                    type="radio"
                  />
                  <span class="text-foreground-secondary">私密</span>
                </label>
              </div>
            </div>
          </VCard>

          <VCard title="反馈">
            <div class="flex flex-col gap-3">
              <VAlert
                :closable="false"
                description="设置已更新。"
                title="保存成功"
                color="success"
              />
              <VAlert
                :closable="false"
                description="正在拉取远程附件。"
                title="同步中"
                color="info"
              />
              <VAlert
                :closable="false"
                description="部分内容需要重新索引。"
                title="需要注意"
                color="warning"
              />
              <VAlert
                :closable="false"
                description="插件启用时发生异常。"
                title="操作失败"
                color="danger"
              />
              <VAlert
                :closable="false"
                description="主色用于强调当前站点的主要操作。"
                title="主色提示"
                color="primary"
              />
              <VAlert
                :closable="false"
                description="中性提示用于普通信息。"
                title="中性提示"
                color="neutral"
              />
            </div>
          </VCard>

          <VCard title="标签与头像">
            <div class="flex flex-wrap items-center gap-2">
              <VTag color="primary">默认</VTag>
              <VTag color="success" variant="soft">正常</VTag>
              <VTag size="xs" color="info" variant="soft">超小</VTag>
              <VTag size="sm" color="warning" variant="soft">待处理</VTag>
              <VTag size="lg" color="danger" variant="soft">失败</VTag>
              <VTag size="xl" color="primary" variant="soft">特大</VTag>
              <VTag rounded color="info">草稿</VTag>
              <VTag color="neutral" variant="soft">已归档</VTag>
              <VTag color="primary" variant="outline">主色描边</VTag>
              <VTag color="neutral" variant="outline">中性描边</VTag>
            </div>
            <div class="mt-3 flex flex-wrap items-center gap-2">
              <VTag color="primary" variant="outline">主色</VTag>
              <VTag color="neutral" variant="outline">中性</VTag>
              <VTag color="success" variant="outline">成功</VTag>
              <VTag color="warning" variant="outline">警告</VTag>
              <VTag color="info" variant="outline">信息</VTag>
              <VTag color="danger" variant="outline">危险</VTag>
            </div>
            <div class="mt-5 flex flex-wrap items-center gap-4">
              <VAvatar alt="Halo Admin" size="lg" />
              <VAvatar alt="Plugin QA" size="md" />
              <VAvatar alt="Theme Lead" size="sm" />
              <VAvatar alt="Docs Owner" size="xs" />
              <VAvatar alt="Ryan Wang" circle size="md" />
              <VAvatarGroup size="sm">
                <VAvatar alt="Halo Admin" />
                <VAvatar alt="Plugin QA" />
                <VAvatar alt="Theme Lead" />
                <VAvatar alt="Docs Owner" />
              </VAvatarGroup>
            </div>
            <div class="mt-5 flex flex-wrap items-center gap-4">
              <VStatusDot color="neutral" text="默认" />
              <VStatusDot color="primary" text="主色" />
              <VStatusDot color="success" text="运行中" />
              <VStatusDot color="warning" text="待更新" />
              <VStatusDot color="danger" text="异常" />
              <VStatusDot color="info" text="提示" />
              <VStatusDot animate color="info" text="处理中" />
            </div>
          </VCard>

          <VCard title="加载与空状态">
            <div
              class="rounded-base border-border bg-surface-subtle border p-4"
            >
              <VLoading />
            </div>
            <div class="mt-4 flex items-center gap-4">
              <VSkeleton circle width="2.5rem" />
              <div class="flex-1">
                <VSkeleton height="0.75rem" shape="text" width="45%" />
                <VSkeletonText class="mt-2" :lines="2" />
              </div>
            </div>
            <div class="rounded-base border-border mt-4 border">
              <VEmpty
                message="页面适合用于关于我们、友情链接等固定内容。"
                size="sm"
                title="还没有创建任何页面"
              >
                <template #actions>
                  <VButton size="sm" color="primary">新建页面</VButton>
                </template>
              </VEmpty>
            </div>
          </VCard>

          <VCard title="描述列表">
            <VDescription bordered label-width="6rem" title="站点信息">
              <VDescriptionItem label="站点名称" content="Halo Playground" />
              <VDescriptionItem label="版本" content="2.28.0" />
              <VDescriptionItem
                label="访问地址"
                content="https://www.halo.run"
              />
              <VDescriptionItem label="运行状态">
                <VSpace spacing="sm">
                  <VStatusDot color="success" text="运行中" />
                  <span class="text-foreground-muted text-xs">
                    2 分钟前检查
                  </span>
                </VSpace>
              </VDescriptionItem>
              <VDescriptionItem :span="2" label="发布说明">
                优化大站点的索引拆分逻辑，并修复定时生成任务的异常重试。
              </VDescriptionItem>
            </VDescription>
          </VCard>

          <VCard class="xl:col-span-2" title="页面头部">
            <div class="rounded-base border-border overflow-hidden border">
              <VPageHeader
                bordered
                subtitle="共 128 篇 · 最近更新于 2 分钟前"
                title="文章管理"
              >
                <template #icon>
                  <IconBookRead />
                </template>
                <template #actions>
                  <VButton size="sm">
                    <template #icon>
                      <IconRefreshLine />
                    </template>
                    刷新
                  </VButton>
                  <VButton size="sm" color="primary">
                    <template #icon>
                      <IconAddCircle />
                    </template>
                    新建文章
                  </VButton>
                </template>
              </VPageHeader>
              <div class="bg-surface-subtle p-4">
                <div
                  class="rounded-base border-border bg-surface divide-border divide-y border"
                >
                  <div
                    v-for="post in demoPosts.slice(0, 2)"
                    :key="post.id"
                    class="flex items-center justify-between gap-4 px-4 py-3"
                  >
                    <div class="min-w-0">
                      <p class="text-foreground truncate text-sm font-medium">
                        {{ post.title }}
                      </p>
                      <p class="text-foreground-muted mt-1 text-xs">
                        docs / theme-development · {{ post.views }} 次浏览
                      </p>
                    </div>
                    <VTag size="sm" color="neutral">
                      {{ post.status }}
                    </VTag>
                  </div>
                </div>
              </div>
            </div>
          </VCard>

          <VCard class="xl:col-span-2" title="标签页与分段控件">
            <VTabbar
              v-model:active-id="activeTab"
              :items="tabItems"
              variant="pills"
            />
            <p
              class="rounded-base bg-surface-subtle text-foreground-secondary mt-4 p-3 text-sm"
            >
              {{ tabContent[activeTab] }}
            </p>
            <div class="border-border mt-5 border-t pt-5">
              <VSegmentedControl
                v-model="segment"
                aria-label="内容状态"
                :options="statusOptions"
              />
              <p class="text-foreground-muted mt-3 text-sm">
                当前筛选：{{ segmentLabel }}
              </p>
            </div>
          </VCard>

          <VCard title="导航菜单">
            <div
              class="rounded-base border-border bg-surface-subtle border p-2"
            >
              <VMenu :open-ids="menuOpenIds">
                <VMenuItem
                  id="dashboard"
                  title="仪表盘"
                  :active="menuActive === 'dashboard'"
                  @select="menuActive = $event"
                >
                  <template #icon>
                    <IconDashboard />
                  </template>
                </VMenuItem>
                <VMenuLabel>内容管理</VMenuLabel>
                <VMenuItem
                  id="content"
                  title="内容"
                  @select="menuActive = $event"
                >
                  <template #icon>
                    <IconBookRead />
                  </template>
                  <VMenuItem
                    id="posts"
                    title="文章"
                    :active="menuActive === 'posts'"
                    @select="menuActive = $event"
                  />
                  <VMenuItem
                    id="pages"
                    title="页面"
                    :active="menuActive === 'pages'"
                    @select="menuActive = $event"
                  />
                </VMenuItem>
                <VMenuItem
                  id="comments"
                  title="评论"
                  :active="menuActive === 'comments'"
                  @select="menuActive = $event"
                >
                  <template #icon>
                    <IconMessage />
                  </template>
                </VMenuItem>
                <VMenuItem
                  id="attachments"
                  title="附件"
                  :active="menuActive === 'attachments'"
                  @select="menuActive = $event"
                >
                  <template #icon>
                    <IconFolder />
                  </template>
                </VMenuItem>
                <VMenuLabel>系统</VMenuLabel>
                <VMenuItem
                  id="appearance"
                  title="外观"
                  :active="menuActive === 'appearance'"
                  @select="menuActive = $event"
                >
                  <template #icon>
                    <IconPages />
                  </template>
                </VMenuItem>
                <VMenuItem
                  id="settings"
                  title="设置"
                  :active="menuActive === 'settings'"
                  @select="menuActive = $event"
                >
                  <template #icon>
                    <IconSettings />
                  </template>
                </VMenuItem>
              </VMenu>
            </div>
            <p class="text-foreground-muted mt-3 text-sm">
              当前选中：{{ menuActive }}
            </p>
          </VCard>

          <VCard title="布局与滚动">
            <VSpace block spacing="sm" wrap>
              <VButton size="sm">左侧</VButton>
              <VButton size="sm">中间</VButton>
              <VButton size="sm">右侧</VButton>
            </VSpace>
            <VSpace
              class="mt-4"
              align="stretch"
              block
              direction="column"
              spacing="xs"
            >
              <div class="bg-surface-subtle rounded-sm p-2 text-sm">
                纵向条目一
              </div>
              <div class="bg-surface-subtle rounded-sm p-2 text-sm">
                纵向条目二
              </div>
            </VSpace>
            <VScrollArea
              class="border-border rounded-base mt-4 border"
              viewport-class="max-h-36"
            >
              <div class="divide-border divide-y">
                <div
                  v-for="index in 12"
                  :key="index"
                  class="text-foreground-secondary px-3 py-2 text-sm"
                >
                  第 {{ index }} 条可滚动内容
                </div>
              </div>
            </VScrollArea>
          </VCard>

          <VCard class="xl:col-span-2" title="数据表格">
            <div class="rounded-base border-border overflow-hidden border">
              <VTable :columns="demoColumns" :data="demoPosts" row-key="id" />
            </div>
            <template #footer>
              <VPagination
                v-model:page="page"
                v-model:size="pageSize"
                :size-options="[10, 20, 50]"
                :total="128"
              />
            </template>
          </VCard>

          <VCard class="xl:col-span-2" title="列表条目">
            <div class="rounded-base border-border overflow-hidden border">
              <VEntityContainer>
                <VEntity
                  v-for="item in demoEntities"
                  :key="item.id"
                  :is-selected="item.selected"
                >
                  <template #checkbox>
                    <input
                      :aria-label="`选择 ${item.title}`"
                      :checked="item.selected"
                      class="accent-primary size-4"
                      type="checkbox"
                    />
                  </template>
                  <template #start>
                    <VAvatar :alt="item.title" circle size="sm" />
                    <VEntityField
                      :description="item.description"
                      :max-width="240"
                      :title="item.title"
                    >
                      <template #title>
                        <div class="inline-flex min-w-0 items-center gap-2">
                          <span
                            class="text-foreground truncate text-sm font-medium"
                          >
                            {{ item.title }}
                          </span>
                          <VTag size="sm" color="neutral">
                            {{ item.tag }}
                          </VTag>
                        </div>
                      </template>
                    </VEntityField>
                  </template>
                  <template #end>
                    <VStatusDot :color="item.color" :text="item.statusText" />
                    <span
                      class="text-foreground-muted hidden text-xs md:inline!"
                    >
                      刚刚更新
                    </span>
                  </template>
                  <template #dropdownItems>
                    <VDropdownItem>编辑</VDropdownItem>
                    <VDropdownItem>预览</VDropdownItem>
                    <VDropdownDivider />
                    <VDropdownItem color="danger">
                      <template #prefix-icon>
                        <IconDeleteBin />
                      </template>
                      移入回收站
                    </VDropdownItem>
                  </template>
                </VEntity>
              </VEntityContainer>
            </div>
          </VCard>

          <VCard class="xl:col-span-2" title="手风琴">
            <VAccordion
              collapsible
              default-value="general"
              type="single"
              variant="separated"
            >
              <VAccordionItem title="通用设置" value="general">
                <p class="text-foreground-secondary text-sm">
                  在这里配置站点名称、语言和时区。
                </p>
              </VAccordionItem>
              <VAccordionItem title="发布设置" value="publishing">
                <p class="text-foreground-secondary text-sm">
                  在这里配置默认可见性、摘要和定时发布。
                </p>
              </VAccordionItem>
              <VAccordionItem title="高级设置" value="advanced">
                <p class="text-foreground-secondary text-sm">
                  在这里配置缓存、索引和实验性选项。
                </p>
              </VAccordionItem>
            </VAccordion>
          </VCard>

          <VCard class="xl:col-span-2" title="浮层与对话框">
            <div class="flex flex-wrap items-center gap-2">
              <VTooltipComponent placement="top">
                <VButton>悬停提示</VButton>
                <template #popper> 保存后会立即应用到当前站点。 </template>
              </VTooltipComponent>
              <VDropdown class="inline-flex">
                <VButton>
                  <template #icon>
                    <IconMore />
                  </template>
                  下拉菜单
                </VButton>
                <template #popper>
                  <VDropdownItem selected>已发布</VDropdownItem>
                  <VDropdownItem>
                    <template #prefix-icon>
                      <IconExternalLinkLine />
                    </template>
                    打开前台页面
                  </VDropdownItem>
                  <VDropdownDivider />
                  <VDropdownItem color="danger">移入回收站</VDropdownItem>
                </template>
              </VDropdown>
              <VPopover placement="bottom-start">
                <VButton>弹出面板</VButton>
                <template #content="{ close }">
                  <div class="w-72 space-y-3 p-2">
                    <label
                      class="block text-sm font-medium"
                      for="playground-popover-name"
                    >
                      显示名称
                    </label>
                    <input
                      id="playground-popover-name"
                      v-model="popoverName"
                      class="rounded-base border-input bg-surface text-foreground focus:border-ring focus:ring-ring/30 h-[var(--ui-control-height-md)] w-full border px-[var(--ui-control-padding-x-md)] text-[length:var(--ui-control-font-size-md)] leading-[var(--ui-control-line-height-md)] outline-hidden focus:ring-2"
                      type="text"
                    />
                    <div class="flex justify-end gap-2">
                      <VButton size="sm" @click="close">取消</VButton>
                      <VButton size="sm" color="primary" @click="close">
                        保存
                      </VButton>
                    </div>
                  </div>
                </template>
              </VPopover>
              <VButton @click="modalVisible = true">打开模态框</VButton>
              <VButton @click="drawerVisible = true">打开抽屉</VButton>
              <VButton @click="dialogVisible = true">打开确认框</VButton>
            </div>
            <div
              class="border-border mt-4 flex flex-wrap items-center gap-2 border-t pt-4"
            >
              <VButton size="sm" @click="notify('success')">成功提示</VButton>
              <VButton size="sm" @click="notify('info')">信息提示</VButton>
              <VButton size="sm" @click="notify('warning')">警告提示</VButton>
              <VButton size="sm" @click="notify('error')">错误提示</VButton>
            </div>
          </VCard>

          <VCard class="xl:col-span-2" title="日期与筛选">
            <div class="flex flex-wrap items-start gap-4">
              <div class="w-64">
                <VDatePickerDropdown
                  v-model="date"
                  default-picker-value="2026-11-01"
                  locale="zh-CN"
                >
                  <template #trigger="{ open }">
                    <button
                      :class="[triggerClass, open ? 'border-ring' : '']"
                      type="button"
                    >
                      <span
                        class="truncate"
                        :class="date ? '' : 'text-foreground-subtle'"
                      >
                        {{ date || "选择日期" }}
                      </span>
                      <IconCalendar
                        class="text-foreground-muted size-4 shrink-0"
                      />
                    </button>
                  </template>
                </VDatePickerDropdown>
              </div>
              <div class="w-72">
                <VDateRangePickerDropdown
                  v-model="dateRange"
                  default-picker-value="2026-11-01"
                  locale="zh-CN"
                >
                  <template #trigger="{ open }">
                    <button
                      :class="[triggerClass, open ? 'border-ring' : '']"
                      type="button"
                    >
                      <span class="truncate">{{ dateRangeLabel }}</span>
                      <IconCalendar
                        class="text-foreground-muted size-4 shrink-0"
                      />
                    </button>
                  </template>
                </VDateRangePickerDropdown>
              </div>
              <VFilterDropdown
                v-model="filterValue"
                label="作者"
                title="按作者筛选"
                :options="authorOptions"
              />
            </div>
            <p class="text-foreground-muted mt-3 text-sm">
              日期：{{ date }} · 范围：{{ dateRangeLabel }} · 作者：{{
                filterValue
              }}
            </p>
          </VCard>

          <VCard class="xl:col-span-2" title="表面">
            <div class="grid gap-3 sm:grid-cols-3">
              <div
                class="rounded-base border-border bg-background text-foreground-secondary border p-3 text-sm"
              >
                页面背景
              </div>
              <div
                class="rounded-base border-border bg-surface text-foreground-secondary border p-3 text-sm"
              >
                表面
              </div>
              <div
                class="rounded-base border-border bg-surface-subtle text-foreground-secondary border p-3 text-sm"
              >
                次级表面
              </div>
              <div
                class="rounded-base border-border bg-surface-hover text-foreground-secondary border p-3 text-sm"
              >
                悬停表面
              </div>
              <div
                class="rounded-base border-border bg-surface-fill text-foreground-secondary border p-3 text-sm"
              >
                悬停强化
              </div>
              <div
                class="rounded-base border-border bg-surface-fill text-foreground-secondary border p-3 text-sm"
              >
                中性填充
              </div>
              <div
                class="rounded-base border-border bg-surface-selected text-foreground-secondary border p-3 text-sm"
              >
                选中表面
              </div>
              <div
                class="rounded-base border-border bg-surface-pressed text-foreground-secondary border p-3 text-sm"
              >
                按压表面
              </div>
              <div
                class="rounded-base border-border bg-inverse text-foreground-inverse border p-3 text-sm"
              >
                反色表面
              </div>
              <div
                class="rounded-base border-border bg-primary text-primary-foreground border p-3 text-sm"
              >
                主色表面
              </div>
            </div>
          </VCard>
        </main>
      </div>
    </div>

    <VModal v-model:visible="modalVisible" title="预览文章" :width="560">
      <div class="space-y-3">
        <h3 class="text-lg font-semibold">Halo 主题开发工作流</h3>
        <p class="text-foreground-secondary text-sm leading-6">
          这是一段用于预览弹窗排版的正文内容，展示标题、正文和操作区在中等宽度下的布局。
        </p>
        <div
          class="rounded-base bg-surface-subtle text-foreground-secondary p-4 text-sm"
        >
          当前预览不会改变文章状态，关闭弹窗后可以继续编辑草稿。
        </div>
      </div>
      <template #footer>
        <VSpace spacing="sm">
          <VButton color="primary" @click="modalVisible = false">
            确认发布
          </VButton>
          <VButton @click="modalVisible = false">关闭</VButton>
        </VSpace>
      </template>
    </VModal>

    <VDrawer
      v-model:visible="drawerVisible"
      description="调整发布选项和展示方式"
      :mount-to-body="false"
      :size="420"
      title="文章设置"
    >
      <div class="space-y-4">
        <p class="text-foreground-secondary text-sm leading-6">
          抽屉适合承载次级任务或上下文操作，不会打断当前的阅读和编辑流程。
        </p>
        <div
          class="rounded-base bg-surface-subtle text-foreground-secondary p-4 text-sm"
        >
          固定头部和底部操作区，正文区域独立滚动，内容再长也不会撑破抽屉。
        </div>
        <div
          v-for="index in 8"
          :key="index"
          class="text-foreground-secondary text-sm"
        >
          第 {{ index }} 条内容，用于演示长列表滚动。
        </div>
      </div>
      <template #footer>
        <VSpace spacing="sm">
          <VButton color="primary" @click="drawerVisible = false">保存</VButton>
          <VButton @click="drawerVisible = false">取消</VButton>
        </VSpace>
      </template>
    </VDrawer>

    <VDialog
      v-model:visible="dialogVisible"
      cancel-text="继续编辑"
      confirm-text="确认发布"
      description="发布后读者将可以在前台访问该内容，你仍然可以随时撤回或更新。"
      title="确认发布当前文章？"
      type="warning"
      :on-cancel="closeDialog"
      :on-confirm="closeDialog"
    />
  </div>
</template>
