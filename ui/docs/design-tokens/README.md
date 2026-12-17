# Design Tokens

Halo UI design variables are provided by `@halo-dev/design-tokens`. Console, User Center, the editor, and plugins share the same semantic tokens. Components do not use color literals directly; the interface style can be adjusted by overriding CSS variables.

## Layers

Design variables are divided into three layers by responsibility. Components only consume the second and third layers:

| Layer | Example | Consumer |
| --- | --- | --- |
| Base variables | `--ui-color-primary`, `--ui-radius`, `--ui-font-sans` | Theme definitions |
| Semantic utilities | `bg-surface`, `text-foreground`, `border-border`, `bg-primary` | Components and pages |
| Component state | `--v-card-border-color`, `--status-dot-color` | Component internals |

Component state variables may only reference semantic tokens; themes should not override component-internal variables.

## Colors

The shared prefix is fixed to `--ui-*`; colors all use `--ui-color-*`.

### Surfaces and text

| Tailwind | CSS variable | Purpose |
| --- | --- | --- |
| `bg-background` | `--ui-color-background` | Page background |
| `bg-surface` | `--ui-color-surface` | Card, popover, and input surfaces |
| `bg-surface-subtle` | `--ui-color-surface-subtle` | Static secondary surfaces and raised surface backgrounds |
| `bg-surface-muted` | `--ui-color-surface-muted` | Static muted layers: icon tiles, code block headers, segmented tracks |
| `bg-surface-hover` | `--ui-color-surface-hover` | Transient hover: `--ui-color-mix` at 3% (light) / 4% (dark) |
| `bg-surface-selected` | `--ui-color-surface-selected` | Persistent selected/current states: `--ui-color-mix` at 5% (light) / 6% (dark) |
| `bg-surface-pressed` | `--ui-color-surface-pressed` | Pressed states: `--ui-color-mix` at 7% (light) / 8% (dark) |
| `bg-surface-fill` | `--ui-color-surface-fill` | Non-interactive neutral fills: count badges, switch tracks, indicator dots |
| `bg-surface-elevated` | `--ui-color-surface-elevated` | Modal, Dialog, Drawer, Popover and other floating surfaces |
| `bg-overlay` | `--ui-color-overlay` | Modal backdrop |
| `bg-scrim` / `bg-scrim-strong` | `--ui-color-scrim` / `--ui-color-scrim-strong` | Dark overlay on images and videos |
| `bg-inverse` | `--ui-color-inverse` | Inverse surface |
| `text-foreground` | `--ui-color-foreground` | Body text |
| `text-foreground-secondary` | `--ui-color-foreground-secondary` | Secondary text |
| `text-foreground-muted` | `--ui-color-foreground-muted` | Supporting text |
| `text-foreground-subtle` | `--ui-color-foreground-subtle` | Icons, decoration, and disabled states; not for body text or placeholders |
| `text-foreground-inverse` | `--ui-color-foreground-inverse` | Text on inverse surfaces |

Use `text-foreground-muted` for placeholders; do not use `text-foreground-subtle` for text that needs to be read.

### Neutral colors

Neutral colors are derived from `--ui-neutral-hue` and `--ui-neutral-chroma`. The default is a crisp low-chroma cool neutral set (hue `255`, chroma multiplier `1`). background, surface, foreground, border, input, inverse, and the semantic `neutral` color are all computed from these two variables, so overriding them adjusts the overall warm/cool tendency:

```css
[data-theme="dark"] {
  --ui-neutral-hue: 250;
  --ui-neutral-chroma: 0.8;
}
```

Pure white, pure black, the white surface of `surface` / `surface-elevated`, overlays, and code block colors do not participate in neutral derivation. The `default` theme uses this neutral set; theme presets such as `catppuccin` override the resulting semantic tokens directly instead of changing these two variables.

### Borders and focus

| Tailwind | CSS variable | Purpose |
| --- | --- | --- |
| `border-border` | `--ui-color-border` | Decorative dividers |
| `border-border-strong` | `--ui-color-border-strong` | Stronger decorative borders |
| `border-input` | `--ui-color-input` | Interactive borders for inputs, buttons, and similar controls |
| `ring-ring` | `--ui-color-ring` | Keyboard focus ring |

`border` is only for visual separation and does not carry component identity. Interactive control borders use `border-input`, slightly differentiated from general dividers; keyboard focus is provided by `ring-ring`. `--ui-color-ring` follows `--ui-color-primary`, so changing the primary color updates all focus rings and focused input borders consistently; themes that need higher contrast can override it separately.

