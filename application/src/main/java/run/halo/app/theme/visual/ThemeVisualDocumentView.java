package run.halo.app.theme.visual;

import run.halo.app.core.extension.ThemeVisual;
import tools.jackson.databind.node.ObjectNode;

/**
 * A visual document with the revision used for optimistic concurrency.
 *
 * @param template template that owns the document
 * @param document raw document, including unknown properties
 * @param revision opaque ConfigMap revision
 */
public record ThemeVisualDocumentView(ThemeVisual.Template template, ObjectNode document, String revision) {}
