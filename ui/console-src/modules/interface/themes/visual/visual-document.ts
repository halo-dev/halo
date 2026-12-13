import type {
  Block,
  Section,
  SectionInstance,
  Template,
} from "@halo-dev/api-client";
import { cloneDeep } from "es-toolkit";
import type {
  VisualBlock,
  VisualDocument,
  VisualField,
  VisualSection,
  VisualSettings,
} from "./types";

function isRecord(value: unknown): value is Record<string, unknown> {
  return value !== null && typeof value === "object" && !Array.isArray(value);
}

export function normalizeDocument(
  raw: unknown,
  templateName: string
): VisualDocument {
  const document = isRecord(raw)
    ? (cloneDeep(raw) as VisualDocument)
    : ({} as VisualDocument);
  document.schemaVersion =
    typeof document.schemaVersion === "number" ? document.schemaVersion : 1;
  document.template = templateName;
  document.sections = Array.isArray(document.sections)
    ? document.sections.filter(isRecord).map(normalizeSection)
    : [];
  return document;
}

function normalizeSection(raw: Record<string, unknown>): VisualSection {
  const section = cloneDeep(raw) as VisualSection;
  section.id = typeof section.id === "string" ? section.id : "";
  section.type = typeof section.type === "string" ? section.type : "";
  section.variant =
    typeof section.variant === "string" ? section.variant : undefined;
  section.hidden = section.hidden === true;
  section.settings = isRecord(section.settings)
    ? cloneDeep(section.settings)
    : {};
  section.blocks = Array.isArray(section.blocks)
    ? section.blocks.filter(isRecord).map(normalizeBlock)
    : [];
  return section;
}

function normalizeBlock(raw: Record<string, unknown>): VisualBlock {
  const block = cloneDeep(raw) as VisualBlock;
  block.id = typeof block.id === "string" ? block.id : "";
  block.type = typeof block.type === "string" ? block.type : "";
  block.settings = isRecord(block.settings) ? cloneDeep(block.settings) : {};
  return block;
}

export function hasVariant(
  field: VisualField,
  variant: string | undefined
): boolean {
  if (!Array.isArray(field.variants)) {
    return true;
  }
  return variant !== undefined && field.variants.includes(variant);
}

export function fieldName(field: VisualField): string | undefined {
  return typeof field.name === "string" && field.name ? field.name : undefined;
}

export function sectionFieldDefaults(
  fields: VisualField[] | undefined,
  variant: string | undefined
): VisualSettings {
  const settings: VisualSettings = {};
  for (const field of fields || []) {
    const name = fieldName(field);
    if (!name || !hasVariant(field, variant) || !("value" in field)) {
      continue;
    }
    settings[name] = cloneDeep(field.value);
  }
  return settings;
}

export function effectiveSectionSettings(
  fields: VisualField[] | undefined,
  settings: VisualSettings,
  variant: string | undefined
): VisualSettings {
  return {
    ...sectionFieldDefaults(fields, variant),
    ...settings,
  };
}

export function sectionVariant(section: Section): string | undefined {
  return section.defaultVariant || section.variants?.[0]?.value;
}

export function newSection(
  definition: Section,
  variant = sectionVariant(definition),
  settings?: VisualSettings,
  blocks?: VisualBlock[]
): VisualSection {
  return {
    id: crypto.randomUUID(),
    type: definition.type,
    variant,
    hidden: false,
    settings: {
      ...sectionFieldDefaults(
        definition.fields as unknown as VisualField[],
        variant
      ),
      ...cloneDeep(settings || {}),
    },
    blocks: blocks || [],
  };
}

export function newBlock(
  definition: Block,
  existingCount: number,
  settings?: VisualSettings,
  variant?: string
): VisualBlock {
  const item =
    definition.defaultItems && definition.defaultItems[existingCount]
      ? (definition.defaultItems[existingCount] as unknown as VisualSettings)
      : undefined;
  const values = { ...(item || {}), ...cloneDeep(settings || {}) };
  delete values.id;
  return {
    id: crypto.randomUUID(),
    type: definition.type,
    settings: {
      ...sectionFieldDefaults(
        definition.fields as unknown as VisualField[],
        variant
      ),
      ...values,
    },
  };
}

export function newSectionsFromPreset(
  instances: SectionInstance[] | undefined,
  definitions: Section[]
): VisualSection[] {
  const definitionMap = new Map(definitions.map((item) => [item.type, item]));
  return (instances || []).map((instance) => {
    const definition = definitionMap.get(instance.type);
    if (!definition) {
      return {
        id: crypto.randomUUID(),
        type: instance.type,
        settings: cloneDeep(
          (instance.settings as VisualSettings | undefined) || {}
        ),
        blocks: (instance.blocks || []).map((item) => ({
          id: crypto.randomUUID(),
          type: item.type,
          settings: cloneDeep(
            (item.settings as VisualSettings | undefined) || {}
          ),
        })),
      };
    }
    const blockCounts = new Map<string, number>();
    const blocks = (instance.blocks || []).map((item) => {
      const blockDefinition = definition.blocks?.find(
        (block) => block.type === item.type
      );
      if (!blockDefinition) {
        return {
          id: crypto.randomUUID(),
          type: item.type,
          settings: cloneDeep(
            (item.settings as VisualSettings | undefined) || {}
          ),
        };
      }
      const existingCount = blockCounts.get(item.type) || 0;
      blockCounts.set(item.type, existingCount + 1);
      return newBlock(
        blockDefinition,
        existingCount,
        item.settings as VisualSettings | undefined,
        instance.variant || sectionVariant(definition)
      );
    });
    return newSection(
      definition,
      instance.variant || sectionVariant(definition),
      instance.settings as VisualSettings | undefined,
      blocks
    );
  });
}

export function allowedSectionDefinitions(
  template: Template,
  sections: Section[]
): Section[] {
  const allowed = template.sections ? new Set(template.sections) : undefined;
  return sections.filter((section) => !allowed || allowed.has(section.type));
}

export function sectionDefinition(
  sections: Section[],
  type: string
): Section | undefined {
  return sections.find((section) => section.type === type);
}

export function countSections(document: VisualDocument, type: string): number {
  return document.sections.filter((section) => section.type === type).length;
}

export function canAddSection(
  document: VisualDocument,
  definition: Section
): boolean {
  return (
    definition.limit === undefined ||
    countSections(document, definition.type) < definition.limit
  );
}

export function countBlocks(section: VisualSection, type: string): number {
  return section.blocks.filter((block) => block.type === type).length;
}

export function canAddBlock(
  section: VisualSection,
  definition: Block
): boolean {
  return (
    definition.limit === undefined ||
    countBlocks(section, definition.type) < definition.limit
  );
}

export function moveItem<T>(
  items: T[],
  index: number,
  offset: number
): boolean {
  return moveItemTo(items, index, index + offset);
}

export function moveItemTo<T>(
  items: T[],
  index: number,
  target: number
): boolean {
  if (
    index < 0 ||
    index >= items.length ||
    target < 0 ||
    target >= items.length ||
    index === target
  ) {
    return false;
  }
  const [item] = items.splice(index, 1);
  items.splice(target, 0, item);
  return true;
}

export function serializeDocument(document: VisualDocument): string {
  return JSON.stringify(document);
}

export function parseSnapshot(snapshot: string): VisualDocument {
  return JSON.parse(snapshot) as VisualDocument;
}
