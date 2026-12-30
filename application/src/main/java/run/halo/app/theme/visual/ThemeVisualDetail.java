package run.halo.app.theme.visual;

import java.util.List;
import run.halo.app.core.extension.ThemeVisual;

/**
 * Visual manifest and the templates that can be opened in the editor.
 *
 * @param manifest validated manifest
 * @param templates declared templates
 */
public record ThemeVisualDetail(ThemeVisual manifest, List<ThemeVisual.Template> templates) {}
