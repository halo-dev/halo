package run.halo.app.localization;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Published translations offered by a provider for one resource and one language.
 *
 * <p>This is a display projection candidate, not a JSON Patch or a request to update storage. The provider owns
 * translation storage, approval state and source freshness. Core checks the resource identity, requested or fallback
 * language, descriptor allowlist and document pairs before using a value. Missing or rejected fields retain their
 * source values or use an eligible fallback translation.
 *
 * <p>A provider should return at most one patch per resource and language, with unique field keys. Duplicate patches
 * make that language ambiguous and are ignored. Duplicate field entries cannot supply a valid translation for that
 * field or its document binding. Drafts, pending suggestions and translations produced from an outdated source must not
 * be included.
 *
 * <p>For example, after publishing a translated title, a provider can return the following field:
 *
 * <pre>{@code
 * var subject = new ResourceReference(
 *     new run.halo.app.extension.GroupVersionKind("example.com", "v1alpha1", "Article"),
 *     "first-article");
 * var title = new LocalizationPatch.Field("title", "Bonjour");
 * var patch = new LocalizationPatch(subject, Locale.FRENCH, List.of(title));
 * }</pre>
 *
 * @param subject unchanged source resource identity
 * @param locale language of every translated value in this patch
 * @param fields published translated values; copied into an immutable list that must not contain null elements
 * @since 2.28.0
 */
public record LocalizationPatch(ResourceReference subject, Locale locale, List<Field> fields) {
    /**
     * Creates a candidate with an immutable field list; applicability is checked by Core on projection.
     *
     * @throws NullPointerException if an argument or a list element is null
     */
    public LocalizationPatch {
        Objects.requireNonNull(subject);
        Objects.requireNonNull(locale);
        fields = List.copyOf(fields);
    }

    /**
     * A published translated value.
     *
     * @param key semantic field key from the resource descriptor
     * @param value translated display value; an empty string is valid, while null is ignored
     */
    public record Field(String key, String value) {}
}
