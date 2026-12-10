package run.halo.app.infra.ui;

import static run.halo.app.infra.ui.UIThemeTokenRules.isSafeToken;

import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import run.halo.app.core.extension.UITheme;
import run.halo.app.core.extension.UIThemeOverride;
import run.halo.app.extension.Extension;
import run.halo.app.extension.ExtensionValidator;
import run.halo.app.extension.GroupVersionKind;
import run.halo.app.extension.exception.InvalidExtensionException;

/** Validates UI theme invariants that are not covered by JSON schema. */
@Component
class UIThemeValidator implements ExtensionValidator {

    static final int MAX_DISPLAY_NAME_LENGTH = 100;

    @Override
    public boolean supports(Class<? extends Extension> extensionType) {
        return UITheme.class.equals(extensionType) || UIThemeOverride.class.equals(extensionType);
    }

    @Override
    public void validate(Extension extension) {
        if (extension instanceof UITheme theme) {
            validateTheme(theme);
            return;
        }
        if (extension instanceof UIThemeOverride override) {
            if (override.getSpec() == null) {
                invalid(UIThemeOverride.class, "spec", "must not be null");
            }
            validateTokens(UIThemeOverride.class, override.getSpec().getTokens());
        }
    }

    private void validateTheme(UITheme theme) {
        if (theme.getSpec() == null) {
            invalid(UITheme.class, "spec", "must not be null");
        }
        var spec = theme.getSpec();
        var displayName = spec.getDisplayName();
        if (StringUtils.isBlank(displayName)) {
            invalid(UITheme.class, "spec.displayName", "must not be blank");
        }
        if (displayName.trim().length() > MAX_DISPLAY_NAME_LENGTH) {
            invalid(UITheme.class, "spec.displayName", "must not exceed " + MAX_DISPLAY_NAME_LENGTH + " characters");
        }
        validateTokens(UITheme.class, spec.getTokens());

        var appearance = spec.getAppearance() == null ? UITheme.Appearance.BOTH : spec.getAppearance();
        var tokens = spec.getTokens();
        if (appearance == UITheme.Appearance.LIGHT && hasTokens(tokens.getDark())) {
            invalid(UITheme.class, "spec.tokens.dark", "must be empty when appearance is light");
        }
        if (appearance == UITheme.Appearance.DARK && hasTokens(tokens.getLight())) {
            invalid(UITheme.class, "spec.tokens.light", "must be empty when appearance is dark");
        }
    }

    private void validateTokens(Class<? extends Extension> type, UITheme.Tokens tokens) {
        if (tokens == null) {
            invalid(type, "spec.tokens", "must not be null");
        }
        validateTokenGroup(type, "spec.tokens.shared", tokens.getShared());
        validateTokenGroup(type, "spec.tokens.light", tokens.getLight());
        validateTokenGroup(type, "spec.tokens.dark", tokens.getDark());
    }

    private void validateTokenGroup(Class<? extends Extension> type, String field, Map<String, String> tokens) {
        if (tokens == null) {
            return;
        }
        for (var entry : tokens.entrySet()) {
            var name = entry.getKey();
            if (!UIThemeTokenRules.TOKEN_NAME
                    .matcher(StringUtils.defaultString(name).trim())
                    .matches()) {
                invalid(type, field, "token name '" + name + "' must match " + UIThemeTokenRules.TOKEN_NAME.pattern());
            }
            if (!isSafeToken(name, entry.getValue())) {
                invalid(type, field + "." + name, "token value is empty or unsafe");
            }
        }
    }

    private static boolean hasTokens(Map<String, String> tokens) {
        return tokens != null && !tokens.isEmpty();
    }

    private static void invalid(Class<? extends Extension> type, String field, String message) {
        throw new InvalidExtensionException(GroupVersionKind.fromExtension(type), field, message);
    }
}
