## 1. Contract and Prototype

- [x] 1.1 Validate the page-first editor interaction with a standalone prototype covering page switching, section selection, reorder, visibility, blocks, presets, validation, undo/redo, save, and unsaved-leave handling.
- [ ] 1.2 Finalize the `ThemeVisual` manifest schema, including template, section, block, real FormKit field, variant, preset, storage, and revision fields.
- [ ] 1.3 Finalize the versioned visual document schema and define compatibility rules for unknown sections, unknown blocks, unknown settings, effective defaults, and unsupported versions.
- [ ] 1.4 Build a real FormKit rendering spike for the allowed `$formkit` subset, `validation`, `options`, `attachment`, and stripping of `group` / `variants`; reduce the allowlist if a node does not work.
- [x] 1.5 Update the prototype or explicitly mark its known differences from the final contract: per-document state, unknown inspectors, real FormKit schema, saved-version preview, and narrow-screen tabs.
- [ ] 1.6 Regenerate OpenAPI documentation and the UI API client after exposing the `ThemeVisual` model; never edit generated artifacts manually.

## 2. Theme Loading and Validation

- [x] 2.1 Add the `ThemeVisual` extension model with a stable GVK and document the public schema.
- [x] 2.2 Load `visual.yaml` during theme installation and reconciliation, label it with the theme name, add it to the theme extension whitelist, and delete it with the theme.
- [x] 2.3 Validate template names, storage types and keys, section references, unique types, field names, block types, preset references, limits, variants, and safe template paths.
- [x] 2.4 Reject unsafe or unsupported FormKit nodes, custom field shapes, unknown validation rules, and malformed option structures with actionable installation or reload errors.
- [x] 2.5 Add focused tests for valid manifests, duplicate declarations, missing references, invalid FormKit nodes, invalid storage keys, and path traversal.
- [x] 2.6 Add `themes/visual` and `themes/visual/documents` to the existing theme view/manage roles; do not introduce a new broad permission.

## 3. Homepage Persistence and API

- [ ] 3.1 Define the dedicated `theme-visual-<theme-name>` ConfigMap, its labels, deterministic name validation, and its separation from the settings ConfigMap.
- [ ] 3.2 Ensure the visual ConfigMap is created only for themes with `theme-visual` templates; do not create an empty settings ConfigMap when `settings.yaml` is absent.
- [ ] 3.3 Add Console API endpoints under `api.console.halo.run/v1alpha1` that return the manifest and homepage document with a revision token.
- [ ] 3.4 Add a save endpoint that validates the document, checks `expectedRevision`, performs a read-modify-write on the dedicated ConfigMap, and returns `409` on conflict.
- [ ] 3.5 Validate required fields, typed values, option values, URL/attachment safety, limits, duplicate IDs, variants, and unsupported document versions on the server.
- [ ] 3.6 Preserve unknown sections, blocks, settings, and top-level document properties during save; test round-trip preservation.
- [ ] 3.7 Add reactive, non-blocking tests for successful save, stale revision, invalid document, unchanged settings groups, and settings reset not touching visual data.

## 4. Console Editor

- [ ] 4.1 Add the theme detail entry and the page-first editor route, reusing existing theme and SinglePage permissions.
- [ ] 4.2 Implement the page list, section list, preview selection, and right-side FormKit inspector.
- [ ] 4.3 Implement per-document dirty state, undo/redo, validation errors, selected section, and saved revision; switching pages must not leak state.
- [ ] 4.4 Implement add section, delete, hide/show, move up/down, drag reorder, keyboard reordering, and undo/redo.
- [ ] 4.5 Implement block add, edit, reorder, and delete with manifest limits, defaults, and type-specific validation.
- [ ] 4.6 Implement preset application with a diff/confirm step, generated IDs, limit checks, and undo support.
- [ ] 4.7 Implement the unavailable section/block inspector with type, raw JSON, export, and delete actions; never fall back to another block definition.
- [ ] 4.8 Implement dirty tracking, current-page-only save, save success/error feedback, field-level validation focus, and an unsaved-changes guard.
- [ ] 4.9 Ignore editor shortcuts while focus is inside input, textarea, select, or contenteditable; keep keyboard reordering available.
- [ ] 4.10 Implement the responsive tab/sheet layout and verify the editor at desktop, tablet, and 390px widths with the page name, save action, and reorder controls visible.
- [ ] 4.11 Add accessible names, focus management, and `aria-live` announcements for section operations and save results.
- [ ] 4.12 Add focused Console unit tests and an end-to-end browser pass against a real theme, including two-document state isolation.

## 5. Preview

- [ ] 5.1 Load the real theme through the existing `preview-theme` route and refresh after save.
- [ ] 5.2 Label the preview as the saved version and show a dirty notice when unsaved edits exist.
- [ ] 5.3 Keep preview permission checks aligned with theme preview permissions and disable preview when the site disables theme preview.
- [ ] 5.4 Define and document the `data-halo-section-id` / `data-halo-section-type` marker contract for theme-rendered sections.
- [ ] 5.5 Implement select mode with a transparent overlay, coordinate mapping, section lookup, scroll forwarding, and navigation/form blocking.
- [ ] 5.6 Implement interact mode, including detection of preview navigation and a way back to the current preview.
- [ ] 5.7 Handle themes without markers: disable preview selection, keep the section list usable, and explain why selection is unavailable.
- [ ] 5.8 Document the same-origin preview trust boundary and the long-term separate-origin/sandbox plan.
- [ ] 5.9 Define the versioned `postMessage` preview protocol, including session, generation, origin, and message validation, for a later phase.

## 6. Theme Rendering Contract

- [x] 6.1 Add a `themeVisual` Finder that returns the current template, visible sections, resolved variants, effective settings, and blocks for the active theme.
- [x] 6.2 Document the theme-side Thymeleaf rendering contract, section markers, and a minimal example theme.
- [ ] 6.3 Add a Core section renderer that resolves safe section template paths and renders fragments with the theme context.
- [ ] 6.4 Expose rendered section HTML for the homepage and generate rendered HTML for visual SinglePages.
- [ ] 6.5 Add caching keyed by theme version and document revision, with cache invalidation on theme reload and save.

## 7. Visual SinglePage

- [ ] 7.1 Reuse `SinglePage` and `Snapshot` with a stable JSON `rawType`; do not add a second page model.
- [ ] 7.2 Read and write visual documents through resolved `head-content`; never parse `rawPatch` or `contentPatch` as full documents.
- [ ] 7.3 Add an explicit head snapshot/version check that returns `409` before calling the existing content update flow.
- [ ] 7.4 Mark visual SinglePages with a label and annotation, and list only marked pages in the visual editor.
- [ ] 7.5 Generate and store rendered HTML in the snapshot content while keeping JSON as the source of truth.
- [ ] 7.6 Preserve draft, publish, permissions, comments, SEO, and route behavior.
- [ ] 7.7 Regenerate rendered HTML when the document or theme renderer changes.
- [ ] 7.8 Add tests for patched snapshots, stale revisions, publish, and ordinary SinglePages remaining unchanged.

## 8. Compatibility and Rollout

- [ ] 8.1 Verify themes without `visual.yaml` keep the existing settings UI and behavior.
- [ ] 8.2 Verify theme upgrade, downgrade, and removal do not delete homepage documents or visual SinglePage content.
- [ ] 8.3 Add migration notes for `theme-publica`-style theme-local implementations, including moving homepage data to the dedicated visual ConfigMap.
- [ ] 8.4 Run backend, Console, OpenAPI, formatting, and end-to-end gates for the implementation phases.
