export interface HaloDesignTokenPresetOptions {
  preset?: "wind3" | "wind4";
}

export interface HaloDesignTokenPreset {
  name: string;
  theme: Record<string, unknown>;
  shortcuts?: Array<[name: string, expansion: string]>;
  preflights?: Array<{ getCSS: () => string }>;
}

export default function presetHaloDesignTokens(
  options?: HaloDesignTokenPresetOptions
): HaloDesignTokenPreset;
