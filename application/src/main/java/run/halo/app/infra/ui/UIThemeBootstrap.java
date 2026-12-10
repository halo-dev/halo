package run.halo.app.infra.ui;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import java.util.Map;
import run.halo.app.core.extension.UITheme;
import run.halo.app.infra.SystemSetting;

/**
 * The theme data needed to render and switch the Console or User Center UI.
 *
 * <p>{@code tokens} is resolved for both appearances so the browser can pick the right one before the application
 * bundle loads. The values in {@code config} and {@code preference} are the raw persisted surfaces; the effective
 * selection has already been merged into the top-level fields.
 */
public record UIThemeBootstrap(
        String surface,
        boolean allowUserAppearance,
        boolean allowUserTheme,
        String appearance,
        String lightTheme,
        String darkTheme,
        Map<String, Map<String, String>> tokens,
        SystemSetting.UIThemeSettings config,
        UIThemePreference preference,
        List<UIThemeDescriptor> themes) {

    /** The user preference stored in the `ui` group, without administrator-only fields. */
    public record UIThemePreference(SurfacePreference console, SurfacePreference uc) {}

    /** The per-surface values a user may persist. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SurfacePreference(String appearance, String lightTheme, String darkTheme) {}

    /** A selectable theme entry exposed to the administration UI. */
    public record UIThemeDescriptor(
            String name,
            String displayName,
            boolean builtin,
            boolean userSelectable,
            UITheme.Appearance appearance,
            String pluginName,
            boolean overridden,
            Map<String, Map<String, String>> tokens) {}
}
