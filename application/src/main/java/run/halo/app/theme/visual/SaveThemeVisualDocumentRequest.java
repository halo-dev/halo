package run.halo.app.theme.visual;

import tools.jackson.databind.node.ObjectNode;

/**
 * Request to save one visual document.
 *
 * @param document full document, including unknown properties
 * @param expectedRevision revision returned by the last read or save
 */
public record SaveThemeVisualDocumentRequest(ObjectNode document, String expectedRevision) {}
