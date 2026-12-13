package run.halo.app.theme.visual;

import java.util.Optional;
import lombok.experimental.UtilityClass;
import org.apache.commons.lang3.StringUtils;
import run.halo.app.core.extension.Theme;
import run.halo.app.core.extension.ThemeVisual;
import run.halo.app.extension.ConfigMap;

/** Naming and ownership rules for visual documents stored in a dedicated ConfigMap. */
@UtilityClass
public class ThemeVisualStorage {

    public static final String CONFIG_MAP_PREFIX = "theme-visual-";

    public static final String MANAGED_BY_LABEL = "app.kubernetes.io/managed-by";

    public static final String MANAGED_BY_HALO = "halo";

    private static final int DNS_SUBDOMAIN_MAX_LENGTH = 253;

    private static final int DNS_LABEL_MAX_LENGTH = 63;

    /**
     * Build the deterministic visual ConfigMap name for a theme.
     *
     * @param themeName theme metadata.name
     * @return ConfigMap name
     */
    public static String configMapName(String themeName) {
        return CONFIG_MAP_PREFIX + themeName;
    }

    /**
     * Check whether a ConfigMap name can be created for the given theme.
     *
     * @param themeName theme metadata.name
     * @return true when the derived name is a valid DNS subdomain
     */
    public static boolean isValidConfigMapName(String themeName) {
        var name = configMapName(themeName);
        return StringUtils.isNotBlank(themeName)
                && name.length() <= DNS_SUBDOMAIN_MAX_LENGTH
                && isValidDnsSubdomain(name);
    }

    private static boolean isValidDnsSubdomain(String value) {
        for (var label : value.split("\\.", -1)) {
            if (label.isEmpty() || label.length() > DNS_LABEL_MAX_LENGTH || !isValidDnsLabel(label)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isValidDnsLabel(String label) {
        for (var i = 0; i < label.length(); i++) {
            var character = label.charAt(i);
            var alphanumeric = (character >= 'a' && character <= 'z') || (character >= '0' && character <= '9');
            if (!alphanumeric && (character != '-' || i == 0 || i == label.length() - 1)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Whether a manifest declares at least one template using the dedicated ConfigMap storage.
     *
     * @param manifest visual manifest
     * @return true when a visual ConfigMap is required
     */
    public static boolean usesThemeVisualStorage(ThemeVisual manifest) {
        if (manifest == null || manifest.getSpec() == null || manifest.getSpec().getTemplates() == null) {
            return false;
        }
        return manifest.getSpec().getTemplates().stream()
                .filter(template -> template != null && template.getStorage() != null)
                .anyMatch(template -> ThemeVisual.STORAGE_TYPE_THEME_VISUAL.equals(
                        template.getStorage().getType()));
    }

    /**
     * Find a template by name.
     *
     * @param manifest visual manifest
     * @param templateName template name
     * @return matching template
     */
    public static Optional<ThemeVisual.Template> findTemplate(ThemeVisual manifest, String templateName) {
        if (manifest == null || manifest.getSpec() == null || manifest.getSpec().getTemplates() == null) {
            return Optional.empty();
        }
        return manifest.getSpec().getTemplates().stream()
                .filter(template -> template != null && templateName.equals(template.getName()))
                .findFirst();
    }

    /**
     * Check that an existing ConfigMap is owned by Halo for this theme.
     *
     * @param configMap existing ConfigMap
     * @param themeName theme metadata.name
     * @return true when the ConfigMap can be managed safely
     */
    public static boolean isManagedByHalo(ConfigMap configMap, String themeName) {
        if (configMap == null || configMap.getMetadata() == null) {
            return false;
        }
        var labels = configMap.getMetadata().getLabels();
        if (labels == null || !MANAGED_BY_HALO.equals(labels.get(MANAGED_BY_LABEL))) {
            return false;
        }
        var labelledThemeName = labels.get(Theme.THEME_NAME_LABEL);
        return labelledThemeName == null || themeName.equals(labelledThemeName);
    }
}