### Status colors

Status colors include `primary`, `neutral`, `danger`, `success`, `warning`, and `info`. Each status color has the following capabilities:

| Suffix | Purpose |
| --- | --- |
| No suffix | Solid fill |
| `-foreground` | Text and icons on the solid fill |
| `-soft` | Translucent light background that can be layered on any surface |
| `-strong` | Text, links, and icons on light backgrounds |
| `-hover` / `-active` | Hover and pressed states |

Example: `bg-primary` with `text-primary-foreground`; `bg-primary-soft` with `text-primary-strong`. In the light theme, `primary` uses Halo green `oklch(0.7603 0.1288 167.1)` (about `#4ccba0`) with a white foreground; the dark theme uses bright mint green with a dark foreground. The light brand pairing is a design decision; the white foreground has contrast below AA; themes requiring AA should override `primary` with a darker value.

`secondary` is no longer a second brand color; `secondary` on both `VButton` and `VTag` maps to `neutral`. Both remain only as 2.28 compatibility aliases and are planned for removal in 2.31; new code should use `neutral` for secondary or neutral actions.

Foreground colors such as `--ui-color-primary-foreground` use explicit values and do not rely on `contrast-color()`. This keeps the same theme consistent across browsers and allows themes to keep a fine-tuned foreground.

When a theme overrides a status color, it must provide the foreground as a pair. The playground computes a foreground automatically when the base color changes; the default Halo preset always uses a white foreground; automatic computation is only for temporary adjustments. Exported CSS includes `-foreground` as well.

### Color format

Base theme colors are written in OKLCH in the built-in `UITheme` resources; `themes/generated.css` contains the generated fallback for the default light/dark colors, shadows, and the other built-in presets. For example, the default light theme `primary` is `oklch(0.7603 0.1288 167.1)`. OKLCH's L/C/H is better for theme fine-tuning and keeps the same hue and chroma across light and dark modes.

Theme overrides may still use hex, rgb, or other CSS colors; the variables themselves do not restrict the format. Derived colors consistently use `color-mix(in oklab, ...)`; do not change them to `oklch` mixing; OKLab's rectangular-coordinate interpolation is more stable. Overlay and scrim use OKLCH with transparency; shadows still use sRGB composite values because they are not part of the palette.

### Removed compatibility palettes

The 2.28 development cycle briefly shipped themed `gray`, `green`, `red`, `orange`, `yellow`, `sky`, `blue`, and `teal` aliases. They were never released: first-party code did not use them, `orange-*` was a literal duplicate of `yellow-*`, and the layer only covered a small part of Tailwind's static palette. They are removed without an opt-in replacement. Utilities such as `bg-gray-100` now fall back to Tailwind's built-in static palette, exactly as they did in 2.27; use semantic utilities (`bg-surface-muted`, `text-foreground-secondary`, `bg-primary-soft`, …) for anything that should follow the theme.

## Radius, fonts, and shadows

| Tailwind | CSS variable | Description |
| --- | --- | --- |
| `rounded-base` | `--ui-radius` | Base radius that controls the overall interface density |
| `rounded-xs` to `rounded-3xl` | `--ui-radius-*` | Derived from the base radius with fixed ratios |
| `font-sans` | `--ui-font-sans` | Sans-serif font |
| `font-mono` | `--ui-font-mono` | Monospace font |
| `shadow-xs` to `shadow-2xl` | `--ui-shadow-*` | Shadow levels |
| `shadow-up` | `--ui-shadow-up` | Upward shadow for bottom bars and similar elements |

Default shadow values live alongside the light/dark color values in the built-in `UITheme`, so a preset can override elevation with the same selector rules. `tokens.css` keeps only theme-independent scales.

`rounded-base` is the default 6px corner. At that base the scale is `xs 2px`, `sm 4px`, `md 6px`, `lg 8px`, `xl 12px`, `2xl 16px`, `3xl 24px`. The steps are ratios of the base, so a base that is not divisible by 3 produces fractional values: an 8px base yields `sm 5.33px` and `lg 10.67px`. Use a base divisible by 3 when integer steps are required.

## Scrollbars

Native scrollbars are only styled on platforms that reserve a classic scrollbar gutter. Platforms using overlay scrollbars, such as macOS with the default automatic setting, keep the system auto-hide behavior; applying a custom scrollbar color or WebKit scrollbar style would force the scrollbar to stay visible.

