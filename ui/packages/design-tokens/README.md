# @halo-dev/design-tokens

Runtime design variables and theme integration for Halo UI. See the [Design Tokens spec](../../docs/design-tokens/README.md) for the full specification.

## Tailwind CSS

The host imports tokens, mappings, and the base layer together:

```css
@import "tailwindcss";
@import "@halo-dev/design-tokens/tokens.css";
@import "@halo-dev/design-tokens/tailwind.css";
@import "@halo-dev/design-tokens/base.css";
```

Plugins only need the mapping; the Halo host injects the variables at runtime:

```css
@import "tailwindcss";
@import "@halo-dev/design-tokens/tailwind.css";
```

After importing, utilities such as `bg-surface`, `text-foreground`, `border-border`, `bg-primary`, and `rounded-base` are available.

`tailwind.css` provides the `dark:` variant, scoped to `[data-theme="dark"]` and its subtree:

```html
<html data-theme="dark">
  ...
</html>
```

## UnoCSS

```ts
import presetHaloDesignTokens from "@halo-dev/design-tokens/unocss";
import { defineConfig, presetWind3 } from "unocss";

export default defineConfig({
  presets: [
    presetWind3({
      dark: {
        dark: '[data-theme="dark"]',
      },
    }),
    presetHaloDesignTokens(),
  ],
});
```

Halo marks themes with `data-theme` rather than the `.dark` class. Pass the `dark` option to `presetWind3` or `presetWind4`; otherwise `dark:` generates a `.dark` selector that never matches.

When using `presetWind4`, switch to the Wind4 theme key mapping with the `preset` option:

```ts
import presetHaloDesignTokens from "@halo-dev/design-tokens/unocss";
import { defineConfig, presetWind4 } from "unocss";

export default defineConfig({
  presets: [
    presetWind4({
      dark: {
        dark: '[data-theme="dark"]',
      },
      preflights: {
        reset: false,
      },
    }),
    presetHaloDesignTokens({ preset: "wind4" }),
  ],
});
```

The Halo host already provides a global reset; disable the UnoCSS reset so plugin styles do not affect the host or other plugins. Both mappings expose the same utility names. `@halo-dev/design-tokens/unocss` only generates utilities and does not re-inject variables already provided by the Halo host.

## Runtime Themes

```ts
document.documentElement.style.setProperty(
  "--ui-color-primary",
  "oklch(0.55 0.15 285)"
);
document.documentElement.style.setProperty(
  "--ui-color-primary-foreground",
  "oklch(0.99 0 0)"
);
document.documentElement.style.setProperty("--ui-radius", "8px");
document.documentElement.dataset.theme = "dark";
```

Base variables are authored in OKLCH; overrides can still use hex, rgb, or any other CSS color format, since variables do not constrain the format. When overriding a status color, also set the matching `-foreground`; otherwise solid buttons and tags may keep an unmatched default foreground.

Utilities recompute derived colors at the use site with `color-mix(in oklab, ...)`, so overrides can be placed on any container. Hand-written CSS that reads `--ui-color-primary-soft` directly is still bound to the precomputed root value. Do not override component-internal variables (such as `--v-card-*`); themes only change semantic tokens.

## Exports

```json
{
  "./tokens.css": "./src/tokens.css",
  "./tailwind.css": "./src/tailwind.css",
  "./base.css": "./src/base.css",
  "./unocss": {
    "types": "./src/unocss.d.mts",
    "import": "./src/unocss.mjs"
  }
}
```

`src/tokens.css` is the single source of variables; `src/tailwind.css` and `src/unocss.mjs` are the two compiler mappings. Their color, spacing, font-size, radius, font, and shadow keys are validated at build time by `src/check-sync.mjs` to prevent drift.
