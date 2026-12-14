import { compile } from "@formkit/core";
import { isPlainObject } from "es-toolkit";
import type { SettingSchemaNode } from "../sections/types";

export interface SettingSchemaField {
  name: string;
  /** The `$formkit` input type. */
  type: string;
  label?: string;
  help?: string;
  node: SettingSchemaNode;
  /** Whether the node is only rendered under an `if` condition. */
  conditional: boolean;
  /** Fields of a `group` input, whose value is a nested object. */
  children: SettingSchemaField[];
}

function toText(value: unknown) {
  return typeof value === "string" && value ? value : undefined;
}

/**
 * Lists the named inputs of a FormKit schema in render order. Layout wrappers
 * (`$el`, `$cmp`) are flattened because their inputs share the parent value.
 */
export function getSchemaFields(schema: unknown): SettingSchemaField[] {
  if (!Array.isArray(schema)) {
    return [];
  }

  return schema.flatMap((item): SettingSchemaField[] => {
    if (!isPlainObject(item)) {
      return [];
    }
    const node = item as SettingSchemaNode;
    const type = toText(node.$formkit);
    const name = toText(node.name);

    if (!type || !name) {
      return getSchemaFields(node.children);
    }

    return [
      {
        name,
        type,
        label: toText(node.label),
        help: toText(node.help),
        node,
        conditional: node.if !== undefined,
        children: type === "group" ? getSchemaFields(node.children) : [],
      },
    ];
  });
}

export function isEmptyValue(value: unknown) {
  return (
    value === undefined ||
    value === null ||
    value === "" ||
    (Array.isArray(value) && value.length === 0)
  );
}

/** The value FormKit would show: the saved one, else the schema default. */
export function getFieldValue(
  field: SettingSchemaField,
  data: Record<string, unknown> | undefined
) {
  const value = data?.[field.name];
  return value === undefined ? field.node.value : value;
}

export interface SettingSchemaOption {
  label: string;
  value: unknown;
}

/** Normalizes the static `options` of a select, radio or checkbox input. */
export function getFieldOptions(
  field: SettingSchemaField
): SettingSchemaOption[] | undefined {
  const { options } = field.node;

  if (Array.isArray(options)) {
    return options.map((option) =>
      isPlainObject(option)
        ? {
            label: String((option as SettingSchemaOption).label ?? ""),
            value: (option as SettingSchemaOption).value,
          }
        : { label: String(option), value: option }
    );
  }

  if (isPlainObject(options)) {
    return Object.entries(options as Record<string, unknown>).map(
      ([value, label]) => ({ label: String(label), value })
    );
  }

  return undefined;
}

export function getOptionLabel(field: SettingSchemaField, value: unknown) {
  return getFieldOptions(field)?.find((option) => option.value === value)
    ?.label;
}

/**
 * Deep-merges edited values into the stored group. A full-group PUT replaces
 * the stored JSON, so keys the form does not render (e.g. `basic.externalUrl`
 * written by the overview page) must be carried over. Arrays and explicit
 * `undefined` values from the patch replace the stored ones.
 */
export function mergeConfig(
  base: Record<string, unknown>,
  patch: Record<string, unknown>
): Record<string, unknown> {
  const result: Record<string, unknown> = { ...base };
  for (const [key, value] of Object.entries(patch)) {
    const current = result[key];
    result[key] =
      isPlainObject(current) && isPlainObject(value)
        ? mergeConfig(
            current as Record<string, unknown>,
            value as Record<string, unknown>
          )
        : value;
  }
  return result;
}

export function countLines(value: unknown) {
  if (typeof value !== "string" || !value.trim()) {
    return 0;
  }
  return value.trimEnd().split("\n").length;
}

/**
 * Evaluates a FormKit `if` expression against the values a summary displays.
 * Returns `undefined` when the expression references fields outside the
 * summary, in which case the saved value decides whether to list the field.
 */
function evaluateCondition(
  field: SettingSchemaField,
  fields: SettingSchemaField[],
  data: Record<string, unknown> | undefined
) {
  const expression = field.node.if;

  if (typeof expression !== "string") {
    return undefined;
  }

  let evaluable = true;

  const valueOf = (name: string) => {
    const target = fields.find(
      (item) => item.name === name || item.node.id === name
    );

    if (!target) {
      if (!data || !(name in data)) {
        evaluable = false;
      }
      return data?.[name];
    }

    return data?.[target.name] === undefined
      ? target.node.value
      : data[target.name];
  };

  try {
    const result = compile(expression).provide((tokens) =>
      Object.fromEntries(
        tokens.map((token) => [
          token,
          token === "get"
            ? () => (name: string) => ({ value: valueOf(name) })
            : () => valueOf(token),
        ])
      )
    )();

    return evaluable ? Boolean(result) : undefined;
  } catch {
    return undefined;
  }
}

/**
 * Fields a summary lists, with the value to show. Conditional fields are only
 * listed when their `if` expression holds or, if it cannot be evaluated,
 * when they hold a value.
 */
export function getSummaryItems(
  fields: SettingSchemaField[],
  data: Record<string, unknown> | undefined,
  exclude: string[] = []
) {
  return fields
    .filter((field) => !exclude.includes(field.name))
    .map((field) => ({ field, value: getFieldValue(field, data) }))
    .filter(({ field, value }) => {
      if (!field.conditional) {
        return true;
      }

      const condition = evaluateCondition(field, fields, data);

      return condition ?? (!isEmptyValue(value) && value !== false);
    });
}