`VScrollArea` and custom native scrollbars share the same tokens:

| Variable | Purpose |
| --- | --- |
| `--ui-scrollbar-size` | Scrollbar width and height; defaults to `10px` |
| `--ui-scrollbar-thumb` | Default thumb color, mixed at 60% opacity |
| `--ui-scrollbar-thumb-hover` | Hover thumb color, mixed at 70% opacity |

The page scrollbar uses the native implementation; Halo does not initialize OverlayScrollbars on the body. On platforms with classic scrollbars, the page reserves a stable gutter so pages do not shift when content starts or stops overflowing.

## Sizes and spacing

Control sizes use the same five-step scale as Nuxt UI, with `md` as the default. Buttons, inputs, and selects keep the same height at the same step, avoiding 2-4px misalignment when placed side by side.

| Step | Control height | Horizontal padding | Content gap | Font size / line height | Icon |
| --- | --- | --- | --- | --- | --- |
| `xs` | `24px` | `8px` | `4px` | `12px / 16px` | `16px` |
| `sm` | `28px` | `10px` | `6px` | `12px / 16px` | `16px` |
| `md` | `32px` | `10px` | `6px` | `14px / 20px` | `20px` |
| `lg` | `36px` | `12px` | `8px` | `14px / 20px` | `20px` |
| `xl` | `40px` | `12px` | `8px` | `16px / 24px` | `24px` |

Tab bars and segmented controls both occupy the control height plus `4px` at every step, whatever the variant. The `default` and `pills` tab items fill that height; the `outline` variant and the segmented control inset a smaller pill inside their track on all four sides. Keep the box rule when adding a variant or a new size, otherwise the bar stops lining up with buttons and with each other.

Corresponding variables:

| Variable group | Example |
| --- | --- |
| Height | `--ui-control-height-xs` to `--ui-control-height-xl` |
| Horizontal padding | `--ui-control-padding-x-xs` to `--ui-control-padding-x-xl` |
| Content gap | `--ui-control-gap-xs` to `--ui-control-gap-xl` |
| Font size | `--ui-control-font-size-xs` to `--ui-control-font-size-xl` |
| Line height | `--ui-control-line-height-xs` to `--ui-control-line-height-xl` |
| Icon | `--ui-control-icon-size-xs` to `--ui-control-icon-size-xl` |

Tags use a more compact separate scale, with `md` as the default:

| Step | Tag height | Horizontal padding | Font size / line height |
| --- | --- | --- | --- |
| `xs` | `16px` | `4px` | `8px / 12px` |
| `sm` | `20px` | `6px` | `10px / 12px` |
| `md` | `24px` | `8px` | `12px / 16px` |
| `lg` | `28px` | `8px` | `14px / 20px` |
| `xl` | `32px` | `10px` | `16px / 24px` |

Tag variables use `--ui-tag-height-*`, `--ui-tag-padding-x-*`, `--ui-tag-gap-*`, `--ui-tag-font-size-*`, `--ui-tag-line-height-*`, and `--ui-tag-icon-size-*`.

Page layout spacing continues to use Tailwind's default 4px scale (`1 = 4px`, `2 = 8px`, `3 = 12px`, `4 = 16px`, `6 = 24px`, `8 = 32px`). Do not hard-code control-size-related values such as `h-9` or `px-3` inside components; reference the variables above. Plugins can use CSS variables directly or arbitrary values in Tailwind:

```html
<button
  class="h-control-md px-control-x-md text-control-md"
>
  Save
</button>
```

`tailwind.css` and the UnoCSS preset expose the same size utility names: controls use `h-control-{size}`, `px-control-x-{size}`, and `text-control-{size}`; tags use `h-tag-{size}`, `px-tag-x-{size}`, and `text-tag-{size}`. Font-size utilities include the corresponding line height, so plugins do not need to write `leading-*` separately.

Content gaps and page padding have utilities too: `gap-control-gap-{size}` for controls, `gap-tag-gap-{size}` for tags, and `px-page-inline` / `py-page-block` for page shells. The page utilities follow the responsive token, so a single class works for both compact and regular breakpoints.

Disabled controls use `disabled:opacity-disabled` (`0.5` by default) instead of ad-hoc `opacity-40` to `opacity-70` values, so a theme can tune the whole disabled state through `--ui-opacity-disabled`.

