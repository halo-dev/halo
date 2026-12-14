import type { SettingSchemaNode } from "./types";

// `{name}` or `{name:regex}`, where the regex may contain `{n}` quantifiers.
const TOKEN_PATTERN = /\{(\w+)(?::(?:[^{}]|\{[^{}]*\})*)?\}/g;

export interface PermalinkSegment {
  text: string;
  /** Whether the segment is a `{...}` placeholder. */
  token: boolean;
}

/** Splits a permalink pattern into its plain text and `{...}` placeholders. */
export function splitPermalinkPattern(pattern: string): PermalinkSegment[] {
  const segments: PermalinkSegment[] = [];
  let index = 0;

  for (const match of pattern.matchAll(TOKEN_PATTERN)) {
    const start = match.index ?? index;

    if (start > index) {
      segments.push({ text: pattern.slice(index, start), token: false });
    }

    segments.push({ text: match[0], token: true });
    index = start + match[0].length;
  }

  if (index < pattern.length) {
    segments.push({ text: pattern.slice(index), token: false });
  }

  return segments;
}

/** Renders a post permalink pattern with sample values. */
export function renderPermalinkExample(pattern: string, date = new Date()) {
  const pad = (value: number) => String(value).padStart(2, "0");
  const samples: Record<string, string> = {
    year: String(date.getFullYear()),
    month: pad(date.getMonth() + 1),
    day: pad(date.getDate()),
    slug: "hello-halo",
    name: "5152aea5-c2e8-4717-8bba-2263d46e19d5",
    categorySlug: "default",
  };
  return pattern.replace(
    TOKEN_PATTERN,
    (token, name: string) => samples[name] ?? token
  );
}

/**
 * Presents the post permalink select as radio cards, each with a sample URL,
 * so the patterns do not have to be read as templates.
 */
export function transformRouteRulesSchema(
  schema: SettingSchemaNode[]
): SettingSchemaNode[] {
  return schema.map((node) => {
    if (
      node.name !== "post" ||
      node.$formkit !== "select" ||
      !Array.isArray(node.options)
    ) {
      return node;
    }
    return {
      ...node,
      $formkit: "radio",
      options: (node.options as SettingSchemaNode[]).map((option) => ({
        ...option,
        help:
          typeof option.value === "string"
            ? renderPermalinkExample(option.value)
            : undefined,
      })),
      // Schema strings starting with `$` are expressions, so resets use the
      // object form.
      classes: {
        fieldset: { $reset: true },
        legend: {
          $reset: true,
          "mb-2 block text-sm font-medium text-foreground-secondary": true,
        },
        options: "grid gap-2 sm:grid-cols-2 lg:max-w-3xl",
        option:
          "rounded-base min-w-0 border border-border px-3 py-2 transition-colors hover:border-border-strong has-[:checked]:border-primary has-[:checked]:bg-primary-soft",
        wrapper: "flex items-center cursor-pointer",
        label: "min-w-0 break-all font-mono text-sm text-foreground",
        optionHelp:
          "mt-0.5 truncate pl-6 font-mono text-xs text-foreground-muted",
      },
    };
  });
}
