package run.halo.app.infra;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.NotBlank;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import lombok.Builder;
import lombok.Data;
import lombok.experimental.Accessors;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.convert.ApplicationConversionService;
import run.halo.app.infra.utils.JsonUtils;

/**
 * TODO Optimization value acquisition.
 *
 * @author guqing
 * @since 2.0.0
 */
public class SystemSetting {
    public static final String SYSTEM_CONFIG_DEFAULT = "system-default";
    public static final String SYSTEM_CONFIG = "system";

    @Builder
    public record Attachment(
            @Nullable UploadOptions console,

            @Nullable UploadOptions uc,

            @Nullable UploadOptions comment,

            @Nullable UploadOptions avatar) {

        public static final String GROUP = "attachment";

        @Builder
        public record UploadOptions(
                @Nullable String groupName, @NotBlank String policyName) {}
    }

    @Data
    public static class Theme {
        public static final String GROUP = "theme";

        private String active;
    }

    @Data
    public static class UIThemeSettings {
        public static final String GROUP = "uiTheme";

        private Surface console;

        private Surface uc;

        @Data
        public static class Surface {
            /** auto, light or dark. */
            private String appearance;

            private String lightTheme;

            private String darkTheme;

            private boolean allowUserAppearance = true;

            private boolean allowUserTheme = true;
        }
    }

    @Data
    public static class ThemeRouteRules {
        public static final String GROUP = "routeRules";

        private boolean disableThemePreview;
        private String categories;
        private String archives;
        private String post;
        private String tags;

        public static ThemeRouteRules empty() {
            ThemeRouteRules rules = new ThemeRouteRules();
            rules.setPost("/archives/{slug}");
            rules.setArchives("/archives");
            rules.setTags("/tags");
            rules.setCategories("/categories");
            return rules;
        }
    }

    @Data
    public static class CodeInjection {
        public static final String GROUP = "codeInjection";

        private String globalHead;

        private String contentHead;

        private String footer;
    }

    @Data
    public static class Basic {
        public static final String GROUP = "basic";
        String title;
        String subtitle;
        String logo;
        String darkLogo;
        String favicon;
        String language;
        String externalUrl;

        @JsonIgnore
        public Optional<Locale> useSystemLocale() {
            return Optional.ofNullable(language).filter(StringUtils::isNotBlank).map(Locale::forLanguageTag);
        }
    }

    @Data
    public static class User {
        public static final String GROUP = "user";
        boolean allowRegistration;
        boolean mustVerifyEmailOnRegistration;
        IncompleteUserPolicy incompleteUserPolicy;
        String defaultRole;

        String protectedUsernames;

        List<String> requiredAgreementPages;
    }

    public enum IncompleteUserPolicy {
        off,
        readonly,
        blocked;

        @JsonCreator
        public static IncompleteUserPolicy fromValue(Object value) {
            if (!(value instanceof String text)) {
                return off;
            }
            var normalized = text.trim().toLowerCase(Locale.ROOT);
            for (var policy : values()) {
                if (policy.name().equals(normalized)) {
                    return policy;
                }
            }
            return off;
        }
    }

    @Data
    public static class Post {
        public static final String GROUP = "post";
        Integer postPageSize;
        Integer archivePageSize;
        Integer categoryPageSize;
        Integer tagPageSize;
        Integer authorPageSize;
        Boolean review;
        String slugGenerationStrategy;
    }

    @Data
    public static class Seo {
        public static final String GROUP = "seo";
        Boolean blockSpiders;
        String keywords;
        String description;
    }

    @Data
    public static class Comment {
        public static final String GROUP = "comment";
        Boolean enable;
        Boolean requireReviewForNew;
        Boolean systemUserOnly;
    }

    @Data
    public static class Menu {
        public static final String GROUP = "menu";
        public String primary;
    }

    @Data
    public static class AuthProvider {
        public static final String GROUP = "authProvider";

        private List<AuthProviderState> states;
    }

    @Data
    @Accessors(chain = true)
    public static class AuthProviderState {
        private String name;
        private boolean enabled;
        private int priority;
    }

    /**
     * ExtensionPointEnabled key is metadata name of extension point and value is a list of extension definition names.
     */
    public static class ExtensionPointEnabled extends LinkedHashMap<String, LinkedHashSet<String>> {

        public static final String GROUP = "extensionPointEnabled";
    }

    @SuppressWarnings("removal")
    public static <T> @Nullable T get(Map<String, String> data, String key, Class<T> type) {
        var valueString = data.get(key);
        if (valueString == null) {
            return null;
        }
        var conversionService = ApplicationConversionService.getSharedInstance();
        if (conversionService.canConvert(String.class, type)) {
            return conversionService.convert(valueString, type);
        }
        return JsonUtils.jsonToObject(valueString, type);
    }
}