To adjust the overall density, override the variables for the relevant step; if only the height changes, check whether the font size and line height still work together.

## Tailwind CSS

Import Tailwind first in the style entry, then the tokens:

```css
@import "tailwindcss";
@import "@halo-dev/design-tokens/tokens.css";
@import "@halo-dev/design-tokens/tailwind.css";
@import "@halo-dev/design-tokens/base.css";
```

`tokens.css` imports `themes/generated.css` (generated from the built-in `UITheme` resources), declares structural variables, and is imported by the host; `tailwind.css` provides Tailwind mappings and the `dark:` variant; `base.css` provides the shared base layer and base animations. Plugins only import `tailwind.css`; variables are injected by the host; standalone environments need to import `tokens.css` and `base.css` as well.

`@theme inline` expands status colors into `color-mix(...)` at the use site, so after overriding `--ui-color-primary` at runtime, `bg-primary-soft` and `text-primary-strong` also change without a rebuild.

## UnoCSS

Plugins using UnoCSS should import the preset:

```ts
import { defineConfig, presetWind3 } from "unocss";
import presetHaloDesignTokens from "@halo-dev/design-tokens/unocss";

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

Halo marks the appearance with `data-theme`, not the `.dark` class. Pass the `dark` option to `presetWind3` or `presetWind4`; otherwise `dark:` utilities generate `.dark` selectors and do not work.

When using `presetWind4`, switch to the Wind4 theme key mapping with the `preset` option:

```ts
import { defineConfig, presetWind4 } from "unocss";
import presetHaloDesignTokens from "@halo-dev/design-tokens/unocss";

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

The Halo host already provides a global reset; disable the UnoCSS reset so plugin styles do not affect the host or other plugins. Both mappings expose the same utility names. The host has already injected the variables; the preset only generates utility classes and does not redeclare the variables.

## Runtime themes

Console and User Center themes are distributed as `UITheme` extension resources. The host resolves each surface's site-level defaults and injects their semantic variables and selectable theme fingerprints into the HTML before the application bundle loads. User appearance and theme choices are unified across Console and User Center and stored locally in the browser (`halo:ui-theme` in `localStorage`) together with a token snapshot cache, avoiding a flash of the wrong appearance while keeping preferences scoped to each device.

The built-in themes live in `application/src/main/resources/extensions/uitheme-*.yaml` and are the runtime source of truth. `ui/packages/design-tokens/src/tokens.json` is the single catalog of supported variables, and `scripts/generate.mjs` generates the fallback CSS used by Storybook from the same YAML files. Run `pnpm -C ui/packages/design-tokens generate` after changing a built-in theme; the build fails if the generated CSS or catalog is out of sync.

```yaml
apiVersion: ui.halo.run/v1alpha1
kind: UITheme
metadata:
  name: my-theme
spec:
  displayName: My theme
  formatVersion: 1
  userSelectable: true
  tokens:
    shared:
      --ui-radius: 8px
    light:
      --ui-color-primary: oklch(0.55 0.15 285)
      --ui-color-primary-foreground: oklch(1 0 0)
    dark:
      --ui-color-primary: oklch(0.78 0.12 290)
      --ui-color-primary-foreground: oklch(0.2 0.03 285)
```

`tokens.shared` applies to both appearances; `tokens.light` and `tokens.dark` are merged on top. Only semantic `--ui-*` variables are accepted. Values are limited to 1024 characters and cannot contain `url(`, semicolons, braces, angle brackets, or backslashes. Themes that override a status color must also provide its matching `-foreground`.

Administrators configure Console and User Center independently in **System settings → Console theme**. Each surface has a default appearance (`auto`, `light`, or `dark`) and separate light and dark themes. Two switches control whether users may switch the appearance and whether they may switch themes. When theme switching is disabled, perhaps to enforce a brand theme, user theme preferences are ignored. A fixed appearance set by an administrator also overrides the user's appearance preference.

Users can choose the appearance and theme from the profile menu. Their selection is saved locally in browser storage (`localStorage`) so it stays synchronized between Console and User Center (including across open tabs) while allowing different devices to keep their own preferences. A theme with `spec.userSelectable: false` is available to administrators but hidden from users; if such a theme is stored locally, it is omitted from `themeVersions` and the UI falls back to the surface's configured default.

