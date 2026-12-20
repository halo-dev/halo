## Purpose

Define a standard, page-first visual configuration model for Halo themes so theme authors can declare editable page modules and administrators can edit them against the real theme without losing the existing FormKit-based settings workflow.

## ADDED Requirements

### Requirement: Themes can declare visual templates and sections
The system SHALL load a `ThemeVisual` resource from a theme's `visual.yaml` and SHALL expose its templates, sections, blocks, real FormKit fields, variants, limits, presets, and storage targets to the Console.

#### Scenario: Load a valid visual manifest
- **WHEN** a theme is installed or reloaded with a valid `visual.yaml`
- **THEN** the system stores the manifest with the theme name label
- **AND** the Console can resolve its templates and section definitions

#### Scenario: Reject an invalid visual manifest
- **WHEN** a manifest contains duplicate section types, an unknown preset section, an invalid field name, an invalid variant, an unsafe template path, or a non-FormKit field shape
- **THEN** the system rejects the manifest with an actionable diagnostic
- **AND** the theme does not expose a partially valid visual editor

#### Scenario: Use the real FormKit contract
- **WHEN** a manifest declares a field with `$formkit`, `name`, `value`, `validation`, and `options`
- **THEN** the Console renders it through the existing FormKit schema renderer
- **AND** Core strips `group` and `variants` metadata before rendering
- **AND** a manifest using custom `type`, `default`, or `required` fields is rejected

#### Scenario: Keep settings-only themes working
- **WHEN** a theme has no `visual.yaml`
- **THEN** the system continues to show its existing `settings.yaml` form groups
- **AND** no visual editor entry is required

### Requirement: Visual documents use stable instances and versions
The system SHALL represent a visual page as a JSON document with a supported `schemaVersion`, a template name, and an ordered list of section instances with stable IDs.

#### Scenario: Reorder sections
- **WHEN** a section is moved in the editor
- **THEN** its ID, settings, variant, and blocks remain unchanged
- **AND** only the section order changes

#### Scenario: Reject duplicate IDs
- **WHEN** a document contains duplicate section or block IDs
- **THEN** the system rejects the document as invalid

#### Scenario: Apply defaults to effective values
- **WHEN** a known section or block omits a field that has a manifest default
- **THEN** validation and rendering use the effective value with the default applied
- **AND** the raw document value is not rewritten until the user saves

#### Scenario: Preserve unknown data
- **WHEN** a theme upgrade removes or renames a section, block, or setting
- **THEN** the system preserves the unknown document data on save
- **AND** the editor identifies the unavailable module instead of silently deleting it
- **AND** an unknown block is matched by its exact `type`, not by the section's only block definition

#### Scenario: Block an unsupported document version
- **WHEN** a document has a `schemaVersion` newer than the running Core supports
- **THEN** the system blocks editing and lossy saves
- **AND** offers an explicit export or reset path

### Requirement: Homepage documents persist in a dedicated visual ConfigMap
The system SHALL store a visual homepage document in a dedicated per-theme visual ConfigMap and SHALL leave the existing theme settings ConfigMap unchanged.

#### Scenario: Save the homepage document
- **WHEN** an authorized administrator saves a valid homepage document
- **THEN** the system writes only the target key in the dedicated visual ConfigMap
- **AND** the next real-theme preview uses the saved document

#### Scenario: Detect a concurrent save
- **WHEN** an administrator saves with a revision that no longer matches the visual ConfigMap revision
- **THEN** the system returns a conflict
- **AND** does not overwrite the newer document

#### Scenario: Keep existing theme settings
- **WHEN** a theme has both `settings.yaml` groups and a visual homepage
- **THEN** saving or resetting theme settings does not remove or rewrite the visual document
- **AND** saving the visual document does not remove or rewrite setting groups

#### Scenario: Keep themes without settings working
- **WHEN** a theme has `visual.yaml` but no `settings.yaml`
- **THEN** the system creates the dedicated visual ConfigMap
- **AND** does not create an empty settings ConfigMap

#### Scenario: Preserve documents on theme removal
- **WHEN** a theme is removed
- **THEN** the system removes its `ThemeVisual` extension
- **AND** keeps the visual ConfigMap and visual page content for reinstall, downgrade, or recovery

### Requirement: The Console provides a page-first visual editor
The Console SHALL provide a page list, a section list, a real-theme preview, and a FormKit inspector for the selected section, with independent state per document.

#### Scenario: Select a section in the preview
- **WHEN** an administrator selects a section in the preview
- **THEN** the corresponding section is selected in the section list
- **AND** the inspector shows that section's fields and blocks

#### Scenario: Add a section
- **WHEN** an administrator adds a section from the picker
- **THEN** the system inserts it with manifest defaults and a new stable ID
- **AND** respects the section limit

#### Scenario: Hide a section
- **WHEN** an administrator hides a section
- **THEN** the section remains in the document and in the section list
- **AND** the preview omits it from the rendered page

#### Scenario: Edit nested blocks
- **WHEN** an administrator adds, edits, reorders, or removes a block
- **THEN** the change is reflected in the preview and participates in the current document's undo/redo
- **AND** the manifest block limit is enforced

#### Scenario: Apply a preset
- **WHEN** an administrator applies a preset
- **THEN** the Console shows the sections that will be replaced or created
- **AND** generates new IDs for preset sections and blocks
- **AND** the operation is undoable until the document is saved

#### Scenario: Inspect an unknown section or block
- **WHEN** the document contains a section or block type that is not in the manifest
- **THEN** the inspector shows a dedicated unavailable panel with type, raw JSON, export, and delete actions
- **AND** does not render known section fields or fall back to another block definition
- **AND** preserves the raw data when other parts of the page are saved

