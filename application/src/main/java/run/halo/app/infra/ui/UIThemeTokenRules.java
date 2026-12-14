package run.halo.app.infra.ui;

import java.util.Locale;
import java.util.regex.Pattern;

/** Shared safety rules for UI theme design tokens. */
final class UIThemeTokenRules {

    static final Pattern TOKEN_NAME = Pattern.compile("--ui-[a-zA-Z0-9-]+");

    static final int MAX_TOKEN_VALUE_LENGTH = 1024;

    private static final Pattern UNSAFE_TOKEN_VALUE = Pattern.compile("[<>{}\\\\]|;|\\p{Cntrl}");

    private UIThemeTokenRules() {}

    static boolean isSafeToken(String name, String value) {
        if (name == null || value == null) {
            return false;
        }
        var normalizedName = name.trim();
        var normalizedValue = value.trim();
        return TOKEN_NAME.matcher(normalizedName).matches()
                && !normalizedValue.isEmpty()
                && normalizedValue.length() <= MAX_TOKEN_VALUE_LENGTH
                && !UNSAFE_TOKEN_VALUE.matcher(normalizedValue).find()
                && !containsUnsafeCssFunction(normalizedValue);
    }

    static boolean containsUnsafeCssFunction(String value) {
        var normalized = value.toLowerCase(Locale.ROOT);
        return normalized.contains("url(")
                || normalized.contains("image-set(")
                || normalized.contains("src(")
                || normalized.contains("expression(")
                || normalized.contains("@import");
    }
}