Plugins provide themes by adding a `UITheme` YAML file under their `extensions/` resource directory. Halo's normal plugin extension loader stores it with the `plugin.halo.run/plugin-name` label, and the Console theme list shows the providing plugin. The editor keeps built-in and plugin theme definitions unchanged and stores customizations as a separate override; copying one creates an editable custom theme. Built-in themes carry `ui.halo.run/builtin: "true"`.

Themes only override semantic variables. Utilities recompute derived colors at the use site, so overrides can be placed on any container:

```css
.theme-violet {
  --ui-color-primary: #7c5cff;
}

:root {
  --ui-radius: 8px;
}
```

```ts
document.documentElement.dataset.theme = "dark";
```

`data-theme` describes the appearance (`light` or `dark`) and keeps the `dark:` variant working. A theme preset is selected separately with `data-theme-preset`:

```html
<html data-theme="dark" data-theme-preset="catppuccin">
  ...
</html>
```

A preset may override any semantic token, not only colors: radius, typography, shadows, and density tokens are valid targets too. Halo ships the `default`, `catppuccin`, `flexoki`, and `graphite` presets. Graphite follows the shadcn default neutral palette, while Catppuccin maps Latte to the light appearance and Mocha to the dark appearance. Plugins only need to target `data-theme`; the selected preset reaches them through the host variables without changing their `dark:` selectors.

Appearance-specific overrides use `[data-theme-preset="catppuccin"][data-theme="light"]` or `[data-theme-preset="catppuccin"][data-theme="dark"]`; overrides shared by both appearances use `[data-theme-preset="catppuccin"]` alone.

Hand-written CSS that directly reads derived variables such as `--ui-color-primary-soft` is still limited by the precomputed value at the root scope; components prefer Tailwind utilities, and when hand-writing CSS, use `color-mix(...)` directly.

Radius steps are computed where `--ui-radius` is declared. Override `--ui-radius` on `:root` to rescale the whole set. A nested scope that only sets `--ui-radius` changes `rounded-base` but keeps the inherited `rounded-sm`/`md`/`lg` values; to rescale inside a nested scope, redeclare the derived radius variables there as well.

Halo ships both appearances and the `default` / `catppuccin` / `flexoki` / `graphite` themes. Users can switch the appearance and theme from the profile menu in Console and User Center when the administrator allows it. Plugins only need to target `data-theme`; the selected theme reaches them through the host variables.

Nested theme scopes also work; for example, the Storybook playground only sets `data-theme` on the preview container and does not affect the host page. Token variables follow the nearest scope. The `dark:` variant excludes a nested light subtree, so a light preview inside a dark console does not inherit `dark:` utilities; the opposite direction (a dark preview inside a light console) keeps the token values but does not re-enable `dark:` utilities inside that island.

## Component conventions

- Component styles only use semantic tokens or component state variables; do not add new color literals.
- Filled components such as solid buttons and tags must explicitly pair with `*-foreground`.
- Colored text on light backgrounds uses `*-strong`; do not use low-contrast `*-500` colors.
- Structural tokens such as `border-*` and `foreground-*` describe dividers and text; never use them as interaction-state fills.
- Transient highlights use `surface-hover`, persistent selection uses `surface-selected`, and pointer presses use `surface-pressed`. Keep these roles separate: never express hover with `surface-muted` or a structural token.
- `surface-muted` and `surface-subtle` describe static layers; use `surface-fill` for neutral fills such as badges, switch tracks, and indicator dots.
- The three interaction tokens are alpha layers derived from `--ui-color-mix` at 3% / 5% / 7% in light mode and 4% / 6% / 8% in dark mode. They composite with any static surface, follow the current appearance, and are intentionally not part of the UITheme YAML or token editor; tune `surface-subtle` / `surface-muted` / `surface-fill` instead when a theme needs a different static surface palette.
- Open or expanded trigger buttons are persistent states and use `surface-selected`; disclosure containers such as accordion items may keep `surface-subtle` so the expanded panel stays visually stable.
- `surface-pressed` always means pressed, never selected or current; persistent selection uses `surface-selected`.
- Colored selection uses one alpha scale instead of ad-hoc tints: `bg-primary/10` for keyboard highlight, `bg-primary/20` for selected, and `bg-primary/30` only as a hover boost on an already selected control.
- A selected control keeps its selected fill on hover.
- Neutral pressed surfaces use `surface-pressed`; do not add stronger hover or pressed variants. Increase the alpha layer only if a real contrast measurement proves that the standard step is insufficient.
- Interactive borders use `border-input`; keyboard focus uses `ring-ring` and `ring-offset-surface`; `ring-ring` defaults to `primary`, and themes can override `--ui-color-ring` for higher-contrast adaptation.
- Radius consistently uses `rounded-base` / `rounded-*`; do not hard-code pixel values.
- Control sizes consistently use the five steps `xs` / `sm` / `md` / `lg` / `xl` and reference `--ui-control-*` variables; tags reference `--ui-tag-*` variables.
- Component-internal variables are named `--v-*` and only handle component state; they are not a theme API.
- `bg-white` in existing pages should be migrated to `bg-surface`; exceptions are controls such as switch thumbs that intentionally stay white; image and video overlays use `bg-scrim`.
- Tag background colors come from user content; the foreground is computed by the WCAG contrast utility in `utils/color.ts` (supports hex and opaque `oklch()`), and is an explicit exception to the color-literal rule.
- When user content colors or color picker presets genuinely need literals, add a `design-token-allow` comment at the end of the line; the scan rejects hex, rgb, and oklch literals, as well as `fill-*`/`stroke-*` utilities using `white`, `black`, or the legacy `gray-*` palette. Files such as the color picker and editor color extension user content palettes are exempted by file in the script; other files must annotate line by line.