#### Scenario: Keep state per page
- **WHEN** an administrator edits one page and switches to another
- **THEN** undo/redo, dirty state, validation errors, and selected section remain with their original page
- **AND** saving validates and saves only the current page

#### Scenario: Use keyboard shortcuts without hijacking inputs
- **WHEN** focus is inside an input, textarea, select, or contenteditable element
- **THEN** `Ctrl/Cmd+Z`, `Shift+Ctrl/Cmd+Z`, and `Ctrl/Cmd+S` are not intercepted by the editor

#### Scenario: Use a narrow Console
- **WHEN** the editor is opened at a narrow width
- **THEN** the preview, page list, and inspector remain reachable through tabs or a sheet
- **AND** the current page name, dirty indicator, save action, and reorder controls remain available

### Requirement: Visual editing uses the real theme
The system SHALL render previews with the real theme rather than a Core-owned approximation.

#### Scenario: Preview a saved homepage
- **WHEN** an administrator opens or refreshes the preview after saving
- **THEN** the iframe loads the real theme with the existing `preview-theme` mechanism
- **AND** the saved document is reflected in the rendered page
- **AND** the UI identifies the preview as the saved version

#### Scenario: Select a section without navigating
- **WHEN** the preview is in select mode and the administrator clicks a link, button, or form control
- **THEN** the editor selects the nearest marked section
- **AND** does not navigate, submit, or trigger the theme's click handler

#### Scenario: Interact with the preview
- **WHEN** the administrator switches the preview to interact mode
- **THEN** links, buttons, forms, and theme interactions work normally
- **AND** section selection is no longer guaranteed

#### Scenario: Theme does not provide section markers
- **WHEN** the theme does not render `data-halo-section-id` or `data-halo-section-type`
- **THEN** preview selection is unavailable
- **AND** the section list remains usable
- **AND** the editor explains that the theme did not provide preview markers

#### Scenario: Preview is unavailable
- **WHEN** the site disables theme preview or the administrator lacks permission
- **THEN** the editor explains why the preview is unavailable
- **AND** does not expose an unauthorized theme render

### Requirement: Visual configuration is revision-aware and validated
The system SHALL validate visual documents on the server before persistence and SHALL reject stale or invalid writes without partial updates.

#### Scenario: Invalid required field
- **WHEN** a document omits a required section or block field after applying manifest defaults
- **THEN** the system rejects the save
- **AND** identifies the section and field path

#### Scenario: Validate by field type
- **WHEN** a required field is a number, boolean, array, or object
- **THEN** the server applies type-specific required semantics
- **AND** accepts `0` and `false` as present values

#### Scenario: Reject an invalid option or URL
- **WHEN** a select/radio value is outside the manifest options
- **OR** a URL/attachment value uses `javascript:`, `data:`, or a protocol-relative `//host`
- **THEN** the system rejects the save with a field path

#### Scenario: Invalid section limit
- **WHEN** a document contains more instances of a section or block type than its manifest limit
- **THEN** the system rejects the save

#### Scenario: Successful save
- **WHEN** a valid document is saved with the current revision
- **THEN** the system persists the document
- **AND** returns the new revision

### Requirement: Visual SinglePages reuse the existing page model
The system SHALL support visual SinglePages by storing a versioned JSON document in a `SinglePage` head snapshot and generated HTML in the head content, without introducing a second page lifecycle.

#### Scenario: Create a visual SinglePage
- **WHEN** an administrator creates a page from the visual editor
- **THEN** the system creates a marked `SinglePage` with a JSON raw type
- **AND** the page appears in the visual page list

#### Scenario: Read a patched snapshot
- **WHEN** the head snapshot is not the base snapshot
- **THEN** the system reads the resolved `head-content.raw` and `head-content.content`
- **AND** does not parse `Snapshot.spec.rawPatch` or `contentPatch` as a full document

#### Scenario: Detect a stale SinglePage revision
- **WHEN** the expected head snapshot or version no longer matches the current head
- **THEN** the system returns a conflict
- **AND** does not silently create a new head snapshot

#### Scenario: Publish a visual SinglePage
- **WHEN** the document is saved and published
- **THEN** the existing SinglePage publish flow is used
- **AND** the generated HTML remains available to the theme

#### Scenario: Keep ordinary pages unchanged
- **WHEN** a SinglePage is not marked as visual
- **THEN** the visual editor does not list or modify it
- **AND** its existing rich-text editor remains unchanged

### Requirement: Visual configuration uses Console APIs and existing permissions
The system SHALL expose theme-scoped visual endpoints under `api.console.halo.run/v1alpha1` and SHALL reuse existing theme permissions.

#### Scenario: Read the manifest and document
- **WHEN** an administrator with theme view permission opens the visual editor
- **THEN** the system returns the manifest and current document with a revision
- **AND** the Console does not require a new broad permission

#### Scenario: Save the document
- **WHEN** an administrator with theme manage permission saves the document
- **THEN** the system authorizes `themes/visual/documents` and validates the revision
- **AND** an administrator without manage permission cannot write

### Requirement: Theme upgrades do not silently destroy visual data
The system SHALL reconcile the visual manifest on theme upgrade and SHALL preserve documents that contain data from an older or newer manifest.

#### Scenario: Upgrade a theme
- **WHEN** an installed theme is upgraded with a changed `visual.yaml`
- **THEN** the system refreshes the manifest
- **AND** keeps existing homepage documents and visual SinglePage snapshots

#### Scenario: Remove a visual theme
- **WHEN** a theme is removed
- **THEN** the system removes the theme-owned manifest
- **AND** does not treat the removal as a reason to rewrite existing content documents
