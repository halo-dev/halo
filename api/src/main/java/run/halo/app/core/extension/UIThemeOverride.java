package run.halo.app.core.extension;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import run.halo.app.extension.AbstractExtension;
import run.halo.app.extension.GVK;

/**
 * Token overrides for an existing {@link UITheme}.
 *
 * <p>The metadata name must be the same as the base theme name. Only token values that differ from the base theme are
 * stored, so upgrading Halo or a plugin does not discard the user's customization.
 */
@Data
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
@GVK(
        group = "ui.halo.run",
        version = "v1alpha1",
        kind = UIThemeOverride.KIND,
        plural = "uithemeoverrides",
        singular = "uithemeoverride")
public class UIThemeOverride extends AbstractExtension {

    public static final String KIND = "UIThemeOverride";

    @Schema(requiredMode = REQUIRED)
    private UIThemeOverrideSpec spec;

    @Data
    public static class UIThemeOverrideSpec {

        @Schema(requiredMode = REQUIRED)
        private UITheme.Tokens tokens;
    }
}
