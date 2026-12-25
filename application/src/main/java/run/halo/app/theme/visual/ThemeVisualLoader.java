package run.halo.app.theme.visual;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import lombok.experimental.UtilityClass;
import run.halo.app.core.extension.ThemeVisual;
import run.halo.app.extension.Unstructured;
import run.halo.app.theme.service.ThemeUtils;

/** Loads and validates the optional {@code visual.yaml} manifest of a theme. */
@UtilityClass
public class ThemeVisualLoader {

    private static final String VISUAL_MANIFEST_PATH = "visual.yaml";

    /**
     * Load and validate the visual manifest from a theme directory.
     *
     * @param themePath the theme root directory
     * @param themeName the theme name
     * @return the validated manifest, or empty when the theme has no visual manifest
     */
    public static Optional<ThemeVisual> load(Path themePath, String themeName) {
        var visualResources = ThemeUtils.loadThemeResources(themePath).stream()
                .filter(resource -> ThemeVisual.KIND.equals(resource.getKind()))
                .toList();
        if (visualResources.size() > 1) {
            throw new ThemeVisualValidationException(
                    VISUAL_MANIFEST_PATH, "must declare at most one ThemeVisual resource");
        }
        if (visualResources.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(validate(visualResources.get(0), themeName));
    }

    /**
     * Validate one loaded visual resource.
     *
     * @param unstructured the loaded resource
     * @param themeName the theme name
     * @return the validated manifest
     */
    public static ThemeVisual validate(Unstructured unstructured, String themeName) {
        var visual = Unstructured.OBJECT_MAPPER.convertValue(unstructured, ThemeVisual.class);
        ThemeVisualValidator.validate(visual, themeName);
        return visual;
    }

    /**
     * Validate a list of theme resources and return every visual manifest found.
     *
     * @param resources loaded theme resources
     * @param themeName the theme name
     * @return validated visual manifests
     */
    public static List<ThemeVisual> validateAll(List<Unstructured> resources, String themeName) {
        var visuals = resources.stream()
                .filter(resource -> ThemeVisual.KIND.equals(resource.getKind()))
                .map(resource -> validate(resource, themeName))
                .toList();
        if (visuals.size() > 1) {
            throw new ThemeVisualValidationException(
                    VISUAL_MANIFEST_PATH, "must declare at most one ThemeVisual resource");
        }
        return visuals;
    }
}
