package run.halo.app.core.extension;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import run.halo.app.extension.AbstractExtension;
import run.halo.app.extension.GVK;

/**
 * A theme for the Halo Console and User Center.
 *
 * <p>Site themes are represented by {@link Theme}. This extension only describes semantic design tokens consumed by the
 * administration UI.
 */
@Data
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
@GVK(group = "ui.halo.run", version = "v1alpha1", kind = UITheme.KIND, plural = "uithemes", singular = "uitheme")
public class UITheme extends AbstractExtension {

    public static final String KIND = "UITheme";

    public static final String BUILTIN_LABEL = "ui.halo.run/builtin";

    @Schema(requiredMode = REQUIRED)
    private UIThemeSpec spec;

    @Data
    public static class UIThemeSpec {

        @Schema(requiredMode = REQUIRED)
        private String displayName;

        private Author author;

        /** Whether the theme can be selected by users when customization is enabled. Defaults to true when absent. */
        private Boolean userSelectable;

        /** The appearance this theme supports. Defaults to both when absent. */
        private Appearance appearance = Appearance.BOTH;

        private Integer formatVersion = 1;

        @Schema(requiredMode = REQUIRED)
        private Tokens tokens;
    }

    @Data
    public static class Tokens {

        private Map<String, String> shared = new LinkedHashMap<>();

        private Map<String, String> light = new LinkedHashMap<>();

        private Map<String, String> dark = new LinkedHashMap<>();
    }

    /** The UI appearance a theme is designed for. */
    public enum Appearance {
        LIGHT("light"),
        DARK("dark"),
        BOTH("both");

        private final String value;

        @JsonCreator
        Appearance(String value) {
            this.value = value;
        }

        @JsonValue
        public String getValue() {
            return value;
        }
    }

    @Data
    public static class Author {
        private String name;
        private String website;
    }
}
