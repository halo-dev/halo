# Theme Visual Example

This directory is a minimal theme for the visual configuration rendering contract. It declares three sections, one repeatable block, one preset, and renders the homepage through the `themeVisual` Finder.

## Files

- `visual.yaml` declares the homepage template, allowed sections, FormKit fields, variants, blocks, defaults, and presets.
- `templates/index.html` reads `themeVisual.get()` and renders each visible section.
- `templates/sections/*.html` own the section HTML and CSS hooks.
- `templates/assets/style.css` contains presentation only.

## Render contract

The Finder returns a resolved document for the active theme:

```text
themeVisual.get()        homepage document
themeVisual.get(name)    document for a declared template
themeVisual.template     resolved template name
themeVisual.sections     visible sections for the homepage
```

Each section exposes `id`, `type`, `variant`, effective `settings`, and resolved `blocks`. Settings already contain manifest defaults, so the theme does not need to repeat them. Hidden sections, unknown section types, and unknown block types are omitted from the Finder result.

The root element of every rendered section must expose both markers:

```html
<section
  data-halo-section-id="01J8Z6Q3Y8Y8Y8Y8Y8Y8Y8Y8Y8"
  data-halo-section-type="hero"
>
```

The ID comes from `section.id`; the type comes from `section.type`. Preview selection depends on these markers.

Use `th:text` for user values. Only use `th:utext` when the theme intentionally accepts trusted HTML and has made the corresponding security decision.

## Try it

Zip the contents of this directory, install the zip as a theme, then open the homepage. The document starts from `defaultSections`; once the Console visual editor is available, edits are stored in `theme-visual-theme-visual-example` without touching the theme settings ConfigMap.
