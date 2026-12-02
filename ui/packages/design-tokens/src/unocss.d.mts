export interface HaloDesignTokenPreset {
  name: string;
  theme: Record<string, unknown>;
}

export default function presetHaloDesignTokens(): HaloDesignTokenPreset;
