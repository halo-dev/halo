import type { SemanticColor } from "../color";

export type StatusDotColor = SemanticColor | "default" | "error";

/**
 * @deprecated Use `StatusDotColor` with the `color` prop instead.
 * Kept for compatibility until 2.31.
 */
export type StatusDotState = "default" | "success" | "warning" | "error";

export type StatusDotSize = "sm" | "md";
