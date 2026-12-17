package run.halo.app.infra.ui;

import java.util.List;
import java.util.Map;
import run.halo.app.core.extension.UITheme;
import run.halo.app.infra.SystemSetting;

/**
 * The site-level theme data needed to render and switch the Console or User Center UI.
 *
 * <p>{@code tokens} is resolved for both appearances of the surface's configured default themes so the browser can
 * apply them before the application bundle loads. {@code themeVersions} lists every user-selectable theme's supported
 * appearance and content fingerprint so the browser can validate locally stored user preferences and token caches.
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
        Map<String, String> themeVersions,
        List<UIThemeDescriptor> themes) {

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
