import TiptapHeading, { type HeadingOptions } from "@tiptap/extension-heading";
import { markRaw } from "vue";
import LucideHeading1 from "~icons/lucide/heading-1";
import LucideHeading2 from "~icons/lucide/heading-2";
import LucideHeading3 from "~icons/lucide/heading-3";
import LucideHeading4 from "~icons/lucide/heading-4";
import LucideHeading5 from "~icons/lucide/heading-5";
import LucideHeading6 from "~icons/lucide/heading-6";
import MingcuteParagraphLine from "~icons/mingcute/paragraph-line";
import { CONVERT_TO_KEY } from "@/components/drag/default-drag";
import ToolbarItem from "@/components/toolbar/ToolbarItem.vue";
import ToolbarTextTypeSubItem from "@/components/toolbar/ToolbarTextTypeSubItem.vue";
import { ExtensionParagraph } from "@/extensions/paragraph";
import { defineHaloKeyboardShortcuts } from "@/keyboard-shortcuts";
import { i18n } from "@/locales";
import {
  AttrStep,
  mergeAttributes,
  Plugin,
  PluginKey,
  type Editor,
  type Range,
} from "@/tiptap";
import type { ExtensionOptions } from "@/types";
import { generateAnchorId } from "@/utils";

export type ExtensionHeadingOptions = ExtensionOptions & HeadingOptions;

