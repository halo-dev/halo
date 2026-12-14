package run.halo.app.infra.ui;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import run.halo.app.core.extension.UITheme;
import run.halo.app.core.extension.UIThemeOverride;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.exception.InvalidExtensionException;

class UIThemeValidatorTest {

    final UIThemeValidator validator = new UIThemeValidator();

    @Test
    void acceptsValidTheme() {
        var theme = theme("Default", UITheme.Appearance.BOTH);
        theme.getSpec().getTokens().setLight(Map.of("--ui-color-background", "#ffffff"));
        theme.getSpec().getTokens().setDark(Map.of("--ui-color-background", "#000000"));

        assertThatCode(() -> validator.validate(theme)).doesNotThrowAnyException();
    }

    @Test
    void rejectsBlankDisplayName() {
        var theme = theme("   ", UITheme.Appearance.BOTH);

        assertThatThrownBy(() -> validator.validate(theme))
                .isInstanceOf(InvalidExtensionException.class)
                .hasMessageContaining("spec.displayName");
    }

    @Test
    void rejectsTooLongDisplayName() {
        var theme = theme("a".repeat(101), UITheme.Appearance.BOTH);

        assertThatThrownBy(() -> validator.validate(theme))
                .isInstanceOf(InvalidExtensionException.class)
                .hasMessageContaining("spec.displayName");
    }

    @Test
    void rejectsTokensForUnsupportedAppearance() {
        var theme = theme("Light", UITheme.Appearance.LIGHT);
        theme.getSpec().getTokens().setDark(Map.of("--ui-color-background", "#000000"));

        assertThatThrownBy(() -> validator.validate(theme))
                .isInstanceOf(InvalidExtensionException.class)
                .hasMessageContaining("spec.tokens.dark");
    }

    @Test
    void rejectsBlankTokenValue() {
        var theme = theme("Default", UITheme.Appearance.BOTH);
        theme.getSpec().getTokens().setLight(Map.of("--ui-color-background", "   "));

        assertThatThrownBy(() -> validator.validate(theme))
                .isInstanceOf(InvalidExtensionException.class)
                .hasMessageContaining("--ui-color-background");
    }

    @Test
    void rejectsUnsafeTokenValue() {
        var theme = theme("Default", UITheme.Appearance.BOTH);
        theme.getSpec().getTokens().setLight(Map.of("--ui-color-background", "url(https://example.com/pixel.png)"));

        assertThatThrownBy(() -> validator.validate(theme))
                .isInstanceOf(InvalidExtensionException.class)
                .hasMessageContaining("unsafe");
    }

    @Test
    void rejectsInvalidTokenName() {
        var theme = theme("Default", UITheme.Appearance.BOTH);
        theme.getSpec().getTokens().setLight(Map.of("color-background", "#ffffff"));

        assertThatThrownBy(() -> validator.validate(theme))
                .isInstanceOf(InvalidExtensionException.class)
                .hasMessageContaining("token name");
    }

    @Test
    void validatesOverrideTokens() {
        var override = new UIThemeOverride();
        override.setMetadata(new Metadata());
        var spec = new UIThemeOverride.UIThemeOverrideSpec();
        var tokens = new UITheme.Tokens();
        var shared = new LinkedHashMap<String, String>();
        shared.put("--ui-radius", "");
        tokens.setShared(shared);
        spec.setTokens(tokens);
        override.setSpec(spec);

        assertThatThrownBy(() -> validator.validate(override))
                .isInstanceOf(InvalidExtensionException.class)
                .hasMessageContaining("--ui-radius");
    }

    private static UITheme theme(String displayName, UITheme.Appearance appearance) {
        var theme = new UITheme();
        var metadata = new Metadata();
        metadata.setName("test");
        theme.setMetadata(metadata);
        var spec = new UITheme.UIThemeSpec();
        spec.setDisplayName(displayName);
        spec.setAppearance(appearance);
        spec.setTokens(new UITheme.Tokens());
        theme.setSpec(spec);
        return theme;
    }
}
