package run.halo.app.localization;

import java.util.List;
import java.util.function.Function;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.Extension;
import run.halo.app.extension.Ref;

/**
 * Shared read-only presentation boundary for public consumers, including Finders, public endpoints, and domain
 * services.
 *
 * <p>Callers must authorize and load source data before invoking this service. Localization runs only when the current
 * Reactor subscription carries an enabled {@link LocalizationContext} with {@link LocalizationScope#PUBLIC_PAGE} or
 * {@link LocalizationScope#PUBLIC_API}. Missing providers, disabled contexts, timeouts, and provider failures safely
 * fall back to the original source values. Returned objects are display copies and must never be persisted.
 *
 * <pre>{@code
 * // Present detached domain DTOs (for example, Halo Pro e-commerce products):
 * return presentationService.presentObjects(
 *     products,
 *     product -> Ref.of(String.valueOf(product.id()), PRODUCT_GVK));
 * }</pre>
 *
 * @see ResourceLocalizationProvider
 * @see LocalizationContext#current()
 * @since 2.28.0
 */
public interface ResourcePresentationService {

    /**
     * Presents one authorized Extension snapshot in the current public localization context.
     *
     * @param <T> extension type
     * @param source original, already authorized extension
     * @return display copy when localized, {@code source} when unchanged, or empty when {@code source} is null
     */
    default <T extends Extension> Mono<T> present(T source) {
        if (source == null) {
            return Mono.empty();
        }
        return presentAll(List.of(source)).map(List::getFirst);
    }

    /**
     * Presents authorized Extension snapshots in bounded batches while preserving order and cardinality.
     *
     * @param <T> extension type
     * @param sources original, already authorized extensions
     * @return localized display extensions in source order
     */
    <T extends Extension> Mono<List<T>> presentAll(List<T> sources);

    /**
     * Presents an authorized Extension stream in bounded batches while preserving order and cardinality.
     *
     * @param <T> extension type
     * @param sources original, already authorized extension stream
     * @return localized display extension stream in source order
     */
    <T extends Extension> Flux<T> presentAll(Flux<T> sources);

    /**
     * Presents one authorized detached non-Extension display object in the current public localization context.
     *
     * @param <T> detached display object type
     * @param source original, already authorized display object
     * @param refExtractor pure function returning the stable {@link Ref} identity of {@code source}
     * @return display copy when localized, {@code source} when unchanged, or empty when {@code source} is null
     */
    default <T> Mono<T> presentObject(T source, Function<T, Ref> refExtractor) {
        if (source == null) {
            return Mono.empty();
        }
        return presentObjects(List.of(source), refExtractor).map(List::getFirst);
    }

    /**
     * Presents authorized detached non-Extension display objects in bounded batches while preserving order and
     * cardinality.
     *
     * @param <T> detached display object type
     * @param sources original, already authorized display objects
     * @param refExtractor pure function returning the stable {@link Ref} identity of each object
     * @return localized display objects in source order
     */
    <T> Mono<List<T>> presentObjects(List<T> sources, Function<T, Ref> refExtractor);

    /**
     * Presents a site, theme, or plugin settings {@link ConfigMap} in the current public localization context.
     *
     * @param source original settings configuration that must not be mutated
     * @return isolated display configuration when values change, otherwise {@code source}
     */
    Mono<ConfigMap> presentSettings(ConfigMap source);

    /**
     * Presents a derived public URL in the current public localization context.
     *
     * @param sourceUrl original public URL
     * @return localized URL when changed, otherwise {@code sourceUrl}
     */
    Mono<String> presentUrl(String sourceUrl);
}
