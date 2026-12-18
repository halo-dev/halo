import type { FormKitSchemaNode } from "@formkit/core";
import type { VisualField, VisualSettings } from "./types";
import { fieldName, hasVariant } from "./visual-document";

export interface VisualFieldGroup {
  id: string;
  label?: string;
  fields: VisualField[];
}

export function groupVisualFields(
  fields: VisualField[] | undefined,
  variant: string | undefined
): VisualFieldGroup[] {
  const groups = new Map<string, VisualFieldGroup>();
  for (const field of fields || []) {
    if (!fieldName(field) || !hasVariant(field, variant)) {
      continue;
    }
    const label = typeof field.group === "string" ? field.group : "";
    const id = label || "__default__";
    const group = groups.get(id) || { id, label, fields: [] };
    group.fields.push(field);
    groups.set(id, group);
  }
  return Array.from(groups.values());
}

export function renderableFields(fields: VisualField[]): FormKitSchemaNode[] {
  return fields.map((field) => {
    const {
      group: _group,
      variants: _variants,
      value: _value,
      ...node
    } = field;
    return node as unknown as FormKitSchemaNode;
  });
}

export function fieldNames(
  fields: VisualField[] | undefined,
  variant: string | undefined
): string[] {
  return (fields || [])
    .filter((field) => hasVariant(field, variant))
    .map(fieldName)
    .filter((name): name is string => !!name);
}

export function pickFieldValues(
  value: Record<string, unknown>,
  names: string[]
): VisualSettings {
  const result: VisualSettings = {};
  for (const name of names) {
    if (name in value) {
      result[name] = value[name];
    }
  }
  return result;
}
