package run.halo.app.infra.ui;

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
        SystemSetting.UIThemeSettings preference,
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
