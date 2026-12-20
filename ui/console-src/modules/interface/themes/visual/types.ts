import type { Block, Template } from "@halo-dev/api-client";

export interface VisualSettings {
  [key: string]: unknown;
}

export interface VisualBlock {
  id: string;
  type: string;
  settings: VisualSettings;
  [key: string]: unknown;
}

export interface VisualSection {
  id: string;
  type: string;
  variant?: string;
  hidden?: boolean;
  settings: VisualSettings;
  blocks: VisualBlock[];
  [key: string]: unknown;
}

export interface VisualDocument {
  schemaVersion: number;
  template: string;
  sections: VisualSection[];
  [key: string]: unknown;
}

export interface VisualField {
  [key: string]: unknown;
}

export interface VisualError {
  status?: number;
  message: string;
}

export interface VisualDocumentState {
  template: Template;
  document: VisualDocument;
  savedSnapshot: string;
  revision: string;
  history: string[];
  historyIndex: number;
  selectedSectionId?: string;
  selectedBlockId?: string;
  loaded: boolean;
  loading: boolean;
  saving: boolean;
  error?: VisualError;
  externalRevision: number;
}

export type VisualBlockDefinition = Block;

export type MobilePanel = "pages" | "preview" | "inspector";

export function asVisualFields(
  fields: Array<{ [key: string]: object }> | undefined
): VisualField[] {
  return (fields || []) as unknown as VisualField[];
}
