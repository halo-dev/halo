import type { SemanticColor } from "../color";

export type TagTheme =
  | "default"
  | "primary"
  | "secondary"
  | "danger"
  | "success"
  | "warning"
  | "info";

export type TagColor = SemanticColor | "default" | "secondary";

export type TagSize = "xs" | "sm" | "md" | "lg" | "xl";

export type TagVariant = "solid" | "outline" | "soft";
