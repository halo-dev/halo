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

`tailwind.css` provides the `dark:` variant, scoped to `[data-theme="dark"]` and its subtree, excluding nested `[data-theme="light"]` subtrees so a light preview inside a dark console stays light:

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

Halo marks the appearance with `data-theme` rather than the `.dark` class. Pass the `dark` option to `presetWind3` or `presetWind4`; otherwise `dark:` generates a `.dark` selector that never matches.

### Theme presets

`data-theme` describes the appearance (`light` or `dark`) and keeps the `dark:` variant working. A theme preset is selected separately with `data-theme-preset`:

```html
<html data-theme="dark" data-theme-preset="catppuccin">
  ...
</html>
```

A preset may override any semantic token, not only colors: radius, typography, shadows, and density tokens are valid targets too. Halo ships the `default`, `catppuccin`, `flexoki`, and `graphite` presets. Graphite follows the shadcn default neutral palette, while Catppuccin maps Latte to the light appearance and Mocha to the dark appearance. Plugins only need to target `data-theme`; the selected preset reaches them through the host variables without changing their `dark:` selectors.

Appearance-specific overrides use `[data-theme-preset="catppuccin"][data-theme="light"]` or `[data-theme-preset="catppuccin"][data-theme="dark"]`; overrides shared by both appearances use `[data-theme-preset="catppuccin"]` alone.

Halo's runtime themes are `UITheme` extension resources, not only CSS files. A theme declares `spec.tokens.shared`, `spec.tokens.light`, and `spec.tokens.dark`; each key must be a semantic `--ui-*` variable. The host resolves Console and User Center defaults separately and injects the surface's default theme and selectable theme fingerprints before the application loads, while each user's appearance and theme choice is shared between Console and User Center in browser `localStorage` (`halo:ui-theme`). Built-in themes are labelled `ui.halo.run/builtin: "true"`; plugins can provide a theme by placing a `UITheme` YAML file under `extensions/`, and Halo adds the `plugin.halo.run/plugin-name` label automatically.

`src/themes/generated.css` is generated from the `UITheme` resources in `application/src/main/resources/extensions/` and provides the fallback and Storybook values. The same `UITheme` resources are what the running Console and User Center consume.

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
  "./tokens.json": "./src/tokens.json",
  "./tailwind.css": "./src/tailwind.css",
  "./base.css": "./src/base.css",
  "./unocss": {
    "types": "./src/unocss.d.mts",
    "import": "./src/unocss.mjs"
  }
}
```

`src/tokens.json` is the single catalog of supported UI theme variables: names, groups, modes, and color-picker types. `application/src/main/resources/extensions/uitheme-*.yaml` is the single source of theme values. `scripts/generate.mjs` validates that both sides agree, rejects theme tokens declared in `tokens.css`, and generates `src/themes/generated.css`; `src/tokens.css` imports that generated file. Run `pnpm -C ui/packages/design-tokens generate` after changing a built-in `UITheme`. `src/tailwind.css` and `src/unocss.mjs` are the two compiler mappings, and `src/check-sync.mjs` validates their color, spacing, font-size, radius, font, and shadow keys against the generated CSS.
