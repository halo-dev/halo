## Why

Theme configuration in Halo is currently a flat list of FormKit groups stored in a theme ConfigMap. This is flexible, but it gives administrators no page context: a field named `hero_title` or `home_news_count` is only understandable if the theme author documents it elsewhere, and the Console cannot show which page or module a setting belongs to.

The `theme-publica` theme proved that a page-first visual editor is useful, but it implemented the manifest, document format, editor, preview bridge, and rendering itself. Keeping that model theme-local makes every theme rebuild the same machinery and prevents Halo from offering a consistent authoring experience.

## What Changes

- Add a standard `visual.yaml` theme resource (`ThemeVisual`) that declares visual templates, sections, blocks, real FormKit schema fields, variants, limits, presets, and storage targets.
- Add a versioned visual document format containing ordered sections, section settings, nested blocks, visibility, and stable instance IDs.
- Add a page-first Console editor that lists pages and sections, edits the selected section through FormKit, reorders and hides sections, applies presets, and previews the real theme.
- Persist homepage documents in a dedicated per-theme visual ConfigMap, not the existing settings ConfigMap; keep `settings.yaml` behavior unchanged.
- Expose a revision-aware save contract so concurrent editors receive a conflict instead of silently overwriting each other.
- Add a first-release preview contract that loads the real theme through the existing `preview-theme` route, labels the preview as the saved version, and refreshes after save; defer live draft synchronization to a later phase.
- Add visual SinglePage support in a later phase by reusing resolved `SinglePage` head-content with a JSON raw type and generated HTML content, rather than reading Snapshot patches directly.
- Preserve unknown sections, blocks, and settings when a theme is upgraded or downgraded so an editor save does not destroy data it cannot understand.
- Validate fields by type and keep document edit state isolated per page.

## Capabilities

### New Capabilities

- `theme-visual-configuration`: Defines the theme visual manifest, document format, persistence, revision handling, Console editing behavior, preview behavior, and compatibility rules.

### Modified Capabilities

None.

## Impact

- API: adds the `ThemeVisual` extension model and theme-scoped visual schema/document endpoints under `api.console.halo.run/v1alpha1`; no existing public model is removed or renamed.
- Backend: theme installation and reconciliation must load and validate `visual.yaml`; a dedicated `theme-visual-<theme-name>` ConfigMap becomes the homepage document store; revision checks and typed validation are added.
- Console: adds a page-first visual editor route and reuses the existing FormKit renderer, theme preview modal, theme permissions, and `@halo-dev/components`; each document has independent dirty, history, validation, and selection state.
- Themes: themes without `visual.yaml` keep the current settings UI; themes that adopt the standard declare a manifest, render documents through a Finder, and mark section roots with `data-halo-section-id` / `data-halo-section-type`.
- Storage: no database migration is required for the homepage; visual SinglePages use existing Snapshot data.
- Compatibility: the visual ConfigMap is separate from theme settings; unknown document data is preserved; theme downgrade remains possible because existing settings and rendered content are not rewritten.
- Dependencies: no new runtime dependency is required for the first phase.
