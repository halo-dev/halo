import type { SemanticColor } from "../color";

export type AlertType = "default" | "success" | "info" | "warning" | "error";
export type AlertColor = SemanticColor | "default" | "error";
export type AlertRole = "alert" | "status" | "none";
export type AlertLive = "assertive" | "polite" | "off";
export type AlertVariant = "soft" | "outline";