## Props migration

Starting with 2.28, `color` is the unified way to express semantic colors, while legacy props are kept for one migration cycle. When both are present, the new prop wins. Legacy props are planned for removal in 2.31.

| Component | New API | Compatibility API | Notes |
| --- | --- | --- | --- |
| `VButton` | `color`, `variant` | `type`, `circle`, `ghost` | `color` accepts `primary`, `neutral`, `success`, `warning`, `info`, `danger`; `variant` accepts `solid`, `outline`, `soft`, `ghost` |
| `VTag` | `color`, `customColor`, `variant` | `theme`, `color` receiving a CSS color | `color` accepts the same six semantic colors as Button; `variant` accepts `solid`, `outline`, `soft` |
| `VAlert` | `color`, `variant` | `type` | `color` accepts the same six semantic colors as Button; `variant` accepts `soft` (default) and `outline`; legacy `default` maps to `neutral`, legacy `error` maps to `danger` |
| `VStatusDot` | `color`, `customColor` | `state` | `color` accepts the same six semantic colors as Button (defaults to `success`); legacy `default` maps to `neutral`, legacy `error` maps to `danger`; use `color="info"` with `animate` for in-progress states |

New code should not use compatibility props. Existing code does not need to change immediately and remains functional until 2.31. In development mode, using legacy props or the old `default` / `secondary` / `error` color values logs one warning per component and usage in the console; production builds stay silent.

When `variant` is omitted on `VButton` and `VTag`, it is determined by the color: `neutral` uses `outline`, other colors use `solid`. Thus `<VButton>` keeps the outlined style, while `<VButton color="primary">` is a solid button. The mapping for legacy `type` / `theme` / `color="default"` / `color="secondary"` is:

| Legacy | New |
| --- | --- |
| `VButton type="default"` or `color="default"` | `color="neutral"` (defaults to `outline`) |
| `VButton type="secondary"` or `color="secondary"` | `color="neutral" variant="solid"` |
| `VButton type="primary"` / `type="danger"` | `color="primary"` / `color="danger"` |
| `VTag theme="default"` or `theme="secondary"` | `color="neutral"` / `color="neutral" variant="solid"` |
| `VAlert type="default"` | `color="neutral"` |
| `VAlert type="error"` | `color="danger"` |
| `VStatusDot state="default"` | `color="neutral"` |
| `VStatusDot state="error"` | `color="danger"` |

## Playground

Run under `ui/packages/components`:

```bash
pnpm storybook
```

Open `Design Tokens/Theme Playground` to adjust light/dark mode, status colors, status color foregrounds, neutrals, and radius in real time, and export paired CSS variable overrides.

## Verification

```bash
pnpm -C ui --filter @halo-dev/design-tokens build
pnpm -C ui --filter @halo-dev/components build
pnpm -C ui typecheck
pnpm -C ui test:unit
```

The `@halo-dev/design-tokens` build validates that the color, size, font-size, radius, font, and shadow keys and values in `tailwind.css` and both UnoCSS presets match exactly.

For UI changes, also check light/dark variable switching and primary color and radius changes in a real browser.
