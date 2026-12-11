import type { SettingForm } from "@halo-dev/api-client";
import type { Component } from "vue";
import type { RouteLocationRaw } from "vue-router";
import type { SettingSchemaField } from "../utils/schema";

/**
 * A node of a backend `Setting` form schema. The schema comes from YAML, so it
 * is kept loosely typed and narrowed where it is read.
 */
export type SettingSchemaNode = Record<string, unknown>;

export interface SettingSectionCategory {
  id: string;
  /** i18n key of the navigation group label. */
  label: string;
  priority: number;
}

/**
 * Describes how one section of the system settings page is presented.
 *
 * Most sections are backed by a form group of the `system` Setting
 * (`system-setting.yaml`) and `id` is that group name. The backend schema
 * stays the single source of truth for the fields: editing renders it with
 * FormKit, so fields added to the YAML show up without a UI change. A
 * definition only adjusts the presentation around it.
 *
 * A group without a definition is still rendered, with a generic summary and
 * editor in the `other` category.
 */
export interface SettingSectionDefinition {
  /** Group name in the `system` Setting, or the id of a standalone section. */
  id: string;
  /** i18n key of the title. Defaults to the label of the backend form. */
  title?: string;
  /** Optional i18n key for the shorter title shown in the settings navigation. */
  navTitle?: string;
  icon: Component;
  /** Id of a {@link SettingSectionCategory}. */
  category: string;
  /** Order within the category, ascending. */
  priority: number;
  /** i18n keys of extra search terms. */
  keywords?: string[];
  /** Permissions required to show the section. */
  permissions?: string[];

  /**
   * Read-only view of the saved values, receiving {@link SettingSummaryProps}.
   * Fields that are not listed in `summaryFields` are appended by the generic
   * summary, so fields added to the backend schema stay visible.
   */
  summary?: Component;
  summaryFields?: string[];
  /** Shows `summary` above the editor, fed with the values being edited. */
  livePreview?: boolean;
  /**
   * Adjusts the backend schema for the inline editor, e.g. swapping the input
   * type of a known field. Leave unknown nodes untouched.
   */
  transformSchema?: (schema: SettingSchemaNode[]) => SettingSchemaNode[];
  /**
   * Saves each switch as soon as it is toggled. Only applies while every field
   * of the group is a plain checkbox; otherwise the section falls back to the
   * summary and editor.
   */
  instant?: boolean;
  /** Edits the group on a dedicated page instead of inline. */
  editRoute?: RouteLocationRaw;

  /**
   * Renders a standalone section that is not backed by the `system` Setting.
   * The component receives `section` ({@link SettingSection}).
   */
  component?: Component;
}

export interface SettingSummaryProps {
  data: Record<string, unknown>;
  schema: SettingSchemaNode[];
  /** Renders only the live preview of an editing section. */
  previewOnly?: boolean;
}

/** A section resolved against the backend forms, ready to render. */
export interface SettingSection {
  id: string;
  title: string;
  navTitle?: string;
  icon: Component;
  category: SettingSectionCategory;
  definition?: SettingSectionDefinition;
  /** The backend form, absent for standalone sections. */
  form?: SettingForm;
  /** Inputs of the backend form, empty for standalone sections. */
  fields: SettingSchemaField[];
  /**
   * Texts the page search matches besides the title and the fields: the
   * backend form label and the translated keywords.
   */
  searchTerms: string[];
}
