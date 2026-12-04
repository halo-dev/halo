package run.halo.app.localization;

import java.util.List;
import java.util.Map;
import org.pf4j.ExtensionPoint;
import reactor.core.publisher.Mono;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.Extension;

/**
 * Projects stored translations into temporary display values for public reads.
 *
 * <p>This is a {@code SINGLETON} extension point. Core owns the public request scope and timeout guard, then delegates
 * the complete projection to the enabled projector. Implementations own translation storage lookup through
 * {@link ResourceLocalizationProvider}, descriptor resolution through {@link ResourceLocalizationDescriptors}, and the
 * creation of isolated display copies.
 *
 * <p>The methods mirror {@link ResourceLocalizationService} and must follow its presentation contract. A projector must
 * never persist a projected value, start translation work, or modify the supplied source object. It must retain the
 * source identity and return the original object when no display value changes. Descriptor declarations remain Core
 * contracts: an invalid or ambiguous declaration must fail fast instead of silently disabling localization.
 *
 * @see ResourceLocalizationService
 * @since 2.28.0
 */
public interface ResourceLocalizationProjector extends ExtensionPoint {
    /**
     * Projects selected display settings for a public request.
     *
     * @param source original configuration that must not be modified
     * @param context request language and consumer scope
     * @return an isolated display configuration, or the source when no value changes
     * @see ResourceLocalizationService#localizeSettings(ConfigMap, LocalizationContext)
     */
    Mono<ConfigMap> localizeSettings(ConfigMap source, LocalizationContext context);

    /**
     * Projects the declared display fields and supported public links of one resource.
     *
     * @param <T> resource type
     * @param source original, already authorized resource that must not be modified
     * @param context language and consumer scope
     * @return a display copy when values change, otherwise the original resource
     * @see ResourceLocalizationService#localize(Extension, LocalizationContext)
     */
    <T extends Extension> Mono<T> localize(T source, LocalizationContext context);

    /**
     * Projects resources in bounded batches while preserving order and cardinality.
     *
     * @param <T> resource type
     * @param sources original resources that must not be modified
     * @param context language and consumer scope
     * @return localized display resources in source order, with one result per input resource
     * @see ResourceLocalizationService#localizeAll(List, LocalizationContext)
     */
    <T extends Extension> Mono<List<T>> localizeAll(List<T> sources, LocalizationContext context);

    /**
     * Projects non-document semantic fields for a registered Extension resource.
     *
     * @param subject source resource identity
     * @param sourceFields untranslated values indexed by semantic key
     * @param context language and consumer scope
     * @return fields with valid translations applied and remaining source values retained
     * @see ResourceLocalizationService#localizeFields(ResourceReference, Map, LocalizationContext)
     */
    default Mono<Map<String, String>> localizeFields(
            ResourceReference subject, Map<String, String> sourceFields, LocalizationContext context) {
        return localizeFields(subject, sourceFields, List.of(), context);
    }

    /**
     * Projects non-document semantic fields using an explicit source declaration.
     *
     * @param subject source resource identity
     * @param fields declared display fields that may be translated
     * @param sourceFields untranslated values indexed by semantic key
     * @param context language and consumer scope
     * @return fields with valid translations applied and remaining source values retained
     * @see ResourceLocalizationService#localizeFields(ResourceReference, List, Map, LocalizationContext)
     */
    default Mono<Map<String, String>> localizeFields(
            ResourceReference subject,
            List<LocalizableField> fields,
            Map<String, String> sourceFields,
            LocalizationContext context) {
        return localizeFields(subject, fields, sourceFields, List.of(), context);
    }

    /**
     * Projects semantic fields and complete documents for a registered Extension resource.
     *
     * @param subject source resource identity
     * @param sourceFields untranslated values indexed by semantic key
     * @param documents document bindings resolved for this source revision
     * @param context language and consumer scope
     * @return fields with valid translations applied and remaining source values retained
     * @see ResourceLocalizationService#localizeFields( ResourceReference, Map, List, LocalizationContext)
     */
    Mono<Map<String, String>> localizeFields(
            ResourceReference subject,
            Map<String, String> sourceFields,
            List<LocalizableDocument> documents,
            LocalizationContext context);

    /**
     * Projects semantic fields and complete documents using an explicit source declaration.
     *
     * @param subject source resource identity
     * @param fields declared display fields that may be translated
     * @param sourceFields untranslated values indexed by semantic key
     * @param documents source document bindings for this resource
     * @param context language and consumer scope
     * @return fields with valid translations applied and remaining source values retained
     * @see ResourceLocalizationService#localizeFields( ResourceReference, List, Map, List, LocalizationContext)
     */
    Mono<Map<String, String>> localizeFields(
            ResourceReference subject,
            List<LocalizableField> fields,
            Map<String, String> sourceFields,
            List<LocalizableDocument> documents,
            LocalizationContext context);
}