export const ExtensionHeading = TiptapHeading.extend<ExtensionHeadingOptions>({
  haloEditorIndentation: {
    legacyLineIndent: true,
  },

  addHaloEditorMetadata() {
    return {
      ai: {
        description:
          "A section heading whose level communicates document hierarchy.",
        exposure: "recommended",
        useWhen: ["Introducing a titled section or subsection."],
        avoidWhen: ["Styling ordinary body text without creating a section."],
        contentGuidelines: [
          "Keep heading levels hierarchical and avoid skipping levels without a structural reason.",
          "Keep the heading text concise.",
        ],
        attributeGuidance: {
          level: {
            description: "Heading level rendered as h1 through h6.",
            allowedValues: this.options.levels,
          },
          id: {
            description:
              "Editor-managed anchor identifier regenerated from the heading text.",
            format: "HTML id",
            omitWhen: [
              "Generating or editing article content; the editor maintains this value.",
            ],
          },
        },
        generation: {
          mode: "direct-html",
        },
        examples: [
          "<h1>Guide</h1>",
          "<h2>Installation</h2>",
          "<h3>Configuration options</h3>",
        ],
      },
    };
  },

  renderHTML({ node, HTMLAttributes }) {
    const hasLevel = this.options.levels.includes(node.attrs.level);
    const level = hasLevel ? node.attrs.level : this.options.levels[0];
    return [
      `h${level}`,
      mergeAttributes(this.options.HTMLAttributes, HTMLAttributes),
      0,
    ];
  },

  addKeyboardShortcuts() {
    return defineHaloKeyboardShortcuts(
      this,
      this.options.levels.map((level) => ({
        id: `editor.structure.heading${level}`,
        keys: [`Mod-Alt-${level}`],
        label: () =>
          i18n.global.t("editor.shortcuts.commands.heading", { level }),
        category: "structure" as const,
        priority: 10 + level * 10,
      }))
    );
  },

  addAttributes() {
    return {
      ...this.parent?.(),
      id: {
        default: null,
      },
    };
  },

  addOptions() {
    return {
      ...this.parent!(),
      getToolbarItems({ editor }: { editor: Editor }) {
        return {
          priority: 30,
          component: markRaw(ToolbarItem),
          props: {
            editor,
            isActive:
              editor.isActive(ExtensionParagraph.name) ||
              editor.isActive(TiptapHeading.name),
            icon: markRaw(getIcon(editor)),
            title: i18n.global.t("editor.common.heading.title"),
          },
          children: [
            {
              priority: 10,
              component: markRaw(ToolbarTextTypeSubItem),
              props: {
                editor,
                isActive: editor.isActive(ExtensionParagraph.name),
                level: 0,
                title: i18n.global.t("editor.common.heading.paragraph"),
                shortcutId: "editor.structure.paragraph",
                action: () => editor.chain().focus().setParagraph().run(),
              },
            },
            {
              priority: 20,
              component: markRaw(ToolbarTextTypeSubItem),
              props: {
                editor,
                isActive: editor.isActive(TiptapHeading.name, { level: 1 }),
                level: 1,
                title: i18n.global.t("editor.common.heading.heading1"),
                shortcutId: "editor.structure.heading1",
                action: () =>
                  editor.chain().focus().toggleHeading({ level: 1 }).run(),
              },
            },
            {
              priority: 30,
              component: markRaw(ToolbarTextTypeSubItem),
              props: {
                editor,
                isActive: editor.isActive(TiptapHeading.name, { level: 2 }),
                level: 2,
                title: i18n.global.t("editor.common.heading.heading2"),
                shortcutId: "editor.structure.heading2",
                action: () =>
                  editor.chain().focus().toggleHeading({ level: 2 }).run(),
              },
            },
            {
              priority: 40,
              component: markRaw(ToolbarTextTypeSubItem),
              props: {
                editor,
                isActive: editor.isActive(TiptapHeading.name, { level: 3 }),
                level: 3,
                title: i18n.global.t("editor.common.heading.heading3"),
                shortcutId: "editor.structure.heading3",
                action: () =>
                  editor.chain().focus().toggleHeading({ level: 3 }).run(),
              },
            },
            {
              priority: 50,
              component: markRaw(ToolbarTextTypeSubItem),
              props: {
                editor,
                isActive: editor.isActive(TiptapHeading.name, { level: 4 }),
                level: 4,
                title: i18n.global.t("editor.common.heading.heading4"),
                shortcutId: "editor.structure.heading4",
                action: () =>
                  editor.chain().focus().toggleHeading({ level: 4 }).run(),
              },
            },
            {
              priority: 60,
              component: markRaw(ToolbarTextTypeSubItem),
              props: {
                editor,
                isActive: editor.isActive(TiptapHeading.name, { level: 5 }),
                level: 5,
                title: i18n.global.t("editor.common.heading.heading5"),
                shortcutId: "editor.structure.heading5",
                action: () =>
                  editor.chain().focus().toggleHeading({ level: 5 }).run(),
              },
            },
            {
              priority: 70,
              component: markRaw(ToolbarTextTypeSubItem),
              props: {
                editor,
                isActive: editor.isActive(TiptapHeading.name, { level: 6 }),
                level: 6,
                title: i18n.global.t("editor.common.heading.heading6"),
                shortcutId: "editor.structure.heading6",
                action: () =>
                  editor.chain().focus().toggleHeading({ level: 6 }).run(),
              },
            },
          ],
        };
      },
      getCommandMenuItems() {
        return [
          {
            priority: 10,
            icon: markRaw(MingcuteParagraphLine),
            title: "editor.common.heading.paragraph",
            keywords: ["paragraph", "text", "putongwenben"],
            shortcutId: "editor.structure.paragraph",
            command: ({ editor, range }: { editor: Editor; range: Range }) => {
              editor.chain().focus().deleteRange(range).setParagraph().run();
            },
          },
          {
            priority: 20,
            icon: markRaw(LucideHeading1),
            title: "editor.common.heading.heading1",
            keywords: ["h1", "heading1", "1", "yijibiaoti"],
            shortcutId: "editor.structure.heading1",
            command: ({ editor, range }: { editor: Editor; range: Range }) => {
              editor
                .chain()
                .focus()
                .deleteRange(range)
                .setNode(TiptapHeading.name, { level: 1 })
                .run();
            },
          },
          {
            priority: 30,
            icon: markRaw(LucideHeading2),
            title: "editor.common.heading.heading2",
            keywords: ["h2", "heading2", "2", "erjibiaoti"],
            shortcutId: "editor.structure.heading2",
            command: ({ editor, range }: { editor: Editor; range: Range }) => {
              editor
                .chain()
                .focus()
                .deleteRange(range)
                .setNode(TiptapHeading.name, { level: 2 })
                .run();
            },
          },
          {
            priority: 40,
            icon: markRaw(LucideHeading3),
            title: "editor.common.heading.heading3",
            keywords: ["h3", "heading3", "3", "sanjibiaoti"],
            shortcutId: "editor.structure.heading3",
            command: ({ editor, range }: { editor: Editor; range: Range }) => {
              editor
                .chain()
                .focus()
                .deleteRange(range)
                .setNode(TiptapHeading.name, { level: 3 })
                .run();
            },
          },
          {
            priority: 50,
            icon: markRaw(LucideHeading4),
            title: "editor.common.heading.heading4",
            keywords: ["h4", "heading4", "4", "sijibiaoti"],
            shortcutId: "editor.structure.heading4",
            command: ({ editor, range }: { editor: Editor; range: Range }) => {
              editor
                .chain()
                .focus()
                .deleteRange(range)
                .setNode(TiptapHeading.name, { level: 4 })
                .run();
            },
          },
          {
            priority: 60,
            icon: markRaw(LucideHeading5),
            title: "editor.common.heading.heading5",
            keywords: ["h5", "heading5", "5", "wujibiaoti"],
            shortcutId: "editor.structure.heading5",
            command: ({ editor, range }: { editor: Editor; range: Range }) => {
              editor
                .chain()
                .focus()
                .deleteRange(range)
                .setNode(TiptapHeading.name, { level: 5 })
                .run();
            },
          },
          {
            priority: 70,
            icon: markRaw(LucideHeading6),
            title: "editor.common.heading.heading6",
            keywords: ["h6", "heading6", "6", "liujibiaoti"],
            shortcutId: "editor.structure.heading6",
            command: ({ editor, range }: { editor: Editor; range: Range }) => {
              editor
                .chain()
                .focus()
                .deleteRange(range)
                .setNode(TiptapHeading.name, { level: 6 })
                .run();
            },
          },
        ];
      },
      getDraggableMenuItems() {
        return {
          extendsKey: CONVERT_TO_KEY,
          children: {
            items: [
              {
                priority: 10,
                key: "paragraph",
                icon: markRaw(MingcuteParagraphLine),
                title: i18n.global.t("editor.common.heading.paragraph"),
                action: ({ editor }: { editor: Editor }) =>
                  editor.chain().focus().setParagraph().run(),
              },
              {
                priority: 20,
                key: "heading-1",
                icon: markRaw(LucideHeading1),
                title: i18n.global.t("editor.common.heading.heading1"),
                action: ({ editor }: { editor: Editor }) =>
                  editor.chain().focus().setHeading({ level: 1 }).run(),
              },
              {
                priority: 30,
                key: "heading-2",
                icon: markRaw(LucideHeading2),
                title: i18n.global.t("editor.common.heading.heading2"),
                action: ({ editor }: { editor: Editor }) =>
                  editor.chain().focus().setHeading({ level: 2 }).run(),
              },
              {
                priority: 40,
                key: "heading-3",
                icon: markRaw(LucideHeading3),
                title: i18n.global.t("editor.common.heading.heading3"),
                action: ({ editor }: { editor: Editor }) =>
                  editor.chain().focus().setHeading({ level: 3 }).run(),
              },
              {
                priority: 50,
                key: "heading-4",
                icon: markRaw(LucideHeading4),
                title: i18n.global.t("editor.common.heading.heading4"),
                action: ({ editor }: { editor: Editor }) =>
                  editor.chain().focus().setHeading({ level: 4 }).run(),
              },
              {
                priority: 60,
                key: "heading-5",
                icon: markRaw(LucideHeading5),
                title: i18n.global.t("editor.common.heading.heading5"),
                action: ({ editor }: { editor: Editor }) =>
                  editor.chain().focus().setHeading({ level: 5 }).run(),
              },
              {
                priority: 70,
                key: "heading-6",
                icon: markRaw(LucideHeading6),
                title: i18n.global.t("editor.common.heading.heading6"),
                action: ({ editor }: { editor: Editor }) =>
                  editor.chain().focus().setHeading({ level: 6 }).run(),
              },
            ],
          },
        };
      },
    };
  },
  addProseMirrorPlugins() {
    let beforeComposition: boolean | undefined = undefined;
    return [
      new Plugin({
        key: new PluginKey("generate-heading-id"),
        appendTransaction: (transactions, _oldState, newState) => {
          const isChangeHeading = transactions.some((transaction) => {
            const composition = this.editor.view.composing;
            if (beforeComposition !== undefined && !composition) {
              beforeComposition = undefined;
              return true;
            }
            if (transaction.docChanged) {
              if (transaction.getMeta("paste")) {
                return true;
              }
              beforeComposition = composition;
              const selection = transaction.selection;
              const { $from } = selection;
              const node = $from.parent;
              return node.type.name === ExtensionHeading.name && !composition;
            }
            return false;
          });
          if (isChangeHeading) {
            const tr = newState.tr;
            const headingIds: string[] = [];
            newState.doc.descendants((node, pos) => {
              if (node.type.name === ExtensionHeading.name) {
                const id = generateAnchorId(node.textContent, headingIds);
                tr.step(new AttrStep(pos, "id", id));
                headingIds.push(id);
              }
            });
            return tr;
          }
          return undefined;
        },
      }),
    ];
  },
});

function getIcon(editor: Editor) {
  if (editor.isActive(ExtensionParagraph.name)) {
    return MingcuteParagraphLine;
  }
  if (editor.isActive(ExtensionHeading.name, { level: 1 })) {
    return LucideHeading1;
  }
  if (editor.isActive(ExtensionHeading.name, { level: 2 })) {
    return LucideHeading2;
  }
  if (editor.isActive(ExtensionHeading.name, { level: 3 })) {
    return LucideHeading3;
  }
  if (editor.isActive(ExtensionHeading.name, { level: 4 })) {
    return LucideHeading4;
  }
  if (editor.isActive(ExtensionHeading.name, { level: 5 })) {
    return LucideHeading5;
  }
  if (editor.isActive(ExtensionHeading.name, { level: 6 })) {
    return LucideHeading6;
  }
  return MingcuteParagraphLine;
}
